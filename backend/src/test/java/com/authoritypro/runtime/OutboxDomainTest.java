package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.domain.ClaimedOutboxDelivery;
import com.authoritypro.platform.runtime.domain.OutboxConsumerException;
import com.authoritypro.platform.runtime.domain.OutboxConsumerRegistry;
import com.authoritypro.platform.runtime.domain.OutboxContext;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxMessage;
import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import com.authoritypro.platform.runtime.domain.OutboxRegistration;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.OutboxRules;
import com.authoritypro.platform.runtime.domain.OutboxStartingPosition;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxDomainTest {
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");
    private static final UUID TENANT = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID EVENT = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID TOKEN = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID CORRELATION = UUID.fromString("40000000-0000-4000-8000-000000000001");

    @Test
    void productionPolicyMatchesApprovedValuesAndGuardsRetentionWindows() {
        OutboxPolicy policy = OutboxPolicy.PRODUCTION;
        assertEquals(8, policy.maxAttempts());
        assertEquals(Duration.ofSeconds(1), policy.initialDelay());
        assertEquals(Duration.ofMinutes(5), policy.delayCap());
        assertEquals(Duration.ofSeconds(30), policy.defaultLease());
        assertEquals(Duration.ofHours(1), policy.publicationRetention());
        assertEquals(Duration.ofHours(24), policy.inboxRetention());
        assertEquals(Duration.ofHours(1), policy.replayWindow());
        assertEquals(8, policy.attemptBudget(0));
        assertEquals(16, policy.attemptBudget(1));
        assertEquals(24, policy.attemptBudget(2));

        assertEquals(1000, policy.backoffMillis(1, 0.0));
        assertEquals(1200, policy.backoffMillis(1, 0.8));
        assertEquals(1249, policy.backoffMillis(1, 0.999));
        assertEquals(2000, policy.backoffMillis(2, 0.0));
        assertEquals(4000, policy.backoffMillis(3, 0.0));
        assertEquals(32000, policy.backoffMillis(6, 0.0));
        assertEquals(64000, policy.backoffMillis(7, 0.0));
        assertEquals(128000, policy.backoffMillis(8, 0.0));
        assertEquals(256000, policy.backoffMillis(9, 0.0));
        assertEquals(300000, policy.backoffMillis(10, 0.0));
        assertEquals(300000, policy.backoffMillis(30, 0.9));

        OutboxRejectedException inboxGuard = assertThrows(
                OutboxRejectedException.class,
                () -> OutboxPolicy.validateRetentionWindows(
                        Duration.ofHours(1), Duration.ofHours(1), Duration.ofHours(1)));
        assertEquals(OutboxErrorCode.OUTBOX_INBOX_RETENTION_NOT_BEYOND_REPLAY_WINDOW, inboxGuard.code());
        OutboxRejectedException publicationGuard = assertThrows(
                OutboxRejectedException.class,
                () -> OutboxPolicy.validateRetentionWindows(
                        Duration.ofHours(25), Duration.ofHours(24), Duration.ofHours(1)));
        assertEquals(OutboxErrorCode.OUTBOX_PUBLICATION_RETENTION_OUTRUNS_INBOX, publicationGuard.code());
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxPolicy(
                        0,
                        Duration.ofSeconds(1),
                        Duration.ofSeconds(5),
                        Duration.ofSeconds(1),
                        Duration.ofHours(1),
                        Duration.ofHours(24),
                        Duration.ofHours(1)));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxPolicy(
                        8,
                        Duration.ofSeconds(6),
                        Duration.ofSeconds(5),
                        Duration.ofSeconds(1),
                        Duration.ofHours(1),
                        Duration.ofHours(24),
                        Duration.ofHours(1)));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxPolicy(
                        8,
                        Duration.ZERO,
                        Duration.ofSeconds(5),
                        Duration.ofSeconds(1),
                        Duration.ofHours(1),
                        Duration.ofHours(24),
                        Duration.ofHours(1)));
    }

    @Test
    void policyArithmeticRejectsInvalidArguments() {
        OutboxPolicy policy = OutboxPolicy.PRODUCTION;
        assertThrows(OutboxRejectedException.class, () -> policy.attemptBudget(-1));
        assertThrows(OutboxRejectedException.class, () -> policy.backoffMillis(0, 0.0));
        assertThrows(OutboxRejectedException.class, () -> policy.backoffMillis(1, -0.1));
        assertThrows(OutboxRejectedException.class, () -> policy.backoffMillis(1, 1.0));
        assertThrows(OutboxRejectedException.class, () -> policy.backoffMillis(1, Double.NaN));
    }

    @Test
    void messageAndRegistrationValidationRejectUnsafeContractValues() {
        OutboxMessage message = message("settings.changed", 1, "{}");
        assertEquals("settings.changed", message.eventType());
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "Bad Producer", "settings.changed", 1, "settings", "one", 1, "{}", NOW, CORRELATION, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer", "settings.changed", 0, "settings", "one", 1, "{}", NOW, CORRELATION, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer", "settings.changed", 1, "settings", "one", 0, "{}", NOW, CORRELATION, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer", "settings.changed", 1, "settings", "one", 1, "", NOW, CORRELATION, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer", "settings.changed", 1, "settings", "one", 1, "a\0b", NOW, CORRELATION, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer",
                        "settings.changed",
                        1,
                        "settings",
                        "one",
                        1,
                        "x".repeat(65537),
                        NOW,
                        CORRELATION,
                        null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer", "settings.changed", 1, "settings", "one", 1, "{}", null, CORRELATION, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> new OutboxMessage(
                        "producer", "settings.changed", 1, "settings", "one", 1, "{}", NOW, null, null));
        assertEquals(
                65536,
                new OutboxMessage(
                                "producer",
                                "settings.changed",
                                1,
                                "settings",
                                "one",
                                1,
                                "x".repeat(65536),
                                NOW,
                                CORRELATION,
                                null)
                        .payload()
                        .length());

        assertEquals(
                OutboxStartingPosition.NEW_EVENTS_ONLY,
                new OutboxRegistration("projection", "settings.changed", 1).startingPosition());
        assertThrows(OutboxRejectedException.class, () -> new OutboxRegistration("Consumer", "settings.changed", 1));
        assertThrows(OutboxRejectedException.class, () -> new OutboxRegistration("consumer", "settings.changed", 0));
        assertThrows(
                OutboxRejectedException.class, () -> new OutboxRegistration("consumer", "settings.changed", 1, null));
        assertThrows(OutboxRejectedException.class, () -> OutboxRules.requireAggregateId("bad aggregate"));
        assertThrows(OutboxRejectedException.class, () -> OutboxRules.requireWorkerId("bad worker"));
        assertThrows(OutboxRejectedException.class, () -> OutboxRules.requireErrorCode("bad code"));
        assertThrows(OutboxRejectedException.class, () -> OutboxRules.requirePositive(0));
        assertThrows(OutboxRejectedException.class, () -> OutboxRules.requireUuid(null));
        assertThrows(OutboxRejectedException.class, () -> OutboxRules.requireInstant(null));
        assertEquals("settings.changed-v1:aggregate", OutboxRules.requireAggregateId("settings.changed-v1:aggregate"));
        assertEquals("worker-A:01", OutboxRules.requireWorkerId("worker-A:01"));
        assertEquals("CONTRACT_MISMATCH_1", OutboxRules.requireErrorCode("CONTRACT_MISMATCH_1"));
    }

    @Test
    void registryIsAnExplicitAllowlistWithIndependentConsumerContracts() {
        OutboxConsumerRegistry registry = OutboxConsumerRegistry.of(List.of(
                new OutboxRegistration("projection", "settings.changed", 1),
                new OutboxRegistration("audit", "settings.changed", 1),
                new OutboxRegistration("fanout", "fanout.changed", 1)));
        assertEquals(List.of("audit", "fanout", "projection"), registry.consumers());
        assertEquals(List.of("projection", "audit"), registry.requireConsumers("settings.changed", 1));
        assertTrue(registry.containsConsumer("projection"));
        assertFalse(registry.containsConsumer("unknown"));
        assertFalse(registry.containsConsumer(null));
        OutboxRejectedException unregistered =
                assertThrows(OutboxRejectedException.class, () -> registry.requireConsumers("settings.changed", 2));
        assertEquals(OutboxErrorCode.OUTBOX_CONSUMER_UNREGISTERED, unregistered.code());

        assertThrows(OutboxRejectedException.class, () -> OutboxConsumerRegistry.of(null));
        assertThrows(
                OutboxRejectedException.class,
                () -> OutboxConsumerRegistry.of(
                        Arrays.asList(new OutboxRegistration("projection", "settings.changed", 1), null)));
        OutboxConsumerRegistry multiContract = OutboxConsumerRegistry.of(List.of(
                new OutboxRegistration("projection", "settings.changed", 1),
                new OutboxRegistration("projection", "other.changed", 1)));
        assertEquals(List.of("projection"), multiContract.consumers());
        assertEquals(List.of("projection"), multiContract.requireConsumers("settings.changed", 1));
        assertEquals(List.of("projection"), multiContract.requireConsumers("other.changed", 1));
        assertThrows(
                OutboxRejectedException.class,
                () -> OutboxConsumerRegistry.of(List.of(
                        new OutboxRegistration("projection", "settings.changed", 1),
                        new OutboxRegistration("projection", "settings.changed", 1))));

        ClaimedOutboxDelivery valid = delivery("projection", "settings.changed", 1, "{}", 1);
        registry.validateDelivery(valid);
        ClaimedOutboxDelivery wrongContract = delivery("audit", "settings.changed", 2, "{}", 1);
        OutboxRejectedException wrong =
                assertThrows(OutboxRejectedException.class, () -> registry.validateDelivery(wrongContract));
        assertEquals(OutboxErrorCode.OUTBOX_CONSUMER_CONTRACT_VIOLATION, wrong.code());
        assertThrows(OutboxRejectedException.class, () -> delivery("projection", "settings.changed", 1, "", 1));
        ClaimedOutboxDelivery unknownConsumer = delivery("unknown", "settings.changed", 1, "{}", 1);
        assertThrows(OutboxRejectedException.class, () -> registry.validateDelivery(unknownConsumer));
        assertThrows(OutboxRejectedException.class, () -> registry.validateDelivery(null));
    }

    @Test
    void claimedDeliveryAndConsumerExceptionValidateInputs() {
        assertThrows(OutboxRejectedException.class, () -> delivery("Bad", "settings.changed", 1, "{}", 1));
        assertThrows(OutboxRejectedException.class, () -> delivery("projection", "settings.changed", 1, "{}", 0));
        ClaimedOutboxDelivery delivery = delivery("projection", "settings.changed", 1, "{}", 1);
        assertEquals(TENANT, delivery.tenantId());
        assertEquals(1, delivery.attemptCount());
        assertEquals(UUID.fromString("00000000-0000-4000-8000-000000000001"), OutboxContext.SCHEDULER_ACTOR_ID);

        OutboxConsumerException deterministic = new OutboxConsumerException("CONTRACT_MISMATCH");
        assertEquals("CONTRACT_MISMATCH", deterministic.errorCode());
        assertEquals("CONTRACT_MISMATCH", deterministic.getMessage());
        OutboxConsumerException wrapped = new OutboxConsumerException("SCHEMA_INVALID", new IllegalStateException());
        assertEquals("SCHEMA_INVALID", wrapped.errorCode());
        assertThrows(OutboxRejectedException.class, () -> new OutboxConsumerException("bad code"));
        assertThrows(OutboxRejectedException.class, () -> new OutboxConsumerException(null));
    }

    private static OutboxMessage message(String eventType, int version, String payload) {
        return new OutboxMessage(
                "settings", eventType, version, "settings", "aggregate-1", 1, payload, NOW, CORRELATION, null);
    }

    private static ClaimedOutboxDelivery delivery(
            String consumer, String eventType, int version, String payload, int attemptCount) {
        return new ClaimedOutboxDelivery(
                TENANT,
                consumer,
                EVENT,
                "settings",
                "settings",
                "aggregate-1",
                1,
                eventType,
                version,
                payload,
                NOW,
                CORRELATION,
                null,
                TOKEN,
                attemptCount,
                0);
    }
}
