package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.OutboxRules;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;

/** Fresh short transactions for runtime worker operations, scoped per tenant or metadata-only. */
public final class OutboxTransactions {
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    private static final String SET_CONTEXT =
            "SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)";
    private final DataSource dataSource;

    public OutboxTransactions(DataSource dataSource) {
        if (dataSource == null) throw OutboxRules.invalid();
        this.dataSource = dataSource;
    }

    public <T> T inTenant(UUID tenantId, UUID actorId, SqlWork<T> work) {
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireUuid(actorId);
        return execute(true, tenantId, actorId, work);
    }

    public <T> T schedulerMetadata(SqlWork<T> work) {
        return execute(false, null, null, work);
    }

    private <T> T execute(boolean scoped, UUID tenantId, UUID actorId, SqlWork<T> work) {
        if (work == null) throw OutboxRules.invalid();
        Connection connection = null;
        boolean started = false;
        try {
            connection = dataSource.getConnection();
            if (!connection.getAutoCommit()) {
                throw new SQLException("Ambient transaction refused");
            }
            connection.setAutoCommit(false);
            started = true;
            if (scoped) setContext(connection, tenantId, actorId);
            T result = work.run(connection);
            connection.commit();
            return result;
        } catch (SQLException failure) {
            rollback(connection, started, failure);
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, failure);
        } catch (RuntimeException failure) {
            rollback(connection, started, failure);
            throw failure;
        } finally {
            close(connection);
        }
    }

    private static void setContext(Connection connection, UUID tenantId, UUID actorId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_CONTEXT)) {
            statement.setString(1, tenantId.toString());
            statement.setString(2, actorId.toString());
            statement.execute();
        }
    }

    private static void rollback(Connection connection, boolean started, Throwable failure) {
        if (connection == null || !started) return;
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static void close(Connection connection) {
        if (connection == null) return;
        try {
            connection.close();
        } catch (SQLException ignored) {
            // Closing a failed short transaction does not change the reported outcome.
        }
    }
}
