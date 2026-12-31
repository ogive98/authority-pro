package com.authoritypro.platform.runtime.domain;

/** Bounded availability reasons; each reason maps to exactly one projection state. */
public enum AvailabilityReason {
    NONE(AvailabilityState.AVAILABLE),
    INVALID_QUERY(AvailabilityState.UNAVAILABLE),
    CAPABILITY_UNKNOWN(AvailabilityState.UNKNOWN),
    CAPABILITY_AMBIGUOUS(AvailabilityState.UNAVAILABLE),
    VERSION_MISMATCH(AvailabilityState.UNAVAILABLE),
    TYPE_MISMATCH(AvailabilityState.UNAVAILABLE),
    ACTOR_MISSING(AvailabilityState.UNAVAILABLE),
    AUTHORIZATION_DENIED(AvailabilityState.UNAVAILABLE),
    PROFILE_UNSUPPORTED(AvailabilityState.UNAVAILABLE),
    OBSERVATION_MISSING(AvailabilityState.UNKNOWN),
    OBSERVATION_FAILED(AvailabilityState.UNAVAILABLE),
    OBSERVATION_STALE(AvailabilityState.UNKNOWN),
    OBSERVATION_MISMATCH(AvailabilityState.UNAVAILABLE),
    MODULE_VERSION_MISMATCH(AvailabilityState.UNAVAILABLE),
    DIGEST_MISMATCH(AvailabilityState.UNAVAILABLE),
    DISABLED(AvailabilityState.UNAVAILABLE),
    DRAINING(AvailabilityState.DEGRADED),
    HEALTH_DEGRADED(AvailabilityState.DEGRADED),
    UNHEALTHY(AvailabilityState.UNAVAILABLE),
    HEALTH_UNKNOWN(AvailabilityState.UNKNOWN),
    DEPENDENCIES_UNREADY(AvailabilityState.UNAVAILABLE),
    DEPENDENCIES_UNKNOWN(AvailabilityState.UNKNOWN),
    UNCONFIGURED(AvailabilityState.UNAVAILABLE),
    CONFIGURATION_UNKNOWN(AvailabilityState.UNKNOWN),
    UNENTITLED(AvailabilityState.UNAVAILABLE),
    ENTITLEMENT_UNKNOWN(AvailabilityState.UNKNOWN);

    private final AvailabilityState state;

    AvailabilityReason(AvailabilityState state) {
        this.state = state;
    }

    public AvailabilityState state() {
        return state;
    }
}
