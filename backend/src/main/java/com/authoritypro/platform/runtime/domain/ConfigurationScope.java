package com.authoritypro.platform.runtime.domain;

/** Allowed configuration scopes; no implicit scope fallback is performed. */
public enum ConfigurationScope {
    DEPLOYMENT,
    TENANT,
    COMPANY
}
