package com.authoritypro.platform.runtime.domain;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

public final class OutboxRules {
    public static final int MAX_PAYLOAD_BYTES = 65_536;
    private static final Pattern CONTRACT_TOKEN = Pattern.compile("[a-z0-9][a-z0-9._-]{0,127}");
    private static final Pattern AGGREGATE_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:@-]{0,127}");
    private static final Pattern WORKER_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:@-]{0,127}");
    private static final Pattern ERROR_CODE = Pattern.compile("[A-Z0-9_]{1,64}");

    private OutboxRules() {}

    public static String requireContractToken(String value, int maxLength) {
        if (value == null
                || value.length() > maxLength
                || !CONTRACT_TOKEN.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireAggregateId(String value) {
        if (value == null || !AGGREGATE_ID.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireWorkerId(String value) {
        if (value == null || !WORKER_ID.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireErrorCode(String value) {
        if (value == null || !ERROR_CODE.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requirePayload(String payload) {
        if (payload == null
                || payload.isEmpty()
                || payload.indexOf('\0') >= 0
                || payload.getBytes(StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES) {
            throw invalid();
        }
        return payload;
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

    public static void requirePositive(int value) {
        if (value <= 0) {
            throw invalid();
        }
    }

    public static OutboxRejectedException invalid() {
        return new OutboxRejectedException(OutboxErrorCode.OUTBOX_INPUT_INVALID);
    }
}
