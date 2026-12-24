package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.application.OutboxPublisher;
import com.authoritypro.platform.runtime.application.PublicationReceipt;
import com.authoritypro.platform.runtime.domain.OutboxConsumerRegistry;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxMessage;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.OutboxRules;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The single production producer of publication intent; joins the caller's connection. */
public final class JdbcOutboxPublisher implements OutboxPublisher {
    private static final String INSERT_EVENT =
            """
            INSERT INTO runtime.outbox_event (tenant_id, event_id, producer, event_type, event_version,
                aggregate_type, aggregate_id, aggregate_sequence, payload, occurred_at, correlation_id,
                causation_id, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String INSERT_DELIVERY =
            """
            INSERT INTO runtime.outbox_delivery (tenant_id, consumer, event_id, status, attempt_count,
                replay_count, next_attempt_at, created_at)
            VALUES (?, ?, ?, 'PENDING', 0, 0, ?, ?)
            """;
    private static final String UPSERT_SCHEDULE =
            """
            INSERT INTO runtime.work_schedule (tenant_id, next_due_at) VALUES (?, ?)
            ON CONFLICT (tenant_id) DO UPDATE SET
                next_due_at = LEAST(runtime.work_schedule.next_due_at, EXCLUDED.next_due_at)
            """;

    private final OutboxConsumerRegistry registry;

    public JdbcOutboxPublisher(OutboxConsumerRegistry registry) {
        if (registry == null) throw OutboxRules.invalid();
        this.registry = registry;
    }

    @Override
    public PublicationReceipt publish(Connection connection, UUID tenantId, OutboxMessage message, Instant now) {
        if (connection == null || message == null) throw OutboxRules.invalid();
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireInstant(now);
        List<String> consumers = registry.requireConsumers(message.eventType(), message.eventVersion());
        UUID eventId = UUID.randomUUID();
        Timestamp at = Timestamp.from(now);
        try {
            try (PreparedStatement statement = connection.prepareStatement(INSERT_EVENT)) {
                int index = 1;
                statement.setObject(index++, tenantId);
                statement.setObject(index++, eventId);
                statement.setString(index++, message.producer());
                statement.setString(index++, message.eventType());
                statement.setInt(index++, message.eventVersion());
                statement.setString(index++, message.aggregateType());
                statement.setString(index++, message.aggregateId());
                statement.setLong(index++, message.aggregateSequence());
                statement.setString(index++, message.payload());
                statement.setTimestamp(index++, Timestamp.from(message.occurredAt()));
                statement.setObject(index++, message.correlationId());
                statement.setObject(index++, message.causationId());
                statement.setTimestamp(index, at);
                if (statement.executeUpdate() != 1) throw new SQLException("Missing event insert result");
            }
            for (String consumer : consumers) {
                try (PreparedStatement statement = connection.prepareStatement(INSERT_DELIVERY)) {
                    statement.setObject(1, tenantId);
                    statement.setString(2, consumer);
                    statement.setObject(3, eventId);
                    statement.setTimestamp(4, at);
                    statement.setTimestamp(5, at);
                    if (statement.executeUpdate() != 1) throw new SQLException("Missing delivery insert result");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(UPSERT_SCHEDULE)) {
                statement.setObject(1, tenantId);
                statement.setTimestamp(2, at);
                if (statement.executeUpdate() != 1) throw new SQLException("Missing schedule upsert result");
            }
        } catch (SQLException failure) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, failure);
        }
        return new PublicationReceipt(eventId, consumers);
    }
}
