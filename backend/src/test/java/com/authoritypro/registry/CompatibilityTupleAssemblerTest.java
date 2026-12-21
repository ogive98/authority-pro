package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.CompatibilityQuery;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.CompatibilityResult;
import com.authoritypro.platform.runtime.application.CompatibilityTupleAssembler;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRegistry.RecordResult;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

class CompatibilityTupleAssemblerTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();
    private static final CompatibilityEvaluator EVALUATOR = new CompatibilityEvaluator();
    private static final String VALID =
            """
            {
              "tupleVersion": "0.1.0",
              "capabilityId": "authority.f02.sales.orders.confirm",
              "capabilityContractVersion": "1.0.0",
              "platformVersion": "1.0.0",
              "moduleVersion": "1.0.0",
              "manifestSchemaVersion": "0.1.0",
              "catalogueDialectVersion": "0.1.0",
              "outcome": "compatible",
              "evidenceRefs": ["release-evidence/2026-12-18/sales-confirm-tuple.json"],
              "recordedAt": "2026-12-18"
            }
            """;
    private static final String READ_COMPATIBLE =
            """
            {
              "tupleVersion": "0.1.0",
              "capabilityId": "authority.f02.sales.orders.read",
              "capabilityContractVersion": "1.0.0",
              "platformVersion": "1.0.0",
              "moduleVersion": "1.0.0",
              "manifestSchemaVersion": "0.1.0",
              "catalogueDialectVersion": "0.1.0",
              "outcome": "compatible",
              "evidenceRefs": ["release-evidence/2026-12-18/sales-read-tuple.json"],
              "recordedAt": "2026-12-18"
            }
            """;

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static CompatibilityTupleRegistry assemble(Map<String, byte[]> inputs) {
        return new CompatibilityTupleAssembler().assemble(inputs, MAPPER);
    }

    private static CompatibilityQuery query(String capabilityId, String dataSchemaVersion) {
        return new CompatibilityQuery(capabilityId, "1.0.0", "1.0.0", "1.0.0", "0.1.0", "0.1.0", dataSchemaVersion);
    }

    @Test
    void acceptsAValidRecordAndHandsItsFactToTheEvaluator() {
        CompatibilityTupleRegistry registry = assemble(Map.of("orders-confirm.json", utf8(VALID)));
        assertTrue(registry.available());
        assertEquals(1, registry.tuples().size());
        assertEquals(1, registry.results().size());
        RecordResult result = registry.results().getFirst();
        assertTrue(result.accepted());
        assertEquals("orders-confirm.json", result.source());
        assertEquals(registry.tuples().getFirst().ref(), result.tupleRef());
        assertEquals(List.of(), result.codes());

        CompatibilityResult evaluated =
                EVALUATOR.evaluate(registry.tuples(), query("authority.f02.sales.orders.confirm", null));
        assertEquals("compatible", evaluated.state());
        assertTrue(evaluated.compatible());
        assertEquals(List.of(), evaluated.codes());

        CompatibilityResult untested =
                EVALUATOR.evaluate(registry.tuples(), query("authority.f02.sales.orders.read", null));
        assertEquals(List.of("COMPATIBILITY_UNTESTED"), untested.codes());
        assertNull(untested.state());

        CompatibilityTupleRegistry empty = assemble(Map.of());
        assertTrue(empty.available());
        assertTrue(empty.tuples().isEmpty());
        assertTrue(empty.results().isEmpty());
    }

    @Test
    void rejectsMalformedOversizedAndNonObjectPayloadsPerRecord() {
        String duplicate = VALID.replace(
                "\"tupleVersion\": \"0.1.0\",", "\"tupleVersion\": \"0.1.0\", \"tupleVersion\": \"0.1.0\",");
        String oversized = VALID.replace(
                "\"release-evidence/2026-12-18/sales-confirm-tuple.json\"", "\"" + "r".repeat(70_000) + "\"");
        Map<String, byte[]> inputs = new LinkedHashMap<>();
        inputs.put("g-null.json", null);
        inputs.put("f-oversized.json", utf8(oversized));
        inputs.put("e-array.json", utf8("[]"));
        inputs.put("d-duplicate.json", utf8(duplicate));
        inputs.put("c-trailing.json", utf8(VALID + " {}"));
        inputs.put("b-malformed.json", utf8("{"));
        inputs.put("a-empty.json", utf8(""));
        CompatibilityTupleRegistry registry = assemble(inputs);
        assertTrue(registry.available());
        assertTrue(registry.tuples().isEmpty());
        assertEquals(7, registry.results().size());
        Map<String, List<String>> codesBySource = new TreeMap<>();
        for (RecordResult result : registry.results()) {
            assertFalse(result.accepted());
            assertNull(result.tupleRef());
            codesBySource.put(result.source(), result.codes());
        }
        assertEquals(List.of("MALFORMED_JSON"), codesBySource.get("a-empty.json"));
        assertEquals(List.of("MALFORMED_JSON"), codesBySource.get("b-malformed.json"));
        assertEquals(List.of("MALFORMED_JSON"), codesBySource.get("c-trailing.json"));
        assertEquals(List.of("MALFORMED_JSON"), codesBySource.get("d-duplicate.json"));
        assertEquals(List.of("INVALID_RECORD"), codesBySource.get("e-array.json"));
        assertEquals(List.of("RECORD_OVERSIZED"), codesBySource.get("f-oversized.json"));
        assertEquals(List.of("INVALID_RECORD"), codesBySource.get("g-null.json"));
    }

    @Test
    void keepsAcceptedRecordsAlongsidePerRecordRejections() {
        Map<String, byte[]> inputs = new LinkedHashMap<>();
        inputs.put("bad-enum.json", utf8(VALID.replace("\"outcome\": \"compatible\"", "\"outcome\": \"verified\"")));
        inputs.put("good.json", utf8(VALID));
        inputs.put("missing-date.json", utf8(VALID.replace("\"recordedAt\": \"2026-12-18\"", "\"x\": \"y\"")));
        CompatibilityTupleRegistry registry = assemble(inputs);
        assertTrue(registry.available());
        assertEquals(1, registry.tuples().size());
        assertEquals(3, registry.results().size());
        assertEquals("bad-enum.json", registry.results().get(0).source());
        assertEquals(List.of("INVALID_ENUM"), registry.results().get(0).codes());
        assertTrue(registry.results().get(1).accepted());
        assertEquals("good.json", registry.results().get(1).source());
        assertEquals("missing-date.json", registry.results().get(2).source());
        assertEquals(
                List.of("UNKNOWN_FIELD", "MISSING_FIELD"),
                registry.results().get(2).codes());
    }

    @Test
    void conflictingOutcomesForTheSameCombinationFailClosedWithoutWinner() {
        String conflicting = READ_COMPATIBLE
                .replace("\"outcome\": \"compatible\"", "\"outcome\": \"incompatible\"")
                .replace(
                        "\"evidenceRefs\": [\"release-evidence/2026-12-18/sales-read-tuple.json\"]",
                        "\"evidenceRefs\": []");
        Map<String, byte[]> inputs = new LinkedHashMap<>();
        inputs.put("first.json", utf8(READ_COMPATIBLE));
        inputs.put("second.json", utf8(conflicting));
        CompatibilityTupleRegistry registry = assemble(inputs);
        assertTrue(registry.available());
        assertTrue(registry.tuples().isEmpty());
        assertEquals(2, registry.results().size());
        for (RecordResult result : registry.results()) {
            assertFalse(result.accepted());
            assertNull(result.tupleRef());
            assertEquals(List.of("CONTRACT_INCOMPATIBLE"), result.codes());
        }
        CompatibilityResult evaluated =
                EVALUATOR.evaluate(registry.tuples(), query("authority.f02.sales.orders.read", null));
        assertEquals(List.of("COMPATIBILITY_UNTESTED"), evaluated.codes());
        assertEquals(registry, assemble(inputs));
    }

    @Test
    void identicalDuplicatesAndDistinctCombinationsStayAccepted() {
        Map<String, byte[]> identical = new LinkedHashMap<>();
        identical.put("copy-a.json", utf8(READ_COMPATIBLE));
        identical.put("copy-b.json", utf8(READ_COMPATIBLE));
        CompatibilityTupleRegistry duplicates = assemble(identical);
        assertTrue(duplicates.available());
        assertEquals(2, duplicates.tuples().size());
        for (RecordResult result : duplicates.results()) assertTrue(result.accepted());
        assertEquals(
                "compatible",
                EVALUATOR
                        .evaluate(duplicates.tuples(), query("authority.f02.sales.orders.read", null))
                        .state());

        String withDataSchema = READ_COMPATIBLE.replace(
                "\"outcome\": \"compatible\"", "\"dataSchemaVersion\": \"2.0.0\",\n  \"outcome\": \"compatible\"");
        Map<String, byte[]> distinct = new LinkedHashMap<>();
        distinct.put("orders-confirm.json", utf8(VALID));
        distinct.put("orders-read.json", utf8(READ_COMPATIBLE));
        distinct.put("orders-read-v2.json", utf8(withDataSchema));
        CompatibilityTupleRegistry registry = assemble(distinct);
        assertTrue(registry.available());
        assertEquals(3, registry.tuples().size());
        for (RecordResult result : registry.results()) assertTrue(result.accepted());
        assertEquals(
                "compatible",
                EVALUATOR
                        .evaluate(registry.tuples(), query("authority.f02.sales.orders.confirm", null))
                        .state());
        assertEquals(
                "compatible",
                EVALUATOR
                        .evaluate(registry.tuples(), query("authority.f02.sales.orders.read", null))
                        .state());
        assertEquals(
                "compatible",
                EVALUATOR
                        .evaluate(registry.tuples(), query("authority.f02.sales.orders.read", "2.0.0"))
                        .state());
    }

    @Test
    void enforcesTheEvaluatorTupleCeiling() {
        String marker = "\"moduleVersion\": \"1.0.0\"";
        Map<String, byte[]> atLimit = new LinkedHashMap<>();
        for (int index = 0; index < 4096; index++) {
            atLimit.put(
                    String.format("tuple-%04d.json", index),
                    utf8(VALID.replace(marker, "\"moduleVersion\": \"1.0." + index + "\"")));
        }
        CompatibilityTupleRegistry accepted = assemble(atLimit);
        assertTrue(accepted.available());
        assertEquals(4096, accepted.tuples().size());
        assertTrue(accepted.results().stream().allMatch(RecordResult::accepted));

        atLimit.put("tuple-4096.json", utf8(VALID.replace(marker, "\"moduleVersion\": \"1.0.4096\"")));
        CompatibilityTupleRegistry overLimit = assemble(atLimit);
        assertFalse(overLimit.available());
        assertEquals("TUPLE_LIMIT_EXCEEDED", overLimit.unavailableReason());
        assertTrue(overLimit.tuples().isEmpty());
        assertTrue(overLimit.results().isEmpty());
    }
}
