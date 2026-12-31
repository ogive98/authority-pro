package com.authoritypro.platform.runtime.domain;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Explicit small validation schema attached to a typed configuration definition. */
public record ConfigurationConstraints(
        Long minimum, Long maximum, Integer minLength, Integer maxLength, String pattern, Set<String> allowedValues) {
    private static final int MAX_PATTERN_LENGTH = 256;

    public ConfigurationConstraints {
        if (minimum != null && maximum != null && minimum > maximum) {
            throw ConfigurationRules.invalid();
        }
        if (minLength != null && minLength < 0) {
            throw ConfigurationRules.invalid();
        }
        if (maxLength != null && maxLength < 1) {
            throw ConfigurationRules.invalid();
        }
        if (minLength != null && maxLength != null && minLength > maxLength) {
            throw ConfigurationRules.invalid();
        }
        if (pattern != null) {
            if (pattern.isBlank() || pattern.length() > MAX_PATTERN_LENGTH) {
                throw ConfigurationRules.invalid();
            }
            try {
                Pattern.compile(pattern);
            } catch (PatternSyntaxException failure) {
                throw ConfigurationRules.invalid();
            }
        }
        if (allowedValues == null) {
            throw ConfigurationRules.invalid();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String value : allowedValues) {
            values.add(ConfigurationRules.requireToken(value));
        }
        allowedValues = Set.copyOf(values);
    }

    public static ConfigurationConstraints booleanValue() {
        return new ConfigurationConstraints(null, null, null, null, null, Set.of());
    }

    public static ConfigurationConstraints integer(long minimum, long maximum) {
        return new ConfigurationConstraints(minimum, maximum, null, null, null, Set.of());
    }

    public static ConfigurationConstraints string(int minLength, int maxLength) {
        return string(minLength, maxLength, null);
    }

    public static ConfigurationConstraints string(int minLength, int maxLength, String pattern) {
        return new ConfigurationConstraints(null, null, minLength, maxLength, pattern, Set.of());
    }

    public static ConfigurationConstraints enumeration(Set<String> allowedValues) {
        if (allowedValues == null || allowedValues.isEmpty()) {
            throw ConfigurationRules.invalid();
        }
        return new ConfigurationConstraints(null, null, null, null, null, allowedValues);
    }
}
