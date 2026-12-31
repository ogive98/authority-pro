package com.authoritypro.platform.runtime.domain;

/** Declared change policy of a configuration definition; no hot-change path exists in this lot. */
public enum ConfigurationMutability {
    RESTART_REQUIRED,
    TRANSACTIONAL_HOT_CHANGE
}
