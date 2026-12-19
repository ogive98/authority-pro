package com.authoritypro.platform.runtime.application;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Read-only evaluation of version compatibility over already-recorded tuple facts. Lookups are
 * exact-only: no range, wildcard, latest resolution or live solver runs, nothing is cached and the
 * result never grants an installation, activation or execution right. An untested combination is
 * not compatible and no seventh public state is invented.
 */
public final class CompatibilityEvaluator {
    public static final String COMPATIBILITY_UNTESTED = "COMPATIBILITY_UNTESTED";
    public static final String CONTRACT_INCOMPATIBLE = "CONTRACT_INCOMPATIBLE";
    public static final String INVALID_RECORD = "INVALID_RECORD";

    public static final String TUPLE_VERSION = "0.1.0";
    public static final String COMPATIBLE = "compatible";
    public static final String COMPATIBLE_WITH_WARNINGS = "compatible with warnings";
    public static final String REQUIRES_MIGRATION = "requires migration";
    public static final String INCOMPATIBLE = "incompatible";
    public static final String DEPRECATED = "deprecated";
    public static final String UNSUPPORTED = "unsupported";

    private static final int MAX_REFERENCE = 256;
    private static final int MAX_EVIDENCE = 64;
    static final int MAX_TUPLES = 4096;
    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern VERSION = CatalogueRecordValidator.EXACT_VERSION;
    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/@-]*$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Set<String> STATES =
            Set.of(COMPATIBLE, COMPATIBLE_WITH_WARNINGS, REQUIRES_MIGRATION, INCOMPATIBLE, DEPRECATED, UNSUPPORTED);
    private static final Set<String> EVIDENCE_REQUIRED =
            Set.of(COMPATIBLE, COMPATIBLE_WITH_WARNINGS, REQUIRES_MIGRATION, DEPRECATED);

    public CompatibilityResult evaluate(List<TupleFact> tuples, CompatibilityQuery query) {
        if (query == null) {
            return new CompatibilityResult(null, null, false, List.of(INVALID_RECORD));
        }
        if (!validQuery(query)) {
            return new CompatibilityResult(query.capabilityId(), null, false, List.of(INVALID_RECORD));
        }
        if (tuples == null || tuples.size() > MAX_TUPLES) {
            return new CompatibilityResult(query.capabilityId(), null, false, List.of(INVALID_RECORD));
        }
        Map<TupleKey, Set<String>> outcomes = new HashMap<>();
        for (TupleFact tuple : tuples) {
            if (tuple == null || !validTuple(tuple)) {
                return new CompatibilityResult(query.capabilityId(), null, false, List.of(INVALID_RECORD));
            }
            outcomes.computeIfAbsent(tuple.key(), key -> new HashSet<>()).add(tuple.outcome());
        }
        Set<String> matched = outcomes.get(query.key());
        if (matched == null || matched.isEmpty()) {
            return new CompatibilityResult(query.capabilityId(), null, false, List.of(COMPATIBILITY_UNTESTED));
        }
        if (matched.size() > 1) {
            return new CompatibilityResult(query.capabilityId(), null, false, List.of(CONTRACT_INCOMPATIBLE));
        }
        String state = matched.iterator().next();
        boolean compatible = COMPATIBLE.equals(state) || COMPATIBLE_WITH_WARNINGS.equals(state);
        return new CompatibilityResult(query.capabilityId(), state, compatible, List.of());
    }

    public static boolean knownState(String state) {
        return state != null && STATES.contains(state);
    }

    private static boolean validQuery(CompatibilityQuery query) {
        return catalogueId(query.capabilityId())
                && version(query.capabilityContractVersion())
                && version(query.platformVersion())
                && version(query.moduleVersion())
                && version(query.manifestSchemaVersion())
                && version(query.catalogueDialectVersion())
                && (query.dataSchemaVersion() == null || version(query.dataSchemaVersion()));
    }

    static boolean validTuple(TupleFact tuple) {
        if (tuple == null || !TUPLE_VERSION.equals(tuple.tupleVersion())) return false;
        if (!catalogueId(tuple.capabilityId())) return false;
        if (!version(tuple.capabilityContractVersion())
                || !version(tuple.platformVersion())
                || !version(tuple.moduleVersion())
                || !version(tuple.manifestSchemaVersion())
                || !version(tuple.catalogueDialectVersion())
                || (tuple.dataSchemaVersion() != null && !version(tuple.dataSchemaVersion()))) {
            return false;
        }
        if (!knownState(tuple.outcome())) return false;
        List<String> evidence = tuple.evidenceRefs();
        if (evidence == null || evidence.size() > MAX_EVIDENCE) return false;
        for (String ref : evidence) {
            if (!reference(ref)) return false;
        }
        if (EVIDENCE_REQUIRED.contains(tuple.outcome()) && evidence.isEmpty()) return false;
        return date(tuple.recordedAt());
    }

    private static boolean catalogueId(String value) {
        if (value == null
                || value.length() > CatalogueRecordValidator.MAX_CATALOGUE_ID_LENGTH
                || !CATALOGUE_ID.matcher(value).matches()) return false;
        String[] segments = value.split("\\.");
        int sum = 0;
        for (int index = 1; index < segments.length; index++) sum += segments[index].length();
        return sum <= CatalogueRecordValidator.SEGMENT_BUDGET;
    }

    private static boolean version(String value) {
        return value != null && VERSION.matcher(value).matches();
    }

    private static boolean reference(String value) {
        return value != null
                && !value.isEmpty()
                && value.length() <= MAX_REFERENCE
                && REFERENCE.matcher(value).matches();
    }

    private static boolean date(String value) {
        if (value == null || !DATE.matcher(value).matches()) return false;
        try {
            LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
            return true;
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    /**
     * Immutable recorded compatibility tuple using the fields of {@code 04} §4.1. Evidence is
     * referenced only; the record never carries evidence content, secrets or tenant data.
     */
    public record TupleFact(
            String tupleVersion,
            String capabilityId,
            String capabilityContractVersion,
            String platformVersion,
            String moduleVersion,
            String manifestSchemaVersion,
            String catalogueDialectVersion,
            String dataSchemaVersion,
            String outcome,
            List<String> evidenceRefs,
            String recordedAt) {

        public TupleFact {
            // Null elements are kept so validation can reject them with a code instead of throwing.
            evidenceRefs = evidenceRefs == null ? null : Collections.unmodifiableList(new ArrayList<>(evidenceRefs));
        }

        public TupleKey key() {
            return new TupleKey(
                    capabilityId,
                    capabilityContractVersion,
                    platformVersion,
                    moduleVersion,
                    manifestSchemaVersion,
                    catalogueDialectVersion,
                    dataSchemaVersion);
        }

        public String ref() {
            return capabilityId + "@" + capabilityContractVersion + "/" + platformVersion + "/" + moduleVersion + "/"
                    + manifestSchemaVersion + "/" + catalogueDialectVersion + "/"
                    + (dataSchemaVersion == null ? "none" : dataSchemaVersion);
        }
    }

    /** Exact query over one combination of the independent axes; it carries no outcome. */
    public record CompatibilityQuery(
            String capabilityId,
            String capabilityContractVersion,
            String platformVersion,
            String moduleVersion,
            String manifestSchemaVersion,
            String catalogueDialectVersion,
            String dataSchemaVersion) {

        public TupleKey key() {
            return new TupleKey(
                    capabilityId,
                    capabilityContractVersion,
                    platformVersion,
                    moduleVersion,
                    manifestSchemaVersion,
                    catalogueDialectVersion,
                    dataSchemaVersion);
        }
    }

    /** One combination of the listed axes; {@code dataSchemaVersion} is optional. */
    public record TupleKey(
            String capabilityId,
            String capabilityContractVersion,
            String platformVersion,
            String moduleVersion,
            String manifestSchemaVersion,
            String catalogueDialectVersion,
            String dataSchemaVersion) {}

    /**
     * Evaluation result: a closed state only when exactly one tuple outcome matches; an untested or
     * conflicting combination reports a bounded code and no state. {@code compatible} is true only
     * for {@code compatible} and {@code compatible with warnings}.
     */
    public record CompatibilityResult(String capabilityId, String state, boolean compatible, List<String> codes) {
        public CompatibilityResult {
            codes = List.copyOf(codes);
        }
    }
}
