package com.authoritypro.platform.runtime.domain;

import java.util.UUID;
import java.util.regex.Pattern;

public final class ContractRules {
    public static final int MAX_TOKEN_LENGTH = 128;
    public static final int MAX_PAYLOAD_COMPONENTS = 16;

    private static final Pattern TOKEN = Pattern.compile("[a-z0-9][a-z0-9._-]{0,127}");

    private ContractRules() {}

    public static String requireToken(String value) {
        if (value == null || !TOKEN.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static int requireVersion(int value) {
        if (value < 1) {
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

    public static long requireNonNegative(long value) {
        if (value < 0) {
            throw invalid();
        }
        return value;
    }

    public static ContractEngineException invalid() {
        return new ContractEngineException(ContractEngineException.Code.INVALID_CONTRACT);
    }
}
