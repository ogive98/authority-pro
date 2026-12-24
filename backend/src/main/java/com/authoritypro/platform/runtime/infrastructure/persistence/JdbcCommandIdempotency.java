package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.application.CommandAuthorization;
import com.authoritypro.platform.runtime.application.CommandEffects;
import com.authoritypro.platform.runtime.application.CommandExecutionResult;
import com.authoritypro.platform.runtime.application.CommandIdempotency;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyException;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyPolicy;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRequest;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRules;
import com.authoritypro.platform.runtime.domain.CommandResult;
import com.authoritypro.platform.runtime.domain.CommandScope;
import com.authoritypro.platform.runtime.domain.IdempotencyErrorCode;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.UUID;
import javax.sql.DataSource;

/**
 * Tenant/actor/contract/key idempotency in one fresh transaction: claim, effects, critical audit
 * and the committed minimal result. No sensitive request or response body is stored.
 */
public final class JdbcCommandIdempotency implements CommandIdempotency {
    private static final String SET_CONTEXT =
            "SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)";
    private static final String DELETE_EXPIRED =
            """
            DELETE FROM runtime.command_idempotency
            WHERE tenant_id = ? AND actor_id = ? AND command_contract = ? AND idempotency_key = ?
              AND expires_at <= ?
            """;
    private static final String INSERT_CLAIM =
            """
            INSERT INTO runtime.command_idempotency (tenant_id, actor_id, command_contract, command_version,
                idempotency_key, company_id, site_id, request_fingerprint, status, created_at, expires_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'IN_PROGRESS', ?, ?)
            ON CONFLICT (tenant_id, actor_id, command_contract, idempotency_key) DO NOTHING
            """;
    private static final String READ_RECORD =
            """
            SELECT command_version, company_id, site_id, request_fingerprint, status,
                result_reference, result_revision
            FROM runtime.command_idempotency
            WHERE tenant_id = ? AND actor_id = ? AND command_contract = ? AND idempotency_key = ?
            """;
    private static final String COMPLETE =
            """
            UPDATE runtime.command_idempotency
            SET status = 'COMPLETED', result_reference = ?, result_revision = ?, completed_at = ?
            WHERE tenant_id = ? AND actor_id = ? AND command_contract = ? AND idempotency_key = ?
              AND status = 'IN_PROGRESS'
            """;

    private final DataSource dataSource;
    private final CommandIdempotencyPolicy policy;
    private final RuntimeMetrics metrics;

    public JdbcCommandIdempotency(DataSource dataSource, CommandIdempotencyPolicy policy) {
        this(dataSource, policy, RuntimeMetrics.noop());
    }

    public JdbcCommandIdempotency(DataSource dataSource, CommandIdempotencyPolicy policy, RuntimeMetrics metrics) {
        if (dataSource == null || policy == null) {
            throw CommandIdempotencyRules.invalid();
        }
        this.dataSource = dataSource;
        this.policy = policy;
        this.metrics = metrics == null ? RuntimeMetrics.noop() : metrics;
    }

    @Override
    public CommandExecutionResult execute(
            CommandIdempotencyRequest request, CommandAuthorization authorization, CommandEffects effects) {
        if (request == null || authorization == null || effects == null) {
            throw CommandIdempotencyRules.invalid();
        }
        Timestamp now = Timestamp.from(request.now());
        Timestamp expiresAt = Timestamp.from(policy.expiresAt(request.now()));
        return executeInTenant(request.tenantId(), request.actorId(), connection -> {
            if (!authorization.authorize(connection)) {
                throw new CommandIdempotencyException(IdempotencyErrorCode.IDEMPOTENCY_AUTHORIZATION_DENIED);
            }
            executeDeleteExpired(connection, request, now);
            int inserted = executeInsertClaim(connection, request, now, expiresAt);
            if (inserted == 1) {
                CommandResult result = effects.apply(connection);
                if (result == null) {
                    throw CommandIdempotencyRules.invalid();
                }
                if (executeComplete(connection, request, result, now) != 1) {
                    throw new SQLException("Missing idempotency completion update");
                }
                return new CommandExecutionResult(result.resultReference(), result.resultRevision(), false);
            }
            return replayExisting(connection, request);
        });
    }

