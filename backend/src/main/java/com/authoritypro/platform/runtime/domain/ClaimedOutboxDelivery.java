package com.authoritypro.platform.runtime.domain;

import java.time.Instant;
import java.util.UUID;

public record ClaimedOutboxDelivery(
        UUID tenantId,
        String consumer,
        UUID eventId,
        String producer,
        String aggregateType,
        String aggregateId,
        long aggregateSequence,
        String eventType,
        int eventVersion,
        String payload,
        Instant occurredAt,
        UUID correlationId,
        UUID causationId,
        UUID leaseToken,
        int attemptCount,
        int replayCount) {
    public ClaimedOutboxDelivery {
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireContractToken(consumer, 96);
        OutboxRules.requireUuid(eventId);
        OutboxRules.requireUuid(leaseToken);
        if (producer == null
                || aggregateType == null
                || aggregateId == null
                || aggregateSequence <= 0
                || eventType == null
                || eventVersion <= 0
                || payload == null
                || payload.isEmpty()
                || occurredAt == null
                || correlationId == null
                || attemptCount < 1
                || replayCount < 0) {
            throw OutboxRules.invalid();
        }
    }
}
