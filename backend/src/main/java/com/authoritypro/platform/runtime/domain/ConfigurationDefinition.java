package com.authoritypro.platform.runtime.domain;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Build-reviewed typed configuration definition owned by exactly one module. */
public record ConfigurationDefinition(
        String key,
        String owner,
        ConfigurationValueType type,
        Set<ConfigurationScope> allowedScopes,
        Set<ConfigurationScope> overrideScopes,
        String defaultValue,
        boolean required,
        ConfigurationSensitivity sensitivity,
        ConfigurationMutability mutability,
        String readPermission,
        String writePermission,
        int definitionVersion,
        ConfigurationConstraints constraints) {
    private static final Pattern INTEGER = Pattern.compile("0|-?[1-9][0-9]{0,17}");

    public ConfigurationDefinition {
        key = ConfigurationRules.requireKey(key);
        owner = ConfigurationRules.requireToken(owner);
        if (type == null || sensitivity == null || mutability == null || constraints == null) {
            throw ConfigurationRules.invalid();
        }
        Set<ConfigurationScope> scopes = requireScopes(allowedScopes);
        Set<ConfigurationScope> overrides = requireOverrides(overrideScopes, scopes);
        allowedScopes = Set.copyOf(scopes);
        overrideScopes = Set.copyOf(overrides);
        readPermission = ConfigurationRules.requireToken(readPermission);
        writePermission = ConfigurationRules.requireToken(writePermission);
        definitionVersion = ConfigurationRules.requireVersion(definitionVersion);
        requireConstraintsMatch(type, constraints);
        if (required == (defaultValue != null)) {
            throw ConfigurationRules.invalid();
        }
        if (defaultValue != null) {
            String canonical;
            try {
                canonical = validateValue(type, constraints, defaultValue);
            } catch (ConfigurationException failure) {
                throw ConfigurationRules.invalid();
            }
            if (!canonical.equals(defaultValue)) {
                throw ConfigurationRules.invalid();
            }
        }
    }

    public boolean secret() {
        return sensitivity.secret();
    }

    public String validateValue(String value) {
        return validateValue(type, constraints, value);
    }

    private static String validateValue(
            ConfigurationValueType type, ConfigurationConstraints constraints, String value) {
        if (value == null || value.isBlank() || value.length() > ConfigurationRules.MAX_VALUE_LENGTH) {
            throw invalidValue();
        }
        return switch (type) {
            case BOOLEAN -> {
                if (!value.equals("true") && !value.equals("false")) {
                    throw invalidValue();
                }
                yield value;
            }
            case INTEGER -> validateInteger(constraints, value);
            case STRING -> validateString(constraints, value);
            case ENUM -> {
                if (!constraints.allowedValues().contains(value)) {
                    throw invalidValue();
                }
                yield value;
            }
        };
    }

    private static String validateInteger(ConfigurationConstraints constraints, String value) {
        if (!INTEGER.matcher(value).matches()) {
            throw invalidValue();
        }
        long parsed;
        try {
            parsed = Long.parseLong(value);
        } catch (NumberFormatException failure) {
            throw invalidValue();
        }
        if (constraints.minimum() != null && parsed < constraints.minimum()) {
            throw invalidValue();
        }
        if (constraints.maximum() != null && parsed > constraints.maximum()) {
            throw invalidValue();
        }
        return value;
    }

    private static String validateString(ConfigurationConstraints constraints, String value) {
        int length = value.length();
        if (constraints.minLength() != null && length < constraints.minLength()) {
            throw invalidValue();
        }
        if (constraints.maxLength() != null && length > constraints.maxLength()) {
            throw invalidValue();
        }
        if (constraints.pattern() != null
                && !Pattern.compile(constraints.pattern()).matcher(value).matches()) {
            throw invalidValue();
        }
        return value;
    }

    private static Set<ConfigurationScope> requireScopes(Set<ConfigurationScope> values) {
        if (values == null || values.isEmpty()) {
            throw ConfigurationRules.invalid();
        }
        Set<ConfigurationScope> scopes = new LinkedHashSet<>();
        for (ConfigurationScope scope : values) {
            if (scope == null) {
                throw ConfigurationRules.invalid();
            }
            scopes.add(scope);
        }
        return scopes;
    }

    private static Set<ConfigurationScope> requireOverrides(
            Set<ConfigurationScope> values, Set<ConfigurationScope> allowedScopes) {
        if (values == null) {
            throw ConfigurationRules.invalid();
        }
        Set<ConfigurationScope> overrides = new LinkedHashSet<>();
        for (ConfigurationScope scope : values) {
            if (scope == null || scope == ConfigurationScope.DEPLOYMENT || !allowedScopes.contains(scope)) {
                throw ConfigurationRules.invalid();
            }
            overrides.add(scope);
        }
        return overrides;
    }

    private static void requireConstraintsMatch(ConfigurationValueType type, ConfigurationConstraints constraints) {
        boolean integerBounds = constraints.minimum() != null && constraints.maximum() != null;
        boolean lengthBounds = constraints.minLength() != null && constraints.maxLength() != null;
        boolean allowed = !constraints.allowedValues().isEmpty();
        boolean noInteger = constraints.minimum() == null && constraints.maximum() == null;
        boolean noLength = constraints.minLength() == null && constraints.maxLength() == null;
        boolean noPattern = constraints.pattern() == null;
        boolean valid =
                switch (type) {
                    case BOOLEAN -> noInteger && noLength && noPattern && !allowed;
                    case INTEGER -> integerBounds && noLength && noPattern && !allowed;
                    case STRING -> noInteger && lengthBounds && !allowed;
                    case ENUM -> noInteger && noLength && noPattern && allowed;
                };
        if (!valid) {
            throw ConfigurationRules.invalid();
        }
    }

    private static ConfigurationException invalidValue() {
        return new ConfigurationException(ConfigurationException.Code.INVALID_VALUE);
    }
}
