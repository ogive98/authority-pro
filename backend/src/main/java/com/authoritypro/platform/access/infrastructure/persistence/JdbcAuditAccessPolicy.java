package com.authoritypro.platform.access.infrastructure.persistence;

import com.authoritypro.platform.access.application.AccessStoreUnavailableException;
import com.authoritypro.platform.access.application.AuditAccessPolicy;
import com.authoritypro.platform.access.application.ScopedGrant;
import com.authoritypro.platform.access.domain.Permission;
import com.authoritypro.platform.audit.admission.AdmissionReason;
import com.authoritypro.platform.audit.admission.AttemptAdmission;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/**
 * Resolves {@code audit.read.tenant} for one selected scope. A refusal is admitted through
 * the narrow audit export in the same transaction; any failure fails closed.
 */
public final class JdbcAuditAccessPolicy implements AuditAccessPolicy {
    private static final String SOURCE_CLASS = "audit";

    private final DataSource dataSource;
    private final AttemptAdmission admission;
    private final JdbcScopedGrantResolver resolver = new JdbcScopedGrantResolver();

    public JdbcAuditAccessPolicy(DataSource dataSource, AttemptAdmission admission) {
        if (dataSource == null || admission == null) throw new IllegalArgumentException("DATA_SOURCE_REQUIRED");
        this.dataSource = dataSource;
        this.admission = admission;
    }

    @Override
    public Decision decide(UUID userId, UUID tenantId, UUID companyId) {
        if (userId == null || tenantId == null) throw new AccessStoreUnavailableException();
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                installUserContext(connection, userId);
                Optional<ScopedGrant> grant = resolver.resolve(connection, userId, tenantId, companyId);
                boolean granted = grant.isPresent() && grant.get().permissions().contains(Permission.AUDIT_READ_TENANT);
                if (!granted) {
                    admission.admit(connection, AdmissionReason.AUTHORIZATION_DENIED, null, SOURCE_CLASS);
                }
                connection.commit();
                return granted ? Decision.GRANTED : Decision.DENIED;
            } catch (SQLException | RuntimeException failure) {
                rollbackQuietly(connection);
                throw failure instanceof AccessStoreUnavailableException unavailable
                        ? unavailable
                        : new AccessStoreUnavailableException();
            }
        } catch (SQLException failure) {
            throw new AccessStoreUnavailableException();
        }
    }

    private static void installUserContext(Connection connection, UUID userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT set_config('app.user_id', ?, true)")) {
            statement.setQueryTimeout(5);
            statement.setString(1, userId.toString());
            statement.execute();
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The original failure is reported; a lost rollback cannot be recovered here.
        }
    }
}
