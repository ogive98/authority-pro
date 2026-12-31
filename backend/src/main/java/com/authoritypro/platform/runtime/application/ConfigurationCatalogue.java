package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ConfigurationDefinition;
import com.authoritypro.platform.runtime.domain.ConfigurationException;
import com.authoritypro.platform.runtime.domain.ConfigurationRules;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Explicit build-time validated configuration definitions. No classpath scanning, no persistence,
 * no write path and no cache are part of this bounded socle.
 */
public final class ConfigurationCatalogue {
    private final Set<String> declaredOwners;
    private final Map<String, ConfigurationDefinition> definitions;

    private ConfigurationCatalogue(Set<String> declaredOwners, Map<String, ConfigurationDefinition> definitions) {
        this.declaredOwners = declaredOwners;
        this.definitions = definitions;
    }

    public static ConfigurationCatalogue of(Set<String> declaredOwners, List<ConfigurationDefinition> definitions) {
        if (declaredOwners == null || definitions == null) {
            throw ConfigurationRules.invalid();
        }
        Set<String> owners = new TreeSet<>();
        for (String owner : declaredOwners) {
            owners.add(ConfigurationRules.requireToken(owner));
        }
        Map<String, ConfigurationDefinition> byKey = new LinkedHashMap<>();
        for (ConfigurationDefinition definition : definitions) {
            if (definition == null) {
                throw ConfigurationRules.invalid();
            }
            if (!owners.contains(definition.owner())) {
                throw new ConfigurationException(ConfigurationException.Code.UNDECLARED_OWNER);
            }
            if (byKey.putIfAbsent(definition.key(), definition) != null) {
                throw new ConfigurationException(ConfigurationException.Code.DUPLICATE_DEFINITION);
            }
        }
        return new ConfigurationCatalogue(Set.copyOf(owners), Map.copyOf(byKey));
    }

    public ConfigurationDefinition require(String key) {
        String checked = ConfigurationRules.requireKey(key);
        ConfigurationDefinition definition = definitions.get(checked);
        if (definition == null) {
            throw new ConfigurationException(ConfigurationException.Code.UNKNOWN_KEY);
        }
        return definition;
    }

    public int size() {
        return definitions.size();
    }

    public Set<String> declaredOwners() {
        return declaredOwners;
    }

    public Set<String> keys() {
        return definitions.keySet();
    }
}
