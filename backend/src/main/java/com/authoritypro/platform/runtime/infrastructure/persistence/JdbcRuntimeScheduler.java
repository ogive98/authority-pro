package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.application.RuntimeScheduler;
import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import com.authoritypro.platform.runtime.domain.OutboxRules;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The single production writer/reader of the minimal per-tenant work-schedule metadata. */
public final class JdbcRuntimeScheduler implements RuntimeScheduler {
    private static final String SCAN_DUE_TENANTS =
            """
            SELECT tenant_id FROM runtime.work_schedule
            WHERE next_due_at <= ?
            ORDER BY next_due_at, tenant_id
            LIMIT ?
            """;
    private static final String LOCK_DUE_SCHEDULE =
            """
            SELECT next_due_at, (next_due_at <= ?) FROM runtime.work_schedule
            WHERE tenant_id = ?
            FOR UPDATE SKIP LOCKED
            """;
    private static final String UPSERT_SCHEDULE =
            """
            INSERT INTO runtime.work_schedule (tenant_id, next_due_at) VALUES (?, ?)
            ON CONFLICT (tenant_id) DO UPDATE SET
                next_due_at = LEAST(runtime.work_schedule.next_due_at, EXCLUDED.next_due_at)
            """;
    private static final String REFRESH_SCHEDULE =
            """
            UPDATE runtime.work_schedule s SET next_due_at = LEAST(
                COALESCE((
                    SELECT MIN(CASE WHEN d.status = 'PENDING' THEN d.next_attempt_at ELSE d.lease_expires_at END)
                    FROM runtime.outbox_delivery d
                    JOIN runtime.outbox_event e ON e.tenant_id = d.tenant_id AND e.event_id = d.event_id
                    WHERE d.tenant_id = s.tenant_id
                      AND d.status IN ('PENDING', 'LEASED')
                      AND (d.attempt_count < ? * (d.replay_count + 1) OR d.status = 'LEASED')
                      AND NOT EXISTS (
                        SELECT 1
                        FROM runtime.outbox_delivery p
                        JOIN runtime.outbox_event pe ON pe.tenant_id = p.tenant_id AND pe.event_id = p.event_id
                        WHERE p.tenant_id = d.tenant_id
                          AND p.consumer = d.consumer
                          AND pe.aggregate_type = e.aggregate_type
                          AND pe.aggregate_id = e.aggregate_id
                          AND pe.aggregate_sequence < e.aggregate_sequence
                          AND p.status <> 'COMPLETED')
                ), 'infinity'::timestamptz),
                COALESCE((
                    SELECT MIN(i.next_action_at)
                    FROM runtime.workflow_instance i
                    WHERE i.tenant_id = s.tenant_id
                      AND i.status IN ('RUNNING', 'COMPENSATING')
                      AND i.next_action_at IS NOT NULL
                ), 'infinity'::timestamptz)
            ) WHERE s.tenant_id = ?
            """;

    @Override
    public List<UUID> dueTenants(Connection connection, Instant now, int limit) throws SQLException {
        requireConnection(connection);
        OutboxRules.requireInstant(now);
        if (limit <= 0) throw OutboxRules.invalid();
        List<UUID> tenants = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SCAN_DUE_TENANTS)) {
            statement.setTimestamp(1, Timestamp.from(now));
            statement.setInt(2, limit);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) tenants.add(rows.getObject(1, UUID.class));
            }
        }
        return tenants;
    }

    @Override
    public Optional<Instant> lockDue(Connection connection, UUID tenantId, Instant now) throws SQLException {
        requireConnection(connection);
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireInstant(now);
        try (PreparedStatement statement = connection.prepareStatement(LOCK_DUE_SCHEDULE)) {
            statement.setTimestamp(1, Timestamp.from(now));
            statement.setObject(2, tenantId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return Optional.empty();
                Instant dueAt = row.getTimestamp(1).toInstant();
                return row.getBoolean(2) ? Optional.of(dueAt) : Optional.empty();
            }
        }
    }

    @Override
    public void register(Connection connection, UUID tenantId, Instant dueAt) throws SQLException {
        requireConnection(connection);
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireInstant(dueAt);
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_SCHEDULE)) {
            statement.setObject(1, tenantId);
            statement.setTimestamp(2, Timestamp.from(dueAt));
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Missing schedule upsert result");
            }
        }
    }

    @Override
    public void refresh(Connection connection, UUID tenantId, OutboxPolicy policy) throws SQLException {
        requireConnection(connection);
        OutboxRules.requireUuid(tenantId);
        if (policy == null) throw OutboxRules.invalid();
        try (PreparedStatement statement = connection.prepareStatement(REFRESH_SCHEDULE)) {
            statement.setInt(1, policy.maxAttempts());
            statement.setObject(2, tenantId);
            statement.executeUpdate();
        }
    }

    private static void requireConnection(Connection connection) {
        if (connection == null) throw OutboxRules.invalid();
    }
}
