package com.authoritypro.platform.runtime.domain;

/** Bounded availability projection states; only {@code AVAILABLE} is fully operable and never executable here. */
public enum AvailabilityState {
    AVAILABLE,
    DEGRADED,
    UNAVAILABLE,
    UNKNOWN
}
