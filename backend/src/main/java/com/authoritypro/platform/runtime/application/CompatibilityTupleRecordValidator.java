package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * Fail-closed validation of one compatibility tuple record, mirroring the reference dialect {@code
 * authority-compatibility-tuple} {@code 0.1.0}. Defects are collected as bounded codes in
 * reference order; a rejected record yields no fact, and validation never installs, activates,
 * grants or evaluates compatibility.
 */
public final class CompatibilityTupleRecordValidator {
    public static final String RECORD_NAME = "authority-compatibility-tuple";
    public static final String TUPLE_VERSION = CompatibilityEvaluator.TUPLE_VERSION;
    public static final int MAX_RECORD_BYTES = CatalogueRecordValidator.MAX_RECORD_BYTES;

    public static final String INVALID_RECORD = "INVALID_RECORD";
    public static final String RECORD_OVERSIZED = "RECORD_OVERSIZED";
    public static final String PROHIBITED_CONTENT = "PROHIBITED_CONTENT";
    public static final String UNKNOWN_FIELD = "UNKNOWN_FIELD";
    public static final String MISSING_FIELD = "MISSING_FIELD";
    public static final String RECORD_VERSION_UNSUPPORTED = "RECORD_VERSION_UNSUPPORTED";
    public static final String INVALID_VERSION = "INVALID_VERSION";
    public static final String INVALID_IDENTIFIER = "INVALID_IDENTIFIER";
    public static final String INVALID_ENUM = "INVALID_ENUM";
    public static final String INVALID_FIELD = "INVALID_FIELD";
    public static final String INVALID_REFERENCE = "INVALID_REFERENCE";
    public static final String EVIDENCE_REQUIRED = "EVIDENCE_REQUIRED";
    public static final String INVALID_DATE = "INVALID_DATE";
    public static final List<String> CODES = List.of(
            INVALID_RECORD,
            RECORD_OVERSIZED,
            PROHIBITED_CONTENT,
            UNKNOWN_FIELD,
            MISSING_FIELD,
            RECORD_VERSION_UNSUPPORTED,
            INVALID_VERSION,
            INVALID_IDENTIFIER,
            INVALID_ENUM,
            INVALID_FIELD,
            INVALID_REFERENCE,
            EVIDENCE_REQUIRED,
            INVALID_DATE);

    public static final List<String> TUPLE_FIELDS = List.of(
            "tupleVersion",
            "capabilityId",
            "capabilityContractVersion",
            "platformVersion",
            "moduleVersion",
            "manifestSchemaVersion",
            "catalogueDialectVersion",
            "outcome",
            "evidenceRefs",
            "recordedAt");
    public static final List<String> TUPLE_OPTIONAL_FIELDS = List.of("dataSchemaVersion");
    public static final List<String> TUPLE_AXES = List.of(
            "capabilityContractVersion",
            "platformVersion",
            "moduleVersion",
            "manifestSchemaVersion",
            "catalogueDialectVersion");
    public static final List<String> OUTCOMES = List.of(
            CompatibilityEvaluator.COMPATIBLE,
            CompatibilityEvaluator.COMPATIBLE_WITH_WARNINGS,
            CompatibilityEvaluator.REQUIRES_MIGRATION,
            CompatibilityEvaluator.INCOMPATIBLE,
            CompatibilityEvaluator.DEPRECATED,
            CompatibilityEvaluator.UNSUPPORTED);
    public static final List<String> EVIDENCE_REQUIRED_OUTCOMES = List.of(
            CompatibilityEvaluator.COMPATIBLE,
            CompatibilityEvaluator.COMPATIBLE_WITH_WARNINGS,
            CompatibilityEvaluator.REQUIRES_MIGRATION,
            CompatibilityEvaluator.DEPRECATED);

