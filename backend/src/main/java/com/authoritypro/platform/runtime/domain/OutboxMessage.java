package com.authoritypro.platform.runtime.domain;

import java.time.Instant;
import java.util.UUID;

public record OutboxMessage(
        String producer,
        String eventType,
        int eventVersion,
        String aggregateType,
        String aggregateId,
        long aggregateSequence,
        String payload,
        Instant occurredAt,
        UUID correlationId,
        UUID causationId) {
    public OutboxMessage {
        producer = OutboxRules.requireContractToken(producer, 96);
        eventType = OutboxRules.requireContractToken(eventType, 128);
        if (eventVersion <= 0) {
            throw OutboxRules.invalid();
        }
        aggregateType = OutboxRules.requireContractToken(aggregateType, 64);
        aggregateId = OutboxRules.requireAggregateId(aggregateId);
        if (aggregateSequence <= 0) {
            throw OutboxRules.invalid();
        }
        payload = OutboxRules.requirePayload(payload);
        occurredAt = OutboxRules.requireInstant(occurredAt);
        correlationId = OutboxRules.requireUuid(correlationId);
    }
}
