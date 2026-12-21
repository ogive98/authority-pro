package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CompatibilityTupleAssembler;
import com.authoritypro.platform.runtime.application.CompatibilityTupleRecordValidator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Drift guard between the reference validator {@code tools/level-c-records-validator.mjs} and its
 * Java reading: the tuple field lists, outcome lists, format identity, size ceiling, identifier
 * patterns, prohibited-content patterns and bounded codes must stay identical to the JS source.
 */
class CompatibilityTupleDriftGuardTest {
    private static final Path REFERENCE_VALIDATOR = locateReferenceValidator();

    private static Path locateReferenceValidator() {
        for (Path candidate : List.of(
                Path.of("..", "tools", "level-c-records-validator.mjs"),
                Path.of("tools", "level-c-records-validator.mjs"))) {
            if (Files.isRegularFile(candidate)) return candidate;
        }
        throw new IllegalStateException("reference validator tools/level-c-records-validator.mjs not found");
    }

    private static String source() {
        try {
            return Files.readString(REFERENCE_VALIDATOR, StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new IllegalStateException("cannot read " + REFERENCE_VALIDATOR, unreadable);
        }
    }

    private static String region(String source, String start, String end) {
        int from = source.indexOf(start);
        assertTrue(from >= 0, "missing in reference validator: " + start);
        int to = source.indexOf(end, from + start.length());
        assertTrue(to > from, "missing in reference validator: " + end);
        return source.substring(from, to);
    }

    private static List<String> quotedValues(String region) {
        List<String> values = new ArrayList<>();
        Matcher matcher = Pattern.compile("'([^']+)'").matcher(region);
        while (matcher.find()) values.add(matcher.group(1));
        return values;
    }

    private static Set<String> quotedCodes(String region) {
        Set<String> codes = new TreeSet<>();
        Matcher matcher = Pattern.compile("'([A-Z][A-Z0-9_]{2,})'").matcher(region);
        while (matcher.find()) codes.add(matcher.group(1));
        return codes;
    }

    private static String regexLiteral(String source, String name) {
        String prefix = "const " + name + " = /";
        for (String line : source.split("\n")) {
            if (line.startsWith(prefix) && line.endsWith("/;")) {
                return line.substring(prefix.length(), line.length() - 2);
            }
        }
        throw new IllegalStateException("missing regex literal " + name);
    }

    @Test
    void tupleVocabularyAndFormatMatchTheReferenceValidator() {
        String source = source();
        assertEquals(
                CompatibilityTupleRecordValidator.TUPLE_FIELDS,
                quotedValues(region(source, "const TUPLE_FIELDS = Object.freeze([", "]);")));
        assertEquals(
                CompatibilityTupleRecordValidator.TUPLE_OPTIONAL_FIELDS,
                quotedValues(region(source, "const TUPLE_OPTIONAL = Object.freeze([", "]);")));
        assertEquals(
                CompatibilityTupleRecordValidator.OUTCOMES,
                quotedValues(region(source, "const TUPLE_OUTCOMES = Object.freeze([", "]);")));
        assertEquals(
                CompatibilityTupleRecordValidator.EVIDENCE_REQUIRED_OUTCOMES,
                quotedValues(region(source, "const EVIDENCE_REQUIRED_OUTCOMES = Object.freeze([", "]);")));

        assertTrue(
                source.contains("tuple: Object.freeze({ name: '"
                        + CompatibilityTupleRecordValidator.RECORD_NAME
                        + "', version: '"
                        + CompatibilityTupleRecordValidator.TUPLE_VERSION
                        + "' })"),
                "record format identity drifted");

        Matcher maxBytes =
                Pattern.compile("MAX_RECORD_BYTES = (\\d+) \\* (\\d+);").matcher(source);
        assertTrue(maxBytes.find(), "missing MAX_RECORD_BYTES");
        assertEquals(
                CompatibilityTupleRecordValidator.MAX_RECORD_BYTES,
                Integer.parseInt(maxBytes.group(1)) * Integer.parseInt(maxBytes.group(2)));
    }

    @Test
    void identifierVersionReferenceAndDatePatternsMatchTheReferenceValidator() {
        String source = source();
        assertEquals(CompatibilityTupleRecordValidator.CATALOGUE_ID.pattern(), regexLiteral(source, "CATALOGUE_ID"));
        assertEquals(CompatibilityTupleRecordValidator.EXACT_VERSION.pattern(), regexLiteral(source, "EXACT_VERSION"));
        assertEquals(CompatibilityTupleRecordValidator.REFERENCE.pattern(), regexLiteral(source, "REFERENCE"));
        assertEquals(CompatibilityTupleRecordValidator.DATE_YMD.pattern(), regexLiteral(source, "DATE_YMD"));
    }

    @Test
    void prohibitedContentPatternsMatchTheReferenceValidator() {
        String source = source();
        String block = region(source, "const PROHIBITED_CONTENT = Object.freeze([", "]);");
        List<String> jsPatterns = new ArrayList<>();
        List<Boolean> jsCaseInsensitive = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\['([^']+)', /(.+)/([a-z]*)\\]").matcher(block);
        while (matcher.find()) {
            jsPatterns.add(matcher.group(2).replace("\\/", "/"));
            jsCaseInsensitive.add(matcher.group(3).contains("i"));
        }
        assertEquals(jsPatterns.size(), CompatibilityTupleRecordValidator.PROHIBITED_CONTENT_PATTERNS.size());
        assertEquals(9, jsPatterns.size());
        for (int index = 0; index < jsPatterns.size(); index++) {
            Pattern javaPattern = CompatibilityTupleRecordValidator.PROHIBITED_CONTENT_PATTERNS.get(index);
            assertEquals(jsPatterns.get(index), javaPattern.pattern(), "prohibited pattern " + index);
            assertEquals(
                    jsCaseInsensitive.get(index),
                    (javaPattern.flags() & Pattern.CASE_INSENSITIVE) != 0,
                    "prohibited pattern flags " + index);
        }
    }

    @Test
    void boundedTupleCodesMatchTheReferenceValidator() {
        String source = source();
        Set<String> baseCodes = quotedCodes(region(source, "class BaseValidator {", "const TUPLE_CHECK = {"));
        Set<String> tupleCodes = quotedCodes(region(source, "const TUPLE_CHECK = {", "const MAJOR_VERSION"));

        Set<String> expectedBase = new TreeSet<>(CompatibilityTupleRecordValidator.CODES);
        expectedBase.remove(CompatibilityTupleRecordValidator.EVIDENCE_REQUIRED);
        expectedBase.add("INVALID_PERMISSION");
        assertEquals(expectedBase, baseCodes);

        assertEquals(
                new TreeSet<>(Set.of(
                        CompatibilityTupleAssembler.CONTRACT_INCOMPATIBLE,
                        CompatibilityTupleRecordValidator.EVIDENCE_REQUIRED,
                        "INVALID_TUPLE_LIST")),
                tupleCodes);
        assertTrue(
                CompatibilityTupleRecordValidator.CODES.contains(CompatibilityTupleRecordValidator.EVIDENCE_REQUIRED));
        assertEquals("CONTRACT_INCOMPATIBLE", CompatibilityTupleAssembler.CONTRACT_INCOMPATIBLE);
        for (String code : CompatibilityTupleRecordValidator.CODES) {
            assertTrue(source.contains("'" + code + "'"), "code missing in reference validator: " + code);
        }
    }
}
