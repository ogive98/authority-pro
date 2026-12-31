package com.authoritypro.platform.access.domain;

/**
 * Immutable revisioned decision for policy contract 1.0.0. It carries only the contract version,
 * the pinned authorization revision (zero when invalid input cannot supply a valid one), the
 * bounded outcome and one safe reason; no labels, roles or provider metadata.
 */
public record PolicyDecision(
        String policyVersion, int authorizationRevision, PolicyOutcome outcome, PolicyReason reason) {
    public static final String POLICY_VERSION = "1.0.0";
    public static final int UNRESOLVED_REVISION = 0;

    public PolicyDecision {
        if (!POLICY_VERSION.equals(policyVersion)) throw new IllegalArgumentException("POLICY_VERSION_INVALID");
        if (authorizationRevision < UNRESOLVED_REVISION) throw new IllegalArgumentException("REVISION_INVALID");
        if (outcome == null || reason == null) throw new IllegalArgumentException("DECISION_INVALID");
        boolean permitted = reason == PolicyReason.PERMITTED;
        if (outcome == PolicyOutcome.ALLOW) {
            if (!permitted || authorizationRevision < 1) throw new IllegalArgumentException("DECISION_INVALID");
        } else if (permitted) {
            throw new IllegalArgumentException("DECISION_INVALID");
        }
    }

    public static PolicyDecision permitted(int authorizationRevision) {
        return new PolicyDecision(POLICY_VERSION, authorizationRevision, PolicyOutcome.ALLOW, PolicyReason.PERMITTED);
    }

    public static PolicyDecision denied(int authorizationRevision, PolicyReason reason) {
        if (reason == PolicyReason.PERMITTED) throw new IllegalArgumentException("DECISION_INVALID");
        return new PolicyDecision(POLICY_VERSION, authorizationRevision, PolicyOutcome.DENY, reason);
    }
}
