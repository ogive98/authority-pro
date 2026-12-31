package com.authoritypro.platform.runtime.domain;

/** Observed entitlement eligibility of a capability provider; never a permission grant. */
public enum AvailabilityEntitlementState {
    ENTITLED,
    UNENTITLED,
    UNKNOWN
}
