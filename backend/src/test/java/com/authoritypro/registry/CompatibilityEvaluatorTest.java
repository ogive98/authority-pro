package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.CompatibilityQuery;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.CompatibilityResult;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompatibilityEvaluatorTest {
    private static final CompatibilityEvaluator EVALUATOR = new CompatibilityEvaluator();
    private static final String ID = "authority.f01.platform.runtime.alpha";

    private static TupleFact tuple(String outcome) {
        return tuple(ID, "0.1.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null, outcome);
    }

    private static TupleFact tuple(
            String id,
            String contract,
            String platform,
            String module,
            String manifest,
            String dialect,
            String data,
            String outcome) {
        List<String> evidence = outcome.equals("incompatible") || outcome.equals("unsupported")
                ? List.of()
                : List.of("evidence:release/2026-12-18");
        return new TupleFact(
                "0.1.0", id, contract, platform, module, manifest, dialect, data, outcome, evidence, "2026-12-18");
    }

    private static CompatibilityQuery query() {
        return new CompatibilityQuery(ID, "0.1.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null);
    }

    @Test
    void evaluatesTheSixClosedStatesAndOnlyTwoAreCompatible() {
        for (String state : List.of(
                "compatible",
                "compatible with warnings",
                "requires migration",
                "incompatible",
                "deprecated",
                "unsupported")) {
            CompatibilityResult result = EVALUATOR.evaluate(List.of(tuple(state)), query());
            assertEquals(ID, result.capabilityId());
            assertEquals(state, result.state());
            assertTrue(result.codes().isEmpty());
            assertEquals(state.equals("compatible") || state.equals("compatible with warnings"), result.compatible());
            assertTrue(CompatibilityEvaluator.knownState(result.state()));
        }
        assertTrue(CompatibilityEvaluator.knownState("unsupported"));
        assertFalse(CompatibilityEvaluator.knownState("untested"));
        assertFalse(CompatibilityEvaluator.knownState(null));
    }

    @Test
    void reportsUntestedCombinationsWithoutInventingASeventhState() {
        CompatibilityResult none = EVALUATOR.evaluate(List.of(), query());
        assertEquals("COMPATIBILITY_UNTESTED", none.codes().getFirst());
        assertNull(none.state());
        assertFalse(none.compatible());

        CompatibilityResult otherAxes = EVALUATOR.evaluate(
                List.of(tuple("compatible")),
                new CompatibilityQuery(ID, "0.1.0", "2.0.0", "0.2.0", "0.1.0", "0.1.0", null));
        assertEquals(List.of("COMPATIBILITY_UNTESTED"), otherAxes.codes());
        assertNull(otherAxes.state());

        assertEquals(
                List.of("INVALID_RECORD"), EVALUATOR.evaluate(null, query()).codes());
        CompatibilityResult nullQuery = EVALUATOR.evaluate(List.of(tuple("compatible")), null);
        assertEquals(List.of("INVALID_RECORD"), nullQuery.codes());
        assertNull(nullQuery.capabilityId());
    }

    @Test
    void failsClosedOnConflictingOutcomesAndToleratesIdenticalDuplicates() {
        CompatibilityResult conflict = EVALUATOR.evaluate(List.of(tuple("compatible"), tuple("unsupported")), query());
        assertEquals(List.of("CONTRACT_INCOMPATIBLE"), conflict.codes());
        assertNull(conflict.state());
        assertFalse(conflict.compatible());

        CompatibilityResult duplicates = EVALUATOR.evaluate(List.of(tuple("compatible"), tuple("compatible")), query());
        assertEquals("compatible", duplicates.state());
        assertTrue(duplicates.compatible());
        assertTrue(duplicates.codes().isEmpty());
    }

    @Test
    void rejectsMalformedTuplesAndQueries() {
        TupleFact badVersion = new TupleFact(
                "0.2.0",
                ID,
                "0.1.0",
                "1.0.0",
                "0.2.0",
                "0.1.0",
                "0.1.0",
                null,
                "compatible",
                List.of("evidence:release/2026-12-18"),
                "2026-12-18");
        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR.evaluate(List.of(badVersion), query()).codes());

        TupleFact missingEvidence = new TupleFact(
                "0.1.0", ID, "0.1.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null, "compatible", List.of(), "2026-12-18");
        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR.evaluate(List.of(missingEvidence), query()).codes());

        TupleFact badDate = new TupleFact(
                "0.1.0",
                ID,
                "0.1.0",
                "1.0.0",
                "0.2.0",
                "0.1.0",
                "0.1.0",
                null,
                "incompatible",
                List.of(),
                "2026-02-30");
        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR.evaluate(List.of(badDate), query()).codes());

        TupleFact badOutcome = new TupleFact(
                "0.1.0", ID, "0.1.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null, "live", List.of(), "2026-12-18");
        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR.evaluate(List.of(badOutcome), query()).codes());

        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR
                        .evaluate(
                                List.of(tuple("compatible")),
                                new CompatibilityQuery(
                                        "authority.bad", "0.1.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null))
                        .codes());
        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR
                        .evaluate(
                                List.of(tuple("compatible")),
                                new CompatibilityQuery(ID, "0.1", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null))
                        .codes());
    }

    @Test
    void isDeterministicIndependentOfTupleOrderAndDoesNotMutateInput() {
        TupleFact alpha = tuple(ID, "0.1.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null, "compatible");
        TupleFact beta = tuple(
                "authority.f01.platform.runtime.beta",
                "0.1.0",
                "1.0.0",
                "0.2.0",
                "0.1.0",
                "0.1.0",
                "0.1.0",
                "incompatible");
        List<TupleFact> forward = List.of(alpha, beta);
        List<TupleFact> reordered = List.of(beta, alpha);
        assertEquals(EVALUATOR.evaluate(forward, query()), EVALUATOR.evaluate(reordered, query()));
        assertEquals(alpha, forward.getFirst());
        assertEquals(2, forward.size());
        assertEquals(alpha.ref(), "authority.f01.platform.runtime.alpha@0.1.0/1.0.0/0.2.0/0.1.0/0.1.0/none");
    }

    @Test
    void rejectsNullEvidenceLeadingZeroVersionsAndOversizedIdentifiers() {
        TupleFact nullEvidence = new TupleFact(
                "0.1.0",
                ID,
                "0.1.0",
                "1.0.0",
                "0.2.0",
                "0.1.0",
                "0.1.0",
                null,
                "compatible",
                Arrays.asList((String) null),
                "2026-12-18");
        CompatibilityResult malformedTuple = EVALUATOR.evaluate(List.of(nullEvidence), query());
        assertEquals(List.of("INVALID_RECORD"), malformedTuple.codes());
        assertNull(malformedTuple.state());
        assertEquals(
                List.of("INVALID_RECORD"),
                EVALUATOR.evaluate(Arrays.asList((TupleFact) null), query()).codes());

        CompatibilityResult leadingZero = EVALUATOR.evaluate(
                List.of(tuple("compatible")),
                new CompatibilityQuery(ID, "01.0.0", "1.0.0", "0.2.0", "0.1.0", "0.1.0", null));
        assertEquals(List.of("INVALID_RECORD"), leadingZero.codes());
        assertNull(leadingZero.state());

        CompatibilityResult oversizedId = EVALUATOR.evaluate(
                List.of(tuple("compatible")),
                new CompatibilityQuery(
                        "authority.f01." + "a" + "-a".repeat(30000) + ".b.c",
                        "0.1.0",
                        "1.0.0",
                        "0.2.0",
                        "0.1.0",
                        "0.1.0",
                        null));
        assertEquals(List.of("INVALID_RECORD"), oversizedId.codes());
        assertNull(oversizedId.state());
    }
}
