package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.domain.CommandFingerprint;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyException;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyPolicy;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRequest;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRules;
import com.authoritypro.platform.runtime.domain.CommandResult;
import com.authoritypro.platform.runtime.domain.CommandScope;
import com.authoritypro.platform.runtime.domain.IdempotencyErrorCode;
import com.authoritypro.platform.runtime.domain.SchedulerMisfirePolicy;
import com.authoritypro.platform.runtime.domain.SchedulerPolicy;
import com.authoritypro.platform.runtime.domain.WorkerIdentity;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CommandIdempotencyDomainTest {
    private static final UUID TENANT = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID COMPANY = UUID.fromString("10000000-0000-4000-8000-000000000002");
    private static final UUID SITE = UUID.fromString("10000000-0000-4000-8000-000000000003");
    private static final UUID ACTOR = UUID.fromString("10000000-0000-4000-8000-000000000004");
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");
    private static final String KEY = "command-key-0001";

    @Test
    void scopeRequiresTenantAndKeepsSiteInsideCompany() {
        assertEquals(new CommandScope(TENANT, null, null), CommandScope.ofTenant(TENANT));
        assertThrows(CommandIdempotencyException.class, () -> new CommandScope(null, null, null));
        assertThrows(CommandIdempotencyException.class, () -> new CommandScope(TENANT, null, SITE));
        CommandScope full = new CommandScope(TENANT, COMPANY, SITE);
        assertEquals(TENANT, full.tenantId());
        assertEquals(SITE, full.siteId());
    }

    @Test
    void fingerprintCoversLogicalIdentityContractVersionAndCanonicalInput() {
        String base = CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.create", 1, "{\"a\":1}");
        assertTrue(base.matches("[a-f0-9]{64}"));
        assertEquals(
                base, CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.create", 1, "{\"a\":1}"));
        assertNotEquals(
                base, CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.create", 1, "{\"a\":2}"));
        assertNotEquals(
                base, CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.create", 2, "{\"a\":1}"));
        assertNotEquals(
                base, CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.update", 1, "{\"a\":1}"));
        assertNotEquals(
                base,
                CommandFingerprint.compute(
                        new CommandScope(TENANT, COMPANY, null), "tenancy.task.create", 1, "{\"a\":1}"));
        assertNotEquals(
                base,
                CommandFingerprint.compute(
                        new CommandScope(TENANT, COMPANY, SITE), "tenancy.task.create", 1, "{\"a\":1}"));
        UUID otherTenant = UUID.randomUUID();
        assertNotEquals(
                base,
                CommandFingerprint.compute(CommandScope.ofTenant(otherTenant), "tenancy.task.create", 1, "{\"a\":1}"));
        assertThrows(
                CommandIdempotencyException.class,
                () -> CommandFingerprint.compute(null, "tenancy.task.create", 1, "{}"));
        assertThrows(
                CommandIdempotencyException.class,
                () -> CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.create", 0, "{}"));
    }

    @Test
    void rulesRejectInvalidTokensKeysReferencesAndOversizedInputs() {
        assertEquals("tenancy.task.create", CommandIdempotencyRules.requireContract("tenancy.task.create"));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireContract("Bad Contract"));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireContract(null));
        assertEquals(KEY, CommandIdempotencyRules.requireKey(KEY));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireKey("short"));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireKey("bad key!"));
        assertEquals(
                "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                CommandIdempotencyRules.requireFingerprint(
                        "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireFingerprint("ABC"));
        assertEquals("result:1", CommandIdempotencyRules.requireReference("result:1"));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireReference("-bad"));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireReference(null));
        assertEquals("{}", CommandIdempotencyRules.requireCanonicalInput("{}"));
        assertThrows(
                CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireCanonicalInput("bad\0value"));
        assertThrows(
                CommandIdempotencyException.class,
                () -> CommandIdempotencyRules.requireCanonicalInput("x".repeat(65_537)));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireUuid(null));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requireInstant(null));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyRules.requirePositiveVersion(0));
        CommandIdempotencyException invalid = CommandIdempotencyRules.invalid();
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_INPUT_INVALID, invalid.code());
    }

    @Test
    void requestResultAndPolicyBoundTheirInputs() {
        String fingerprint = CommandFingerprint.compute(CommandScope.ofTenant(TENANT), "tenancy.task.create", 1, "{}");
        CommandIdempotencyRequest request = new CommandIdempotencyRequest(
                CommandScope.ofTenant(TENANT), ACTOR, "tenancy.task.create", 1, KEY, fingerprint, NOW);
        assertEquals(TENANT, request.tenantId());
        assertThrows(
                CommandIdempotencyException.class,
                () -> new CommandIdempotencyRequest(null, ACTOR, "tenancy.task.create", 1, KEY, fingerprint, NOW));
        assertThrows(
                CommandIdempotencyException.class,
                () -> new CommandIdempotencyRequest(
                        CommandScope.ofTenant(TENANT), null, "tenancy.task.create", 1, KEY, fingerprint, NOW));
        assertThrows(
                CommandIdempotencyException.class,
                () -> new CommandIdempotencyRequest(
                        CommandScope.ofTenant(TENANT), ACTOR, "tenancy.task.create", 1, "short", fingerprint, NOW));

        assertEquals(new CommandResult("result:1", 3), new CommandResult("result:1", 3));
        assertThrows(CommandIdempotencyException.class, () -> new CommandResult("result:1", -1));

        assertEquals(Duration.ofHours(24), CommandIdempotencyPolicy.PRODUCTION.keyRetention());
        assertEquals(NOW.plus(Duration.ofHours(24)), CommandIdempotencyPolicy.PRODUCTION.expiresAt(NOW));
        assertThrows(CommandIdempotencyException.class, () -> new CommandIdempotencyPolicy(Duration.ZERO));
        assertThrows(CommandIdempotencyException.class, () -> new CommandIdempotencyPolicy(null));
        assertThrows(CommandIdempotencyException.class, () -> CommandIdempotencyPolicy.PRODUCTION.expiresAt(null));
        assertThrows(
                CommandIdempotencyException.class, () -> CommandIdempotencyPolicy.PRODUCTION.expiresAt(Instant.MAX));
    }

    @Test
    void workerIdentityIsTheBoundedTechnicalSchedulerActor() {
        WorkerIdentity worker = WorkerIdentity.scheduler("authority-pro-local-1");
        assertEquals("authority-pro-local-1", worker.workerId());
        assertEquals(WorkerIdentity.scheduler("authority-pro-local-1").actorId(), worker.actorId());
        assertThrows(OutboxDomainTestSupport.rejected(), () -> WorkerIdentity.scheduler("bad worker"));
        assertThrows(OutboxDomainTestSupport.rejected(), () -> WorkerIdentity.scheduler(null));
    }

    @Test
    void schedulerPolicyCoalescesOnlyTicksOlderThanOneInterval() {
        SchedulerPolicy policy = SchedulerPolicy.PRODUCTION;
        assertEquals(Duration.ofSeconds(1), policy.tickInterval());
        assertEquals(SchedulerMisfirePolicy.COALESCE_RUN_ONCE_ON_RECOVERY, policy.misfirePolicy());
        assertEquals(1, SchedulerMisfirePolicy.values().length);
        assertTrue(policy.misfired(NOW.minusMillis(1_100), NOW));
        assertEquals(false, policy.misfired(NOW.minusMillis(500), NOW));
        assertEquals(false, policy.misfired(NOW, NOW));
        assertThrows(OutboxDomainTestSupport.rejected(), () -> policy.misfired(null, NOW));
        assertThrows(OutboxDomainTestSupport.rejected(), () -> policy.misfired(NOW, null));
        assertThrows(
                OutboxDomainTestSupport.rejected(), () -> new SchedulerPolicy(Duration.ZERO, policy.misfirePolicy()));
        assertThrows(OutboxDomainTestSupport.rejected(), () -> new SchedulerPolicy(policy.tickInterval(), null));
    }

    private static final class OutboxDomainTestSupport {
        private static Class<? extends RuntimeException> rejected() {
            return com.authoritypro.platform.runtime.domain.OutboxRejectedException.class;
        }
    }
}
