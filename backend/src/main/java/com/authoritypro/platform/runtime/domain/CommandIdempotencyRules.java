package com.authoritypro.platform.runtime.domain;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

public final class CommandIdempotencyRules {
    public static final int MAX_CANONICAL_INPUT_BYTES = 65_536;
    public static final String SENTINEL_LABEL = "none";

    private static final Pattern CONTRACT_TOKEN = Pattern.compile("[a-z0-9][a-z0-9._-]{0,127}");
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9._~:-]{8,128}");
    private static final Pattern FINGERPRINT = Pattern.compile("[a-f0-9]{64}");
    private static final Pattern RESULT_REFERENCE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:@/-]{0,255}");

    private CommandIdempotencyRules() {}

    public static String requireContract(String value) {
        if (value == null || !CONTRACT_TOKEN.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireKey(String value) {
        if (value == null || !IDEMPOTENCY_KEY.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireFingerprint(String value) {
        if (value == null || !FINGERPRINT.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireReference(String value) {
        if (value == null || !RESULT_REFERENCE.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireCanonicalInput(String value) {
        if (value == null
                || value.indexOf('\0') >= 0
                || value.getBytes(StandardCharsets.UTF_8).length > MAX_CANONICAL_INPUT_BYTES) {
            throw invalid();
        }
        return value;
    }

    public static UUID requireUuid(UUID value) {
        if (value == null) {
            throw invalid();
        }
        return value;
    }

    public static Instant requireInstant(Instant value) {
        if (value == null) {
            throw invalid();
        }
        return value;
    }

    public static void requirePositiveVersion(int value) {
        if (value <= 0) {
            throw invalid();
        }
    }

    public static CommandIdempotencyException invalid() {
        return new CommandIdempotencyException(IdempotencyErrorCode.IDEMPOTENCY_INPUT_INVALID);
    }
}