    public static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    public static final Pattern EXACT_VERSION = CatalogueRecordValidator.EXACT_VERSION;
    public static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/@-]*$");
    public static final Pattern DATE_YMD = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    public static final List<Pattern> PROHIBITED_CONTENT_PATTERNS = List.of(
            Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b"),
            Pattern.compile("\\bgh[pousr]_[A-Za-z0-9]{20,}\\b"),
            Pattern.compile("\\bxox[abprs]-[A-Za-z0-9-]{10,}\\b"),
            Pattern.compile("\\bsk-[A-Za-z0-9_-]{20,}\\b"),
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b"),
            Pattern.compile("\\b(?:javascript|vbscript):", Pattern.CASE_INSENSITIVE),
            Pattern.compile("https?://\\S+\\.(?:js|mjs|cjs|class|jar|exe|dll|ps1|sh)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:eval|process\\.exit|require)\\s*\\("));

    private static final Set<String> ALLOWED_FIELDS = Set.copyOf(allFields());
    private static final int MAX_VERSION = 32;
    private static final int MAX_REFERENCE = 256;
    private static final int SEGMENT_BUDGET = CatalogueRecordValidator.SEGMENT_BUDGET;

    private CompatibilityTupleRecordValidator() {}

    /**
     * Validation outcome of one record: {@code fact} is non-null only when {@code codes} is empty;
     * codes are bounded and never echo record content.
     */
    public record Validation(TupleFact fact, List<String> codes) {
        public Validation {
            codes = List.copyOf(codes);
        }

        public boolean valid() {
            return codes.isEmpty();
        }
    }

    public static Validation validate(JsonNode root) {
        if (root == null || !root.isObject()) {
            return invalid(List.of(INVALID_RECORD));
        }
        List<String> codes = new ArrayList<>();
        scanContent(root, codes);
        for (Map.Entry<String, JsonNode> property : root.properties()) {
            if (!ALLOWED_FIELDS.contains(property.getKey())) codes.add(UNKNOWN_FIELD);
        }
        for (String field : TUPLE_FIELDS) {
            if (root.get(field) == null) codes.add(MISSING_FIELD);
        }
        String tupleVersion = exactVersion(root.get("tupleVersion"), codes);
        if (tupleVersion != null && !TUPLE_VERSION.equals(tupleVersion)) {
            codes.add(RECORD_VERSION_UNSUPPORTED);
        }
        JsonNode capabilityId = root.get("capabilityId");
        if (capabilityId != null) catalogueId(capabilityId, codes);
        for (String axis : TUPLE_AXES) {
            JsonNode value = root.get(axis);
            if (value != null) exactVersion(value, codes);
        }
        JsonNode dataSchemaVersion = root.get("dataSchemaVersion");
        if (dataSchemaVersion != null) exactVersion(dataSchemaVersion, codes);
        JsonNode outcome = root.get("outcome");
        if (outcome != null && (!outcome.isTextual() || !OUTCOMES.contains(outcome.asString()))) {
            codes.add(INVALID_ENUM);
        }
        JsonNode evidenceRefs = root.get("evidenceRefs");
        if (evidenceRefs != null) {
            if (!evidenceRefs.isArray()) {
                codes.add(INVALID_FIELD);
            } else {
                for (JsonNode item : evidenceRefs) reference(item, codes);
                if (outcome != null
                        && outcome.isTextual()
                        && EVIDENCE_REQUIRED_OUTCOMES.contains(outcome.asString())
                        && evidenceRefs.size() == 0) {
                    codes.add(EVIDENCE_REQUIRED);
                }
            }
        }
        JsonNode recordedAt = root.get("recordedAt");
        if (recordedAt != null && !validDate(recordedAt)) codes.add(INVALID_DATE);
        if (!codes.isEmpty()) return invalid(codes);

        List<String> evidence = new ArrayList<>();
        for (JsonNode item : evidenceRefs) evidence.add(item.asString());
        return new Validation(
                new TupleFact(
                        tupleVersion,
                        capabilityId.asString(),
                        root.get("capabilityContractVersion").asString(),
                        root.get("platformVersion").asString(),
                        root.get("moduleVersion").asString(),
                        root.get("manifestSchemaVersion").asString(),
                        root.get("catalogueDialectVersion").asString(),
                        dataSchemaVersion == null ? null : dataSchemaVersion.asString(),
                        outcome.asString(),
                        evidence,
                        recordedAt.asString()),
                List.of());
    }

    private static Validation invalid(List<String> codes) {
        return new Validation(null, codes);
    }

    private static void scanContent(JsonNode value, List<String> codes) {
        if (value == null) return;
        if (value.isTextual()) {
            String text = value.asString();
            for (Pattern prohibited : PROHIBITED_CONTENT_PATTERNS) {
                if (prohibited.matcher(text).find()) codes.add(PROHIBITED_CONTENT);
            }
            return;
        }
        if (value.isArray()) {
            for (JsonNode item : value) scanContent(item, codes);
            return;
        }
        if (value.isObject()) {
            for (Map.Entry<String, JsonNode> property : value.properties()) {
                scanContent(property.getValue(), codes);
            }
        }
    }

    private static String exactVersion(JsonNode value, List<String> codes) {
        return string(value, MAX_VERSION, EXACT_VERSION, INVALID_VERSION, codes);
    }

    private static String string(JsonNode value, int max, Pattern pattern, String code, List<String> codes) {
        if (value == null || !value.isTextual()) {
            codes.add(code);
            return null;
        }
        String text = value.asString();
        if (text.trim().isEmpty()
                || text.length() > max
                || !pattern.matcher(text).matches()) {
            codes.add(code);
            return null;
        }
        return text;
    }

    private static void reference(JsonNode value, List<String> codes) {
        string(value, MAX_REFERENCE, REFERENCE, INVALID_REFERENCE, codes);
    }

    private static void catalogueId(JsonNode value, List<String> codes) {
        if (value == null || !value.isTextual()) {
            codes.add(INVALID_IDENTIFIER);
            return;
        }
        String text = value.asString();
        if (!CATALOGUE_ID.matcher(text).matches()) {
            codes.add(INVALID_IDENTIFIER);
            return;
        }
        String[] segments = text.split("\\.");
        int sum = 0;
        for (int index = 1; index < segments.length; index++) sum += segments[index].length();
        if (sum > SEGMENT_BUDGET) codes.add(INVALID_IDENTIFIER);
    }

    private static boolean validDate(JsonNode value) {
        if (!value.isTextual()) return false;
        String text = value.asString();
        if (!DATE_YMD.matcher(text).matches()) return false;
        try {
            // The reference Date.UTC maps years 0000-0099 to 1900+, so those years are rejected too.
            return LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE).getYear() >= 100;
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    private static List<String> allFields() {
        List<String> fields = new ArrayList<>(TUPLE_FIELDS);
        fields.addAll(TUPLE_OPTIONAL_FIELDS);
        return fields;
    }
}
