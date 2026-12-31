package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.ConfigurationConstraints;
import com.authoritypro.platform.runtime.domain.ConfigurationDefinition;
import com.authoritypro.platform.runtime.domain.ConfigurationMutability;
import com.authoritypro.platform.runtime.domain.ConfigurationScope;
import com.authoritypro.platform.runtime.domain.ConfigurationSensitivity;
import com.authoritypro.platform.runtime.domain.ConfigurationValueType;
import java.util.List;
import java.util.Set;

/**
 * Declared runtime-owned deployment settings of the bounded FND-18 lot. This catalogue is a
 * build-time contract only; existing Spring bindings and launcher validation remain authoritative
 * and no startup wiring is added.
 */
public final class RuntimeDeploymentSettings {
    public static final String OWNER = "runtime";
    public static final String READ_PERMISSION = "runtime.configuration.read";
    public static final String WRITE_PERMISSION = "runtime.configuration.write";
    public static final String HSTS_MAX_AGE = "authority.http.hsts-max-age";
    public static final String SESSION_COOKIE_NAME = "authority.session.cookie-name";
    public static final String SESSION_SECURE = "authority.session.secure";
    public static final String WORKER_ID = "authority.runtime.worker-id";
    private static final long MAX_HSTS_AGE_SECONDS = 63_072_000L;
    private static final String WORKER_ID_PATTERN = "[A-Za-z0-9][A-Za-z0-9._:@-]{0,127}";

    private RuntimeDeploymentSettings() {}

    public static ConfigurationCatalogue catalogue() {
        return ConfigurationCatalogue.of(
                Set.of(OWNER),
                List.of(
                        definition(
                                HSTS_MAX_AGE,
                                ConfigurationValueType.INTEGER,
                                null,
                                true,
                                ConfigurationSensitivity.PUBLIC_SAFE,
                                ConfigurationConstraints.integer(0, MAX_HSTS_AGE_SECONDS)),
                        definition(
                                SESSION_COOKIE_NAME,
                                ConfigurationValueType.STRING,
                                null,
                                true,
                                ConfigurationSensitivity.INTERNAL,
                                ConfigurationConstraints.string(1, 64, "[A-Za-z0-9_-]{1,64}")),
                        definition(
                                SESSION_SECURE,
                                ConfigurationValueType.BOOLEAN,
                                null,
                                true,
                                ConfigurationSensitivity.PUBLIC_SAFE,
                                ConfigurationConstraints.booleanValue()),
                        definition(
                                WORKER_ID,
                                ConfigurationValueType.STRING,
                                "authority-pro-local",
                                false,
                                ConfigurationSensitivity.INTERNAL,
                                ConfigurationConstraints.string(1, 128, WORKER_ID_PATTERN))));
    }

    private static ConfigurationDefinition definition(
            String key,
            ConfigurationValueType type,
            String defaultValue,
            boolean required,
            ConfigurationSensitivity sensitivity,
            ConfigurationConstraints constraints) {
        return new ConfigurationDefinition(
                key,
                OWNER,
                type,
                Set.of(ConfigurationScope.DEPLOYMENT),
                Set.of(),
                defaultValue,
                required,
                sensitivity,
                ConfigurationMutability.RESTART_REQUIRED,
                READ_PERMISSION,
                WRITE_PERMISSION,
                1,
                constraints);
    }
}
