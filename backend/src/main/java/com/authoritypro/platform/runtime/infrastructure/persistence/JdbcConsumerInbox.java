package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.application.ConsumerInbox;
import com.authoritypro.platform.runtime.application.InboxEffects;
import com.authoritypro.platform.runtime.domain.InboxOutcome;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.OutboxRules;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/** JDBC receipt deduplication: no connection is opened and no transaction is committed here. */
public final class JdbcConsumerInbox implements ConsumerInbox {
    private static final String INSERT_RECEIPT =
            """
            INSERT INTO runtime.inbox (tenant_id, consumer, event_id, processed_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (tenant_id, consumer, event_id) DO NOTHING
            """;

    private final RuntimeMetrics metrics;

    public JdbcConsumerInbox() {
        this(RuntimeMetrics.noop());
    }

    public JdbcConsumerInbox(RuntimeMetrics metrics) {
        this.metrics = metrics == null ? RuntimeMetrics.noop() : metrics;
    }

    @Override
    public InboxOutcome consume(
            Connection connection,
            UUID tenantId,
            String consumer,
            UUID eventId,
            Instant processedAt,
            InboxEffects effects) {
        if (connection == null || effects == null) throw OutboxRules.invalid();
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireContractToken(consumer, 96);
        OutboxRules.requireUuid(eventId);
        OutboxRules.requireInstant(processedAt);
        int inserted;
        try (PreparedStatement statement = connection.prepareStatement(INSERT_RECEIPT)) {
            statement.setObject(1, tenantId);
            statement.setString(2, consumer);
            statement.setObject(3, eventId);
            statement.setTimestamp(4, Timestamp.from(processedAt));
            inserted = statement.executeUpdate();
        } catch (SQLException failure) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, failure);
        }
        if (inserted == 0) {
            metrics.inboxDuplicate(consumer);
            return InboxOutcome.DUPLICATE;
        }
        try {
            effects.apply(connection);
        } catch (SQLException failure) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, failure);
        }
        return InboxOutcome.APPLIED;
    }
}
