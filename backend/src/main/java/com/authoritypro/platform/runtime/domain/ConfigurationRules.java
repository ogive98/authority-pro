package com.authoritypro.platform.runtime.domain;

import java.util.regex.Pattern;

public final class ConfigurationRules {
    public static final int MAX_TOKEN_LENGTH = 128;
    public static final int MAX_VALUE_LENGTH = 1024;

    private static final Pattern TOKEN = Pattern.compile("[a-z0-9][a-z0-9._-]{0,127}");
    private static final Pattern KEY = Pattern.compile("[a-z0-9][a-z0-9._-]{0,127}");

    private ConfigurationRules() {}

    public static String requireToken(String value) {
        if (value == null || !TOKEN.matcher(value).matches()) {
            throw invalid();
        }
        return value;
    }

    public static String requireKey(String value) {
        if (value == null || !KEY.matcher(value).matches() || !value.contains(".")) {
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

    public static ConfigurationException invalid() {
        return new ConfigurationException(ConfigurationException.Code.INVALID_DEFINITION);
    }
}
