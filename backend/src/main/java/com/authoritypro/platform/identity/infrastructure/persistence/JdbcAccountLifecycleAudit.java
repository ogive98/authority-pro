package com.authoritypro.platform.identity.infrastructure.persistence;

import com.authoritypro.platform.identity.application.AccountLifecycleAudit;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;

/**
 * Writes the pre-approved control-plane action code directly: identity cannot depend on the audit
 * module, and only controlled values enter the bounded metadata object.
 */
public final class JdbcAccountLifecycleAudit implements AccountLifecycleAudit {
    private static final Set<String> ALLOWED_ACTIONS = Set.of("identity.account.disabled", "identity.account.enabled");
    private static final Set<String> ALLOWED_STATUSES = Set.of("active", "disabled");

    @Override
    public void accountChanged(
            Connection connection,
            UUID operatorId,
            UUID accountId,
            String actionCode,
            String previousStatus,
            String status,
            int revision,
            int sessionsRevoked,
            UUID operationId)
            throws SQLException {
        if (connection == null
                || operatorId == null
                || accountId == null
                || operationId == null
                || actionCode == null
                || previousStatus == null
                || status == null) {
            throw new SQLException("AUDIT_INPUT_INVALID");
        }
        if (!ALLOWED_ACTIONS.contains(actionCode)) throw new SQLException("AUDIT_ACTION_INVALID");
        if (!ALLOWED_STATUSES.contains(previousStatus) || !ALLOWED_STATUSES.contains(status)) {
            throw new SQLException("AUDIT_STATUS_INVALID");
        }
        boolean disabling = "identity.account.disabled".equals(actionCode);
        if (!status.equals(disabling ? "disabled" : "active") || previousStatus.equals(status)) {
            throw new SQLException("AUDIT_STATUS_INVALID");
        }
        if (revision < 1 || sessionsRevoked < 0) throw new SQLException("AUDIT_COUNT_INVALID");
        String metadata = "{\"operatorRef\":\"" + operatorId + "\",\"previousStatus\":\"" + previousStatus
                + "\",\"status\":\"" + status + "\",\"revision\":\"" + revision
                + "\",\"sessionsRevoked\":\"" + sessionsRevoked + "\"}";
        try (PreparedStatement statement = connection.prepareStatement(
                """
                INSERT INTO audit.control_plane_records (record_id, action_code, action_version, actor_id,
                    actor_kind, target_type, target_id, operation_id, correlation_id, schema_version, metadata)
                VALUES (?, ?, 1, ?, 'operator', 'account', ?, ?, NULL, 2, ?::jsonb)
                RETURNING occurred_at
                """)) {
            statement.setQueryTimeout(5);
            statement.setObject(1, UUID.randomUUID());
            statement.setString(2, actionCode);
            statement.setObject(3, operatorId);
            statement.setString(4, accountId.toString());
            statement.setObject(5, operationId);
            statement.setString(6, metadata);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Missing account lifecycle audit result");
            }
        }
    }
}
