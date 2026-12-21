package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRecordValidator;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRecordValidator.Validation;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class CompatibilityTupleRecordValidatorTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();
    private static final String BASE =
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

    private static ObjectNode base() {
        return (ObjectNode) MAPPER.readTree(BASE);
    }

    private static Validation validate(ObjectNode record) {
        return CompatibilityTupleRecordValidator.validate(record);
    }

    private static void assertRejected(List<String> expectedCodes, ObjectNode record) {
        Validation validation = validate(record);
        assertFalse(validation.valid());
        assertNull(validation.fact());
        assertEquals(expectedCodes, validation.codes());
        assertTrue(CompatibilityTupleRecordValidator.CODES.containsAll(validation.codes()));
    }

    @Test
    void acceptsTheReferenceCompatibleTupleAndBuildsItsFact() {
        Validation validation = validate(base());
        assertTrue(validation.valid());
        assertEquals(List.of(), validation.codes());
        TupleFact fact = validation.fact();
        assertEquals("0.1.0", fact.tupleVersion());
        assertEquals("authority.f02.sales.orders.confirm", fact.capabilityId());
        assertEquals("1.0.0", fact.capabilityContractVersion());
        assertEquals("1.0.0", fact.platformVersion());
        assertEquals("1.0.0", fact.moduleVersion());
        assertEquals("0.1.0", fact.manifestSchemaVersion());
        assertEquals("0.1.0", fact.catalogueDialectVersion());
        assertNull(fact.dataSchemaVersion());
        assertEquals("compatible", fact.outcome());
        assertEquals(List.of("release-evidence/2026-12-18/sales-confirm-tuple.json"), fact.evidenceRefs());
        assertEquals("2026-12-18", fact.recordedAt());
        assertEquals("authority.f02.sales.orders.confirm@1.0.0/1.0.0/1.0.0/0.1.0/0.1.0/none", fact.ref());
    }

    @Test
    void acceptsDeprecatedWithDataSchemaVersionAndIncompatibleWithoutEvidence() {
        ObjectNode deprecated = base();
        deprecated.put("outcome", "deprecated");
        deprecated.put("dataSchemaVersion", "2.0.0");
        Validation withDataSchema = validate(deprecated);
        assertTrue(withDataSchema.valid());
        assertEquals("2.0.0", withDataSchema.fact().dataSchemaVersion());
        assertEquals(
                "authority.f02.sales.orders.confirm@1.0.0/1.0.0/1.0.0/0.1.0/0.1.0/2.0.0",
                withDataSchema.fact().ref());

        ObjectNode incompatible = base();
        incompatible.put("outcome", "incompatible");
        incompatible.putArray("evidenceRefs");
        Validation noEvidence = validate(incompatible);
        assertTrue(noEvidence.valid());
        assertEquals(List.of(), noEvidence.fact().evidenceRefs());

        ObjectNode unsupported = base();
        unsupported.put("outcome", "unsupported");
        unsupported.putArray("evidenceRefs");
        assertTrue(validate(unsupported).valid());
    }

    @Test
    void requiresEvidenceForTheFourPositiveOutcomes() {
        for (String outcome : List.of(
                CompatibilityEvaluator.COMPATIBLE,
                CompatibilityEvaluator.COMPATIBLE_WITH_WARNINGS,
                CompatibilityEvaluator.REQUIRES_MIGRATION,
                CompatibilityEvaluator.DEPRECATED)) {
            ObjectNode record = base();
            record.put("outcome", outcome);
            record.putArray("evidenceRefs");
            assertRejected(List.of("EVIDENCE_REQUIRED"), record);
        }
    }

    @Test
    void rejectsEachReferenceSliceZeroTupleFixtureWithItsCode() {
        ObjectNode badVersion = base();
        badVersion.put("platformVersion", "^1.0.0");
        assertRejected(List.of("INVALID_VERSION"), badVersion);

        ObjectNode badOutcome = base();
        badOutcome.put("outcome", "verified");
        assertRejected(List.of("INVALID_ENUM"), badOutcome);

        ObjectNode unknownField = base();
        unknownField.put("notes", "Free-form notes are not part of the format.");
        assertRejected(List.of("UNKNOWN_FIELD"), unknownField);

        ObjectNode badTupleVersion = base();
        badTupleVersion.put("tupleVersion", "0.2.0");
        assertRejected(List.of("RECORD_VERSION_UNSUPPORTED"), badTupleVersion);

        ObjectNode shortId = base();
        shortId.put("capabilityId", "sales.orders.confirm");
        assertRejected(List.of("INVALID_IDENTIFIER"), shortId);
    }

    @Test
    void rejectsInvalidRecordedAtDatesIncludingYearsBelowOneHundred() {
        for (String date : List.of("2026-02-30", "17/12/2026", "0099-01-01", "0000-01-01")) {
            ObjectNode record = base();
            record.put("recordedAt", date);
            assertRejected(List.of("INVALID_DATE"), record);
        }
        ObjectNode oldestAccepted = base();
        oldestAccepted.put("recordedAt", "0100-01-01");
        assertTrue(validate(oldestAccepted).valid());
    }

    @Test
    void reportsMissingFieldsInReferenceFieldOrder() {
        ObjectNode missingDate = base();
        missingDate.remove("recordedAt");
        assertRejected(List.of("MISSING_FIELD"), missingDate);

        ObjectNode missingTupleVersion = base();
        missingTupleVersion.remove("tupleVersion");
        assertRejected(List.of("MISSING_FIELD", "INVALID_VERSION"), missingTupleVersion);
    }

    @Test
    void rejectsMalformedFieldShapesWithoutEchoingContent() {
        ObjectNode notArray = base();
        notArray.put("evidenceRefs", "evidence");
        assertRejected(List.of("INVALID_FIELD"), notArray);

        ObjectNode badRef = base();
        badRef.putArray("evidenceRefs").add("has space");
        assertRejected(List.of("INVALID_REFERENCE"), badRef);

        ObjectNode longRef = base();
        longRef.putArray("evidenceRefs").add("r".repeat(257));
        assertRejected(List.of("INVALID_REFERENCE"), longRef);

        ObjectNode nullId = base();
        nullId.putNull("capabilityId");
        assertRejected(List.of("INVALID_IDENTIFIER"), nullId);

        ObjectNode badDataSchema = base();
        badDataSchema.put("dataSchemaVersion", "latest");
        assertRejected(List.of("INVALID_VERSION"), badDataSchema);
    }

    @Test
    void rejectsProhibitedContentAndNonObjectRoots() {
        ObjectNode prohibited = base();
        prohibited.putArray("evidenceRefs").add("https://example.com/x.js");
        assertRejected(List.of("PROHIBITED_CONTENT"), prohibited);

        Validation nullRoot = CompatibilityTupleRecordValidator.validate((JsonNode) null);
        assertFalse(nullRoot.valid());
        assertEquals(List.of("INVALID_RECORD"), nullRoot.codes());

        for (String root : List.of("[]", "null", "\"tuple\"", "42")) {
            JsonNode node = MAPPER.readTree(root);
            Validation validation = CompatibilityTupleRecordValidator.validate(node);
            assertFalse(validation.valid());
            assertNull(validation.fact());
            assertEquals(List.of("INVALID_RECORD"), validation.codes());
        }
    }
}
