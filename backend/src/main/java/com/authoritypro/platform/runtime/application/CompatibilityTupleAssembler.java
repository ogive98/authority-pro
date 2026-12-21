package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleKey;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRecordValidator.Validation;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry.Outcome;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry.RecordResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Single writer of the compatibility tuple registry. Each scanned record is validated and reported
 * with bounded codes; records whose combination carries conflicting outcomes fail closed with no
 * winner, while identical combinations with the same outcome stay accepted. The result never
 * installs, activates, grants or evaluates compatibility.
 */
public final class CompatibilityTupleAssembler {
    public static final String MALFORMED_JSON = "MALFORMED_JSON";
    public static final String CONTRACT_INCOMPATIBLE = CompatibilityEvaluator.CONTRACT_INCOMPATIBLE;
    public static final String TUPLE_LIMIT_EXCEEDED = "TUPLE_LIMIT_EXCEEDED";

    public CompatibilityTupleRegistry assemble(Map<String, byte[]> tupleDescriptors, JsonMapper mapper) {
        Map<String, byte[]> inputs = tupleDescriptors == null ? Map.of() : new TreeMap<>(tupleDescriptors);
        List<RecordResult> results = new ArrayList<>();
        List<Accepted> accepted = new ArrayList<>();
        for (Map.Entry<String, byte[]> input : inputs.entrySet()) {
            String source = input.getKey();
            byte[] bytes = input.getValue();
            if (bytes == null) {
                results.add(rejected(source, List.of(CompatibilityTupleRecordValidator.INVALID_RECORD)));
                continue;
            }
            if (bytes.length > CompatibilityTupleRecordValidator.MAX_RECORD_BYTES) {
                results.add(rejected(source, List.of(CompatibilityTupleRecordValidator.RECORD_OVERSIZED)));
                continue;
            }
            JsonNode root;
            try {
                root = mapper.readTree(bytes);
            } catch (JacksonException malformed) {
                results.add(rejected(source, List.of(MALFORMED_JSON)));
                continue;
            }
            if (root == null || root.isMissingNode()) {
                results.add(rejected(source, List.of(MALFORMED_JSON)));
                continue;
            }
            Validation validation = CompatibilityTupleRecordValidator.validate(root);
            if (!validation.valid()) {
                results.add(rejected(source, validation.codes()));
                continue;
            }
            accepted.add(new Accepted(source, validation.fact()));
        }

        Map<TupleKey, Set<String>> outcomes = new HashMap<>();
        for (Accepted candidate : accepted) {
            outcomes.computeIfAbsent(candidate.fact().key(), ignored -> new HashSet<>())
                    .add(candidate.fact().outcome());
        }
        List<TupleFact> tuples = new ArrayList<>();
        for (Accepted candidate : accepted) {
            TupleFact fact = candidate.fact();
            if (outcomes.get(fact.key()).size() > 1) {
                results.add(rejected(candidate.source(), List.of(CONTRACT_INCOMPATIBLE)));
                continue;
            }
            tuples.add(fact);
            results.add(new RecordResult(candidate.source(), Outcome.ACCEPTED, fact.ref(), List.of()));
        }
        if (tuples.size() > CompatibilityEvaluator.MAX_TUPLES) {
            return CompatibilityTupleRegistry.unavailable(TUPLE_LIMIT_EXCEEDED);
        }
        tuples.sort(Comparator.comparing(TupleFact::ref)
                .thenComparing(TupleFact::outcome)
                .thenComparing(TupleFact::recordedAt));
        results.sort(Comparator.comparing(RecordResult::source));
        return new CompatibilityTupleRegistry(tuples, results, null);
    }

    private static RecordResult rejected(String source, List<String> codes) {
        return new RecordResult(source, Outcome.REJECTED, null, codes);
    }

    private record Accepted(String source, TupleFact fact) {}
}
