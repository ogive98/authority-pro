package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator.LifecycleEvaluation;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator.LifecycleTransitionRequest;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ModuleCatalogueAssembler;
import com.authoritypro.platform.runtime.application.ModuleManifest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

class LifecyclePlanEvaluatorTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final CapabilityRegistryAssembler ASSEMBLER = new CapabilityRegistryAssembler();
    private static final LifecyclePlanEvaluator EVALUATOR = new LifecyclePlanEvaluator();
    private static final String ID = "authority.f01.platform.runtime.lifecycle-read";

    private static final String RECORD =
            """
            {
              "catalogueVersion": "0.1.0",
              "id": "authority.f01.platform.runtime.lifecycle-read",
              "technicalName": "lifecycleRead",
              "displayName": "Lifecycle read",
              "description": "Illustrative read-only declaration of a lifecycle state query; inert example, no implementation.",
              "publisher": "AUTHORITY Architecture",
              "owner": "Runtime",
              "domain": "runtime",
              "componentType": "Capability",
              "family": "F01",
              "version": "0.1.0",
              "contractVersion": "0.1.0",
              "status": "DOCUMENTÉ",
              "lifecycleState": "Draft",
              "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
              "extensions": {}
            }
            """;

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }

    private static ModuleCatalogue modules() {
        ModuleManifest manifest = new ModuleManifest(
                "0.1.0",
                "runtime",
                "0.1.0",
                "platform-module",
                "first-party",
                "compiled-first-party",
                List.of(),
                new ModuleManifest.Capabilities(List.of(), List.of()),
                List.of(),
                new ModuleManifest.DataOwnership(List.of()),
                new ModuleManifest.Ui(List.of()));
        return new ModuleCatalogue(
                List.of(new ModuleCatalogue.Entry(manifest, ModuleCatalogueAssembler.digest(bytes("module:runtime")))),
                null);
    }

    private static String record(String lifecycleState) {
        return RECORD.replace("\"lifecycleState\": \"Draft\"", "\"lifecycleState\": \"" + lifecycleState + "\"");
    }

    private static CapabilityRegistry registry(String lifecycleState) {
        Map<String, byte[]> input = new LinkedHashMap<>();
        input.put("lifecycle-read.json", bytes(record(lifecycleState)));
        return ASSEMBLER.assemble(input, modules(), MAPPER);
    }

    private static CapabilityRegistry registry() {
        return registry("Draft");
    }

    private static LifecycleTransitionRequest request(
            String componentId,
            String fromState,
            String toState,
            List<String> guardRefs,
            List<String> evidenceRefs,
            String ownerApprovalRef,
            String plannedAt) {
        return new LifecycleTransitionRequest(
                componentId, fromState, toState, guardRefs, evidenceRefs, ownerApprovalRef, plannedAt);
    }

    private static LifecycleTransitionRequest valid(String fromState, String toState) {
        return request(
                ID,
                fromState,
                toState,
                List.of("guard:runtime/verify-v1"),
                List.of("evidence:runtime/review-2026-12-18"),
                "owner:approval-2026-12-18",
                "2026-12-18");
    }

    private static LifecycleEvaluation evaluateForState(String state, String fromState, String toState) {
        return EVALUATOR.evaluate(registry(state), valid(fromState, toState));
    }

    @Test
    void closedTransitionTableAllowsExpectedTransitionsAndRefusesOthers() {
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Draft", "Validated"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Validated", "Approved"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Approved", "Available"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Available", "Enabled"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Enabled", "Disabled"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Disabled", "Retired"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Deprecated", "Archived"));
        assertTrue(LifecyclePlanEvaluator.allowedTransition("Retired", "Archived"));
        assertFalse(LifecyclePlanEvaluator.allowedTransition("Draft", "Enabled"));
        assertFalse(LifecyclePlanEvaluator.allowedTransition("Enabled", "Available"));
        assertFalse(LifecyclePlanEvaluator.allowedTransition("Archived", "Draft"));
        assertFalse(LifecyclePlanEvaluator.allowedTransition("Archived", "Archived"));
        assertFalse(LifecyclePlanEvaluator.allowedTransition(null, "Validated"));
        assertFalse(LifecyclePlanEvaluator.allowedTransition("Draft", null));
        assertEquals(List.of("Deprecated", "Disabled"), LifecyclePlanEvaluator.allowedTargets("Enabled"));
        assertTrue(LifecyclePlanEvaluator.allowedTargets("Archived").isEmpty());
        assertTrue(LifecyclePlanEvaluator.allowedTargets(null).isEmpty());
    }

    @Test
    void evaluatesAllowedTransitionsAgainstRegisteredLifecycleState() {
        LifecycleEvaluation draft = EVALUATOR.evaluate(registry(), valid("Draft", "Validated"));
        assertTrue(draft.allowed());
        assertTrue(draft.accepted());
        assertTrue(draft.codes().isEmpty());
        assertEquals(ID, draft.componentId());
        assertEquals("Draft", draft.fromState());
        assertEquals("Validated", draft.toState());

        assertTrue(evaluateForState("Validated", "Validated", "Approved").allowed());
        assertTrue(evaluateForState("Approved", "Approved", "Available").allowed());
        assertTrue(evaluateForState("Available", "Available", "Deprecated").allowed());
        assertTrue(evaluateForState("Enabled", "Enabled", "Disabled").allowed());
        assertTrue(evaluateForState("Disabled", "Disabled", "Enabled").allowed());
        assertTrue(evaluateForState("Deprecated", "Deprecated", "Retired").allowed());
        assertTrue(evaluateForState("Retired", "Retired", "Archived").allowed());
        assertEquals(ID, registry().capabilities().getFirst().catalogueId());
        assertEquals("Draft", registry().capabilities().getFirst().lifecycleState());
    }

    @Test
    void refusesUnknownComponentFromStateConflictAndTransitionOutsideTable() {
        LifecycleEvaluation unknown = EVALUATOR.evaluate(
                registry(),
                request(
                        "authority.f01.platform.runtime.absent",
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertFalse(unknown.allowed());
        assertEquals(List.of("CAPABILITY_UNKNOWN"), unknown.codes());

        LifecycleEvaluation conflict = EVALUATOR.evaluate(registry(), valid("Validated", "Approved"));
        assertFalse(conflict.allowed());
        assertEquals(List.of("LIFECYCLE_STATE_CONFLICT"), conflict.codes());

        LifecycleEvaluation outsideTable = EVALUATOR.evaluate(registry(), valid("Draft", "Enabled"));
        assertFalse(outsideTable.allowed());
        assertEquals(List.of("INVALID_TRANSITION"), outsideTable.codes());

        LifecycleEvaluation sameState = EVALUATOR.evaluate(registry(), valid("Draft", "Draft"));
        assertFalse(sameState.allowed());
        assertEquals(List.of("INVALID_TRANSITION"), sameState.codes());
    }

    @Test
    void requiresGuardsEvidenceOwnerApprovalAndPlannedDate() {
        LifecycleEvaluation noGuards = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Validated",
                        List.of(),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertEquals(List.of("GUARD_REQUIRED"), noGuards.codes());

        LifecycleEvaluation noEvidence = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of(),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertEquals(List.of("EVIDENCE_REQUIRED"), noEvidence.codes());

        LifecycleEvaluation invalidReferences = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Validated",
                        List.of("bad reference!"),
                        List.of("x".repeat(257)),
                        "owner approval",
                        "2026-12-18"));
        assertEquals(List.of("INVALID_REFERENCE"), invalidReferences.codes());

        LifecycleEvaluation badDate = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-02-30"));
        assertEquals(List.of("INVALID_DATE"), badDate.codes());

        LifecycleEvaluation missing =
                EVALUATOR.evaluate(registry(), request(ID, "Draft", "Validated", null, null, null, null));
        assertFalse(missing.allowed());
        assertEquals(List.of("MISSING_FIELD"), missing.codes());
    }

    @Test
    void refusesMalformedIdentifierAndStateShapes() {
        LifecycleEvaluation nullRequest = EVALUATOR.evaluate(registry(), null);
        assertFalse(nullRequest.allowed());
        assertEquals(List.of("INVALID_RECORD"), nullRequest.codes());
        assertEquals(null, nullRequest.componentId());

        LifecycleEvaluation invalidId = EVALUATOR.evaluate(
                registry(),
                request(
                        "authority.bad",
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertEquals(List.of("INVALID_IDENTIFIER"), invalidId.codes());

        String oversized = "authority.f01.platform." + "a".repeat(116);
        LifecycleEvaluation oversizedId = EVALUATOR.evaluate(
                registry(),
                request(
                        oversized,
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertEquals(List.of("INVALID_IDENTIFIER"), oversizedId.codes());

        LifecycleEvaluation invalidEnum = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Live",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertEquals(List.of("INVALID_ENUM"), invalidEnum.codes());

        LifecycleEvaluation nullField = EVALUATOR.evaluate(
                registry(),
                request(
                        null,
                        null,
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertEquals(List.of("MISSING_FIELD"), nullField.codes());
    }

    @Test
    void failsClosedWhenRegistryUnavailableAndRepeatsDeterministically() {
        CapabilityRegistry unavailable = ASSEMBLER.assemble(Map.of(), ModuleCatalogue.unavailable("OVERSIZED"), MAPPER);
        LifecycleEvaluation refused = EVALUATOR.evaluate(unavailable, valid("Draft", "Validated"));
        assertFalse(refused.allowed());
        assertEquals(List.of("MODULE_CATALOGUE_UNAVAILABLE"), refused.codes());
        LifecycleEvaluation nullRegistry = EVALUATOR.evaluate(null, valid("Draft", "Validated"));
        assertEquals(List.of("REGISTRY_UNAVAILABLE"), nullRegistry.codes());

        CapabilityRegistry registry = registry();
        LifecycleEvaluation first = EVALUATOR.evaluate(registry, valid("Draft", "Validated"));
        LifecycleEvaluation second = EVALUATOR.evaluate(registry, valid("Draft", "Validated"));
        assertEquals(first, second);
        assertEquals("Draft", registry.capabilities().getFirst().lifecycleState());
    }

    @Test
    void toleratesNullListElementsAndBoundsOversizedIdentifiers() {
        LifecycleEvaluation nullGuard = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Validated",
                        Arrays.asList((String) null),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertFalse(nullGuard.allowed());
        assertEquals(List.of("INVALID_REFERENCE"), nullGuard.codes());

        LifecycleEvaluation nullEvidence = EVALUATOR.evaluate(
                registry(),
                request(
                        ID,
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        Arrays.asList((String) null),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertFalse(nullEvidence.allowed());
        assertEquals(List.of("INVALID_REFERENCE"), nullEvidence.codes());

        LifecycleEvaluation oversizedId = EVALUATOR.evaluate(
                registry(),
                request(
                        "authority.f01." + "a" + "-a".repeat(30000) + ".b.c",
                        "Draft",
                        "Validated",
                        List.of("guard:runtime/verify-v1"),
                        List.of("evidence:runtime/review-2026-12-18"),
                        "owner:approval-2026-12-18",
                        "2026-12-18"));
        assertFalse(oversizedId.allowed());
        assertEquals(List.of("INVALID_IDENTIFIER"), oversizedId.codes());
    }
}
