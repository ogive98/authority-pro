package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ConfigurationMutability;
import com.authoritypro.platform.runtime.domain.ConfigurationRules;
import com.authoritypro.platform.runtime.domain.ConfigurationValueType;

/**
 * Effective non-secret value with provenance and definition version. Secret and sensitive
 * definitions are refused before a resolution can be built.
 */
public record ConfigurationResolution(
        String key,
        String value,
        ConfigurationValueType type,
        Source source,
        int definitionVersion,
        ConfigurationMutability mutability) {
    public enum Source {
        DEFAULT,
        DEPLOYMENT_OVERRIDE
    }

    public ConfigurationResolution {
        key = ConfigurationRules.requireKey(key);
        if (value == null || type == null || source == null || mutability == null) {
            throw ConfigurationRules.invalid();
        }
        definitionVersion = ConfigurationRules.requireVersion(definitionVersion);
    }
}
