package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.WorkflowAction;
import com.authoritypro.platform.runtime.application.WorkflowAuthorizationRequest;
import com.authoritypro.platform.runtime.application.WorkflowSimulationResult;
import com.authoritypro.platform.runtime.application.WorkflowStepContext;
import com.authoritypro.platform.runtime.application.WorkflowStepRegistration;
import com.authoritypro.platform.runtime.application.WorkflowStepRegistry;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxRegistration;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.WorkflowCompensationStatus;
import com.authoritypro.platform.runtime.domain.WorkflowDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowErrorCode;
import com.authoritypro.platform.runtime.domain.WorkflowEvents;
import com.authoritypro.platform.runtime.domain.WorkflowHistoryEvent;
import com.authoritypro.platform.runtime.domain.WorkflowInstanceState;
import com.authoritypro.platform.runtime.domain.WorkflowPhase;
import com.authoritypro.platform.runtime.domain.WorkflowPolicy;
import com.authoritypro.platform.runtime.domain.WorkflowRejectedException;
import com.authoritypro.platform.runtime.domain.WorkflowRules;
import com.authoritypro.platform.runtime.domain.WorkflowStepDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowStepException;
import com.authoritypro.platform.runtime.domain.WorkflowStepMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkflowDomainTest {
    private static final UUID TENANT = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID ACTOR = UUID.fromString("20000000-0000-4000-8000-000000000002");
    private static final UUID INSTANCE = UUID.fromString("20000000-0000-4000-8000-000000000003");
    private static final UUID CORRELATION = UUID.fromString("20000000-0000-4000-8000-000000000004");
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");

    @Test
    void policyUsesProductionBoundsAndBoundedExponentialBackoff() {
        WorkflowPolicy policy = WorkflowPolicy.PRODUCTION;
        assertEquals(8, policy.maxStepAttempts());
        assertEquals(Duration.ofSeconds(1), policy.initialRetryDelay());
        assertEquals(Duration.ofMinutes(5), policy.retryDelayCap());
        assertEquals(Duration.ofSeconds(30), policy.defaultLease());
        assertEquals(64, policy.maxSteps());
        assertEquals(65536, policy.maxPayloadBytes());

        assertEquals(1000, policy.backoffMillis(1, 0.0));
        assertEquals(2000, policy.backoffMillis(2, 0.0));
        assertEquals(4000, policy.backoffMillis(3, 0.0));
        assertEquals(8000, policy.backoffMillis(4, 0.0));
        assertEquals(300_000, policy.backoffMillis(30, 0.0));
        assertEquals(1125, policy.backoffMillis(1, 0.5));
        assertEquals(300_000, policy.backoffMillis(30, 0.99));

        assertEquals(Duration.ofSeconds(1), policy.leaseFor(1));
        assertEquals(Duration.ofSeconds(30), policy.leaseFor(30));
        assertEquals(Duration.ofSeconds(30), policy.leaseFor(3600));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> policy.backoffMillis(0, 0.0));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> policy.backoffMillis(1, -0.1));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> policy.backoffMillis(1, 1.0));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> policy.leaseFor(0));

        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowPolicy(
                        0, Duration.ofSeconds(1), Duration.ofMinutes(5), Duration.ofSeconds(30), 64, 65536));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowPolicy(
                        9, Duration.ofSeconds(1), Duration.ofMinutes(5), Duration.ofSeconds(30), 64, 65536));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowPolicy(
                        8, Duration.ofMinutes(2), Duration.ofMinutes(1), Duration.ofSeconds(30), 64, 65536));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowPolicy(8, Duration.ZERO, Duration.ofMinutes(5), Duration.ofSeconds(30), 64, 65536));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowPolicy(
                        8, Duration.ofSeconds(1), Duration.ofMinutes(5), Duration.ofSeconds(30), 65, 65536));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowPolicy(
                        8, Duration.ofSeconds(1), Duration.ofMinutes(5), Duration.ofSeconds(30), 64, 65537));
    }

    @Test
    void definitionsValidateContiguousUniqueStepsAndApprovalCompensationRules() {
        WorkflowStepDefinition first = normal(1, "step.one", "contract.one", 2, 15, null, null);
        WorkflowStepDefinition second = normal(2, "step.two", "contract.two", 1, 30, "comp.two", 1);
        WorkflowDefinition definition = new WorkflowDefinition("orders.fulfil", 2, List.of(first, second));
        assertEquals(first, definition.step(1).orElseThrow());
        assertEquals(second, definition.requireStep(2));
        assertTrue(second.hasCompensation());
        assertFalse(first.hasCompensation());
        assertTrue(definition.step(0).isEmpty());
        assertTrue(definition.step(3).isEmpty());
        assertCode(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT, () -> definition.requireStep(9));

        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID, () -> new WorkflowDefinition("orders.fulfil", 0, List.of(first)));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> new WorkflowDefinition("orders.fulfil", 1, List.of()));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowDefinition(
                        "orders.fulfil", 1, List.of(normal(2, "step.one", "contract.one", 1, 30, null, null))));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowDefinition(
                        "orders.fulfil",
                        1,
                        List.of(
                                normal(1, "step.same", "contract.one", 1, 30, null, null),
                                normal(2, "step.same", "contract.two", 1, 30, null, null))));
        List<WorkflowStepDefinition> tooMany = Collections.nCopies(65, first);
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> new WorkflowDefinition("orders.fulfil", 1, tooMany));

        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(0, "step.one", "contract.one", 1, 30, null, null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(65, "step.one", "contract.one", 1, 30, null, null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "Step.One", "contract.one", 1, 30, null, null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "Contract.One", 1, 30, null, null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "contract.one", 0, 30, null, null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "contract.one", 1, 0, null, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "contract.one", 1, 3601, null, null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "contract.one", 9, 30, null, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> normal(1, "step.one", "contract.one", 1, 30, "comp.one", null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "contract.one", 1, 30, null, 1));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID, () -> normal(1, "step.one", "contract.one", 1, 30, "comp.one", 0));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepDefinition(
                        1, "step.approval", "approval.gate", 1, WorkflowStepMode.APPROVAL, 1, 30, "comp.one", 1));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepDefinition(1, "step.approval", "approval.gate", 1, null, 1, 30, null, null));
        WorkflowStepDefinition approval = new WorkflowStepDefinition(
                1, "step.approval", "approval.gate", 1, WorkflowStepMode.APPROVAL, 1, 30, null, null);
        assertFalse(approval.hasCompensation());
    }

    @Test
    void rulesValidateTokensCodesPayloadsAndCanonicalInputs() {
        assertEquals("a.b-c_1", WorkflowRules.requireToken("a.b-c_1"));
        assertEquals("step.one", WorkflowRules.requireStepToken("step.one"));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireToken("Bad"));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireToken(""));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireToken("a".repeat(129)));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireStepToken("a".repeat(65)));
        assertNull(WorkflowRules.requireDetailCodeNullable(null));
        assertEquals("OK_1:detail", WorkflowRules.requireDetailCodeNullable("OK_1:detail"));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireDetailCodeNullable(""));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireDetailCodeNullable("has space"));
        assertEquals("TEST_ERROR_1", WorkflowRules.requireErrorCode("TEST_ERROR_1"));
        assertEquals("TEST_ERROR_1", WorkflowRules.requireStoredErrorCode("TEST_ERROR_1"));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireErrorCode("lower"));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireErrorCode("A".repeat(65)));

        assertEquals("{}", WorkflowRules.requirePayload("{}", 2));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requirePayload("", 2));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requirePayload("a\0b", 3));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requirePayload("€", 2));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requirePayload("abc", 0));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireUuid(null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.requireInstant(null));

        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", WorkflowRules.sha256Hex("abc"));

        WorkflowDefinition one = new WorkflowDefinition(
                "orders.fulfil", 1, List.of(normal(1, "step.one", "contract.one", 1, 30, null, null)));
        WorkflowDefinition two = new WorkflowDefinition(
                "orders.fulfil", 2, List.of(normal(1, "step.one", "contract.one", 1, 30, null, null)));
        assertNotEquals(WorkflowRules.canonicalDefinition(one), WorkflowRules.canonicalDefinition(two));
        assertEquals("orders.fulfil|1|1:step.one:contract.one:1:NORMAL:1:30::", WorkflowRules.canonicalDefinition(one));
        String start = WorkflowRules.canonicalStart("orders.fulfil", 1, CORRELATION, "{}");
        assertEquals("orders.fulfil|1|" + CORRELATION + "|" + WorkflowRules.sha256Hex("{}"), start);
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> WorkflowRules.canonicalStart("orders.fulfil", 0, CORRELATION, "{}"));
        assertEquals(INSTANCE + "|", WorkflowRules.canonicalInstanceCommand(INSTANCE, null));
        assertEquals(INSTANCE + "|OK", WorkflowRules.canonicalInstanceCommand(INSTANCE, "OK"));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowRules.canonicalInstanceCommand(null, "OK"));
    }

    @Test
    void eventsAreTypedRegisteredAndOmitSensitivePayload() {
        assertEquals(9, WorkflowEvents.TYPES.size());
        assertEquals(9, List.copyOf(WorkflowEvents.TYPES).size());
        for (String type : WorkflowEvents.TYPES) {
            assertTrue(type.startsWith("workflow."));
        }
        List<OutboxRegistration> registrations = WorkflowEvents.registrationsFor("workflow-observer");
        assertEquals(9, registrations.size());
        assertEquals(
                WorkflowEvents.TYPES,
                registrations.stream().map(OutboxRegistration::eventType).toList());
        for (OutboxRegistration registration : registrations) {
            assertEquals("workflow-observer", registration.consumerId());
            assertEquals(1, registration.eventVersion());
        }
        OutboxRejectedException badConsumer =
                assertThrows(OutboxRejectedException.class, () -> WorkflowEvents.registrationsFor("Bad Consumer"));
        assertEquals(OutboxErrorCode.OUTBOX_INPUT_INVALID, badConsumer.code());

        String full = WorkflowEvents.payload(
                "orders.fulfil", 2, INSTANCE, WorkflowInstanceState.COMPENSATING, 3, "APPROVAL_REJECTED");
        assertTrue(full.contains("\"workflowKey\":\"orders.fulfil\""));
        assertTrue(full.contains("\"definitionVersion\":2"));
        assertTrue(full.contains("\"instanceId\":\"" + INSTANCE + "\""));
        assertTrue(full.contains("\"state\":\"COMPENSATING\""));
        assertTrue(full.contains("\"stepOrder\":3"));
        assertTrue(full.contains("\"detail\":\"APPROVAL_REJECTED\""));
        assertFalse(full.contains("inputPayload"));
        assertFalse(full.contains("secret"));
        String minimal =
                WorkflowEvents.payload("orders.fulfil", 1, INSTANCE, WorkflowInstanceState.COMPLETED, null, null);
        assertEquals(
                "{\"workflowKey\":\"orders.fulfil\",\"definitionVersion\":1,\"instanceId\":\"" + INSTANCE
                        + "\",\"state\":\"COMPLETED\"}",
                minimal);
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> WorkflowEvents.payload("orders.fulfil", 1, INSTANCE, WorkflowInstanceState.RUNNING, 0, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> WorkflowEvents.payload("orders.fulfil", 1, INSTANCE, WorkflowInstanceState.RUNNING, 65, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> WorkflowEvents.payload("orders.fulfil", 1, null, WorkflowInstanceState.RUNNING, null, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> WorkflowEvents.payload("orders.fulfil", 1, INSTANCE, null, null, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> WorkflowEvents.payload(
                        "orders.fulfil", 1, INSTANCE, WorkflowInstanceState.RUNNING, null, "has space"));
    }

    @Test
    void stepRegistryRequiresExactContractVersionAndUniqueHandlers() {
        WorkflowStepRegistration first = new WorkflowStepRegistration("contract.one", 1, (context, connection) -> {});
        WorkflowStepRegistration second = new WorkflowStepRegistration("contract.two", 2, (context, connection) -> {});
        WorkflowStepRegistry registry = WorkflowStepRegistry.of(List.of(first, second));
        assertEquals(2, registry.size());
        assertTrue(registry.contains("contract.one", 1));
        assertFalse(registry.contains("contract.one", 2));
        assertTrue(registry.contains("contract.two", 2));
        assertEquals(first.handler(), registry.requireHandler("contract.one", 1));
        assertCode(WorkflowErrorCode.WORKFLOW_STEP_UNREGISTERED, () -> registry.requireHandler("contract.missing", 1));

        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowStepRegistry.of(null));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> WorkflowStepRegistry.of(List.of(first, first)));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> new WorkflowStepRegistration("Bad", 1, (c, x) -> {}));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepRegistration("contract.one", 0, (c, x) -> {}));
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> new WorkflowStepRegistration("contract.one", 1, null));
    }

    @Test
    void contextsSimulationsAndExceptionsValidateBounds() {
        WorkflowStepContext context = new WorkflowStepContext(
                TENANT,
                INSTANCE,
                "orders.fulfil",
                1,
                CORRELATION,
                ACTOR,
                2,
                "step.two",
                "contract.two",
                1,
                WorkflowPhase.COMPENSATION,
                2,
                3,
                "{\"id\":1}",
                NOW.plusSeconds(30),
                NOW);
        assertEquals(WorkflowPhase.COMPENSATION, context.phase());
        assertEquals(2, context.attemptCount());
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepContext(
                        TENANT,
                        INSTANCE,
                        "orders.fulfil",
                        1,
                        CORRELATION,
                        ACTOR,
                        0,
                        "step.two",
                        "contract.two",
                        1,
                        WorkflowPhase.STEP,
                        1,
                        3,
                        "{}",
                        NOW.plusSeconds(30),
                        NOW));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepContext(
                        TENANT,
                        INSTANCE,
                        "orders.fulfil",
                        1,
                        CORRELATION,
                        ACTOR,
                        1,
                        "step.two",
                        "contract.two",
                        1,
                        WorkflowPhase.STEP,
                        0,
                        3,
                        "{}",
                        NOW.plusSeconds(30),
                        NOW));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepContext(
                        TENANT,
                        INSTANCE,
                        "orders.fulfil",
                        1,
                        CORRELATION,
                        ACTOR,
                        1,
                        "step.two",
                        "contract.two",
                        1,
                        WorkflowPhase.STEP,
                        1,
                        9,
                        "{}",
                        NOW.plusSeconds(30),
                        NOW));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowStepContext(
                        TENANT,
                        INSTANCE,
                        "orders.fulfil",
                        1,
                        CORRELATION,
                        ACTOR,
                        1,
                        "step.two",
                        "contract.two",
                        1,
                        WorkflowPhase.STEP,
                        1,
                        3,
                        "",
                        NOW.plusSeconds(30),
                        NOW));

        WorkflowAuthorizationRequest request = new WorkflowAuthorizationRequest(
                TENANT,
                ACTOR,
                null,
                WorkflowAction.EXECUTE_STEP,
                "orders.fulfil",
                1,
                INSTANCE,
                2,
                "step.two",
                "contract.two",
                1,
                CORRELATION,
                NOW);
        assertEquals(ACTOR, request.initiatorActorId());
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowAuthorizationRequest(
                        TENANT, ACTOR, null, null, null, null, null, null, null, null, null, null, NOW));
        assertCode(
                WorkflowErrorCode.WORKFLOW_INVALID,
                () -> new WorkflowAuthorizationRequest(
                        TENANT, ACTOR, null, WorkflowAction.START, null, 0, null, null, null, null, null, null, NOW));

        WorkflowSimulationResult simulation = new WorkflowSimulationResult("orders.fulfil", 1, List.of(), 0, 0, true);
        assertTrue(simulation.handlerCoverageComplete());
        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkflowSimulationResult("orders.fulfil", 0, List.of(), 0, 0, true));
        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkflowSimulationResult("orders.fulfil", 1, null, 0, 0, true));
        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkflowSimulationResult("orders.fulfil", 1, List.of(), -1, 0, true));

        WorkflowStepException defaultDeterministic = new WorkflowStepException("TEST_FAILURE");
        assertEquals("TEST_FAILURE", defaultDeterministic.errorCode());
        assertTrue(defaultDeterministic.deterministic());
        WorkflowStepException transientFailure = new WorkflowStepException("TEST_TRANSIENT", false);
        assertFalse(transientFailure.deterministic());
        assertCode(WorkflowErrorCode.WORKFLOW_INVALID, () -> new WorkflowStepException("bad code"));

        WorkflowRejectedException rejected = new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STATE_CONFLICT);
        assertEquals(WorkflowErrorCode.WORKFLOW_STATE_CONFLICT, rejected.code());
        assertEquals("WORKFLOW_STATE_CONFLICT", rejected.getMessage());
        assertEquals(18, WorkflowHistoryEvent.values().length);
        assertTrue(WorkflowInstanceState.COMPLETED.terminal());
        assertTrue(WorkflowInstanceState.FAILED.terminal());
        assertTrue(WorkflowInstanceState.CANCELLED.terminal());
        assertFalse(WorkflowInstanceState.COMPENSATING.terminal());
        assertTrue(WorkflowInstanceState.RUNNING.active());
        assertTrue(WorkflowInstanceState.COMPENSATING.active());
        assertTrue(WorkflowCompensationStatus.COMPLETED.terminal());
        assertFalse(WorkflowCompensationStatus.PENDING.terminal());
    }

    private static WorkflowStepDefinition normal(
            int order,
            String key,
            String contract,
            int maxAttempts,
            int timeoutSeconds,
            String compensationContract,
            Integer compensationVersion) {
        return new WorkflowStepDefinition(
                order,
                key,
                contract,
                1,
                WorkflowStepMode.NORMAL,
                maxAttempts,
                timeoutSeconds,
                compensationContract,
                compensationVersion);
    }

    private static void assertCode(WorkflowErrorCode expected, org.junit.jupiter.api.function.Executable executable) {
        WorkflowRejectedException failure = assertThrows(WorkflowRejectedException.class, executable);
        assertEquals(expected, failure.code());
    }
}