    private CommandExecutionResult replayExisting(Connection connection, CommandIdempotencyRequest request)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(READ_RECORD)) {
            statement.setObject(1, request.tenantId());
            statement.setObject(2, request.actorId());
            statement.setString(3, request.commandContract());
            statement.setString(4, request.idempotencyKey());
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    throw new CommandIdempotencyException(IdempotencyErrorCode.IDEMPOTENCY_RESULT_UNAVAILABLE);
                }
                int storedVersion = row.getInt(1);
                UUID storedCompany = row.getObject(2, UUID.class);
                UUID storedSite = row.getObject(3, UUID.class);
                String storedFingerprint = row.getString(4);
                String status = row.getString(5);
                String resultReference = row.getString(6);
                long resultRevision = row.getLong(7);
                boolean resultRevisionNull = row.wasNull();
                CommandScope scope = request.scope();
                boolean sameRequest = storedVersion == request.commandVersion()
                        && sameUuid(storedCompany, scope.companyId())
                        && sameUuid(storedSite, scope.siteId())
                        && request.requestFingerprint().equals(storedFingerprint);
                if (!sameRequest) {
                    metrics.idempotencyConflict(request.commandContract());
                    throw new CommandIdempotencyException(IdempotencyErrorCode.IDEMPOTENCY_CONFLICT);
                }
                if (!"COMPLETED".equals(status) || resultReference == null || resultRevisionNull) {
                    throw new CommandIdempotencyException(IdempotencyErrorCode.IDEMPOTENCY_RESULT_UNAVAILABLE);
                }
                return new CommandExecutionResult(resultReference, resultRevision, true);
            }
        }
    }

    private static boolean sameUuid(UUID left, UUID right) {
        return left == null ? right == null : left.equals(right);
    }

    private void executeDeleteExpired(Connection connection, CommandIdempotencyRequest request, Timestamp now)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_EXPIRED)) {
            statement.setObject(1, request.tenantId());
            statement.setObject(2, request.actorId());
            statement.setString(3, request.commandContract());
            statement.setString(4, request.idempotencyKey());
            statement.setTimestamp(5, now);
            statement.executeUpdate();
        }
    }

    private static int executeInsertClaim(
            Connection connection, CommandIdempotencyRequest request, Timestamp now, Timestamp expiresAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_CLAIM)) {
            statement.setObject(1, request.tenantId());
            statement.setObject(2, request.actorId());
            statement.setString(3, request.commandContract());
            statement.setInt(4, request.commandVersion());
            statement.setString(5, request.idempotencyKey());
            statement.setObject(6, request.scope().companyId());
            statement.setObject(7, request.scope().siteId());
            statement.setString(8, request.requestFingerprint());
            statement.setTimestamp(9, now);
            statement.setTimestamp(10, expiresAt);
            return statement.executeUpdate();
        }
    }

    private static int executeComplete(
            Connection connection, CommandIdempotencyRequest request, CommandResult result, Timestamp now)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COMPLETE)) {
            statement.setString(1, result.resultReference());
            statement.setLong(2, result.resultRevision());
            statement.setTimestamp(3, now);
            statement.setObject(4, request.tenantId());
            statement.setObject(5, request.actorId());
            statement.setString(6, request.commandContract());
            statement.setString(7, request.idempotencyKey());
            return statement.executeUpdate();
        }
    }

    private <T> T executeInTenant(UUID tenantId, UUID actorId, SqlWork<T> work) {
        Connection connection = null;
        boolean started = false;
        try {
            connection = dataSource.getConnection();
            if (!connection.getAutoCommit()) {
                throw new SQLException("Ambient transaction refused");
            }
            connection.setAutoCommit(false);
            started = true;
            try (PreparedStatement statement = connection.prepareStatement(SET_CONTEXT)) {
                statement.setString(1, tenantId.toString());
                statement.setString(2, actorId.toString());
                statement.execute();
            }
            T result = work.run(connection);
            connection.commit();
            return result;
        } catch (SQLException failure) {
            rollback(connection, started, failure);
            throw new CommandIdempotencyException(IdempotencyErrorCode.IDEMPOTENCY_PERSISTENCE_FAILED, failure);
        } catch (RuntimeException failure) {
            rollback(connection, started, failure);
            throw failure;
        } finally {
            close(connection);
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

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }
}
