package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.application.PasswordResetAudit;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Writes the pre-approved control-plane action code directly: identity cannot depend on the audit
 * module, and only bounded metadata enters the record (never a login, hash or password).
 */
public final class JdbcPasswordResetAudit implements PasswordResetAudit {
    @Override
    public void credentialReset(
            Connection connection, UUID operatorId, UUID accountId, int revision, int sessionsRevoked, UUID operationId)
            throws SQLException {
        if (connection == null || operatorId == null || accountId == null || operationId == null) {
            throw new SQLException("AUDIT_INPUT_INVALID");
        }
        if (revision < 1 || sessionsRevoked < 0) throw new SQLException("AUDIT_COUNT_INVALID");
        String metadata = "{\"operatorRef\":\"" + operatorId + "\",\"credentialScheme\":\"bcrypt\"" + ",\"revision\":\""
                + revision + "\",\"sessionsRevoked\":\"" + sessionsRevoked + "\"}";
        try (PreparedStatement statement = connection.prepareStatement(
                """
                INSERT INTO audit.control_plane_records (record_id, action_code, action_version, actor_id,
                    actor_kind, target_type, target_id, operation_id, correlation_id, schema_version, metadata)
                VALUES (?, 'identity.password.reset', 1, ?, 'operator', 'account', ?, ?, NULL, 2, ?::jsonb)
                RETURNING occurred_at
                """)) {
            statement.setQueryTimeout(5);
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, operatorId);
            statement.setString(3, accountId.toString());
            statement.setObject(4, operationId);
            statement.setString(5, metadata);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Missing password reset audit result");
            }
        }
    }
}
