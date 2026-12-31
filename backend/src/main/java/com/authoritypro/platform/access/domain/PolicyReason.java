package com.authoritypro.platform.access.domain;

/** Bounded non-enumerating reason vocabulary; only PERMITTED may produce ALLOW. */
public enum PolicyReason {
    PERMITTED,
    INVALID_REQUEST,
    SCOPE_UNRESOLVED,
    PERMISSION_DENIED,
    CONTEXT_NOT_SUPPORTED
}
