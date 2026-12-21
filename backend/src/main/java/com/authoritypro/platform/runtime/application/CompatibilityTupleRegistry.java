package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import java.util.List;

/**
 * Immutable in-memory projection written once at startup by {@link CompatibilityTupleAssembler}.
 * Every tuple is a validated recorded fact handed to {@link CompatibilityEvaluator}; an entry never
 * grants, installs, activates or executes anything. An unavailable registry is served as such,
 * never partially, and the packaged scan starts empty so every query stays untested.
 */
public record CompatibilityTupleRegistry(List<TupleFact> tuples, List<RecordResult> results, String unavailableReason) {

    public CompatibilityTupleRegistry {
        tuples = List.copyOf(tuples);
        results = List.copyOf(results);
    }

    public boolean available() {
        return unavailableReason == null;
    }

    public static CompatibilityTupleRegistry unavailable(String reason) {
        return new CompatibilityTupleRegistry(List.of(), List.of(), reason);
    }

    public enum Outcome {
        ACCEPTED,
        REJECTED
    }

    /**
     * Outcome of one scanned tuple record. {@code source} is the resource name, or its URL when two
     * resources share a name; {@code tupleRef} is the combination reference of the accepted fact;
     * {@code codes} is bounded.
     */
    public record RecordResult(String source, Outcome outcome, String tupleRef, List<String> codes) {
        public RecordResult {
            codes = List.copyOf(codes);
        }

        public boolean accepted() {
            return outcome == Outcome.ACCEPTED;
        }
    }
}
