package com.authoritypro.platform.runtime.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

/** Shared fail-closed validation for the bounded FND-13 availability projection vocabulary. */
public final class AvailabilityRules {
    public static final int MAX_TOKEN_LENGTH = 128;
    public static final Duration MAX_FRESHNESS_BOUND = Duration.ofMinutes(5);

    private static final Pattern TOKEN = Pattern.compile("[a-z0-9][a-z0-9._:-]{0,127}");
    private static final Pattern ACTOR = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:@-]{0,127}");
    private static final Pattern DIGEST = Pattern.compile("[a-f0-9]{64}");

    private AvailabilityRules() {}

    public static boolean isToken(String value) {
        return value != null && TOKEN.matcher(value).matches();
    }

    public static boolean isActor(String value) {
        return value != null && ACTOR.matcher(value).matches();
    }

    public static boolean isDigest(String value) {
        return value != null && DIGEST.matcher(value).matches();
    }

    public static String requireToken(String value, AvailabilityException.Code code) {
        if (!isToken(value)) {
            throw invalid(code);
        }
        return value;
    }

    public static String requireDigest(String value, AvailabilityException.Code code) {
        if (!isDigest(value)) {
            throw invalid(code);
        }
        return value;
    }

    public static Instant requireInstant(Instant value, AvailabilityException.Code code) {
        if (value == null) {
            throw invalid(code);
        }
        return value;
    }

    public static Duration requireFreshnessBound(Duration value) {
        if (value == null || value.isZero() || value.isNegative() || value.compareTo(MAX_FRESHNESS_BOUND) > 0) {
            throw invalid(AvailabilityException.Code.INVALID_PROJECTION);
        }
        return value;
    }

    public static AvailabilityException invalid(AvailabilityException.Code code) {
        return new AvailabilityException(code);
    }
}
