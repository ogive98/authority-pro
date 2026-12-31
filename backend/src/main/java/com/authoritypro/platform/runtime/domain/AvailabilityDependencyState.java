package com.authoritypro.platform.runtime.domain;

/** Observed readiness of the provider's required dependencies. */
public enum AvailabilityDependencyState {
    READY,
    UNAVAILABLE,
    UNKNOWN
}
