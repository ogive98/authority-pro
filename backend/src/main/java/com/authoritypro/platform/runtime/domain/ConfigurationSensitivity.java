package com.authoritypro.platform.runtime.domain;

/** Classification controlling whether a read path may ever expose a configuration value. */
public enum ConfigurationSensitivity {
    PUBLIC_SAFE,
    INTERNAL,
    SENSITIVE,
    SECRET_REFERENCE;

    public boolean secret() {
        return this == SENSITIVE || this == SECRET_REFERENCE;
    }
}
