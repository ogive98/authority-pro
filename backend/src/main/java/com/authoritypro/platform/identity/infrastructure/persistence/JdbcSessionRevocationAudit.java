package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.application.SessionRevocationAudit;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Writes the pre-approved control-plane action code directly: platform identities carry no tenant
 * scope, so the operator-issued revocation cannot use the tenant family. Only bounded metadata enters.
 */
public final class JdbcSessionRevocationAudit implements SessionRevocationAudit {
    @Override
    public void sessionsRevoked(
            Connection connection, UUID operatorId, UUID subjectId, int sessionsRevoked, UUID operationId)
            throws SQLException {
        if (connection == null || operatorId == null || subjectId == null || operationId == null) {
            throw new SQLException("AUDIT_INPUT_INVALID");
        }
        if (sessionsRevoked < 0) throw new SQLException("AUDIT_COUNT_INVALID");
        String metadata = "{\"operatorRef\":\"" + operatorId + "\",\"subjectRef\":\"" + subjectId
                + "\",\"sessionsRevoked\":\"" + sessionsRevoked + "\"}";
        try (PreparedStatement statement = connection.prepareStatement(
                """
                INSERT INTO audit.control_plane_records (record_id, action_code, action_version, actor_id,
                    actor_kind, target_type, target_id, operation_id, correlation_id, schema_version, metadata)
                VALUES (?, 'identity.sessions.revoked_all', 1, ?, 'operator', 'subject', ?, ?, NULL, 2, ?::jsonb)
                RETURNING occurred_at
                """)) {
            statement.setQueryTimeout(5);
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, operatorId);
            statement.setString(3, subjectId.toString());
            statement.setObject(4, operationId);
            statement.setString(5, metadata);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Missing session revocation audit result");
            }
        }
    }
}
