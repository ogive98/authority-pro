package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ConfigurationContext;
import com.authoritypro.platform.runtime.domain.ConfigurationDefinition;
import com.authoritypro.platform.runtime.domain.ConfigurationException;
import com.authoritypro.platform.runtime.domain.ConfigurationRules;
import com.authoritypro.platform.runtime.domain.ConfigurationScope;
import java.util.Map;

/**
 * Guarded read-only entry point for declared deployment settings. It resolves the requested key
 * against the explicit deployment source or the safe default, performs no write or audit, and
 * never returns secret or sensitive values.
 */
public final class ConfigurationBoundary {
    private ConfigurationBoundary() {}

    public static ConfigurationResolution read(
            ConfigurationContext context,
            String key,
            ConfigurationCatalogue catalogue,
            Map<String, String> deploymentValues) {
        if (context == null) {
            throw new ConfigurationException(ConfigurationException.Code.SCOPE_MISSING);
        }
        if (catalogue == null || deploymentValues == null) {
            throw ConfigurationRules.invalid();
        }
        ConfigurationDefinition definition = catalogue.require(key);
        if (context.scope() != ConfigurationScope.DEPLOYMENT
                || !definition.allowedScopes().contains(ConfigurationScope.DEPLOYMENT)) {
            throw new ConfigurationException(ConfigurationException.Code.SCOPE_DENIED);
        }
        if (definition.secret()) {
            throw new ConfigurationException(ConfigurationException.Code.SECRET_VALUE_FORBIDDEN);
        }
        context.requirePermission(definition.readPermission());
        if (!deploymentValues.containsKey(definition.key())) {
            if (definition.required()) {
                throw new ConfigurationException(ConfigurationException.Code.MISSING_VALUE);
            }
            return new ConfigurationResolution(
                    definition.key(),
                    definition.defaultValue(),
                    definition.type(),
                    ConfigurationResolution.Source.DEFAULT,
                    definition.definitionVersion(),
                    definition.mutability());
        }
        String override = deploymentValues.get(definition.key());
        if (override == null) {
            throw new ConfigurationException(ConfigurationException.Code.INVALID_VALUE);
        }
        return new ConfigurationResolution(
                definition.key(),
                definition.validateValue(override),
                definition.type(),
                ConfigurationResolution.Source.DEPLOYMENT_OVERRIDE,
                definition.definitionVersion(),
                definition.mutability());
    }
}
