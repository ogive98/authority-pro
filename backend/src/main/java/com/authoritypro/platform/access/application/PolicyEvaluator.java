package com.authoritypro.platform.access.application;

import com.authoritypro.platform.access.domain.AccessDecision;
import com.authoritypro.platform.access.domain.MembershipAssignment;
import com.authoritypro.platform.access.domain.MembershipSelection;
import com.authoritypro.platform.access.domain.Permission;
import com.authoritypro.platform.access.domain.PermissionEvaluator;
import com.authoritypro.platform.access.domain.PolicyDecision;
import com.authoritypro.platform.access.domain.PolicyReason;
import java.util.List;
import java.util.Map;

/**
 * Pure fail-closed policy decision boundary version 1.0.0. It delegates grant resolution to the
 * existing AccessDecision and PermissionEvaluator and admits no contextual attribute; no I/O,
 * clock, random source, reflection, cache, mutable static state, framework, persistence or SQL.
 */
public final class PolicyEvaluator {
    private final AccessDecision accessDecision;

    public PolicyEvaluator(AccessDecision accessDecision) {
        if (accessDecision == null) throw new IllegalArgumentException("ACCESS_DECISION_REQUIRED");
        this.accessDecision = accessDecision;
    }

    public static PolicyEvaluator of(PermissionEvaluator evaluator) {
        return new PolicyEvaluator(new AccessDecision(evaluator));
    }

    public PolicyDecision decide(
            MembershipSelection selection, List<MembershipAssignment> assignments, Permission permission) {
        return decide(selection, assignments, permission, Map.of());
    }

    public PolicyDecision decide(
            MembershipSelection selection,
            List<MembershipAssignment> assignments,
            Permission permission,
            Map<String, ?> contextualAttributes) {
        if (selection == null) {
            return PolicyDecision.denied(PolicyDecision.UNRESOLVED_REVISION, PolicyReason.INVALID_REQUEST);
        }
        int revision = selection.authorizationRevision();
        if (assignments == null || permission == null || contextualAttributes == null || hasNullElement(assignments)) {
            return PolicyDecision.denied(revision, PolicyReason.INVALID_REQUEST);
        }
        if (!contextualAttributes.isEmpty()) {
            return PolicyDecision.denied(revision, PolicyReason.CONTEXT_NOT_SUPPORTED);
        }
        try {
            if (accessDecision.rolesFor(assignments, selection).isEmpty()) {
                return PolicyDecision.denied(revision, PolicyReason.SCOPE_UNRESOLVED);
            }
            if (accessDecision.permissionsFor(assignments, selection).isEmpty()) {
                return PolicyDecision.denied(revision, PolicyReason.SCOPE_UNRESOLVED);
            }
            if (!accessDecision.allows(assignments, selection, permission)) {
                return PolicyDecision.denied(revision, PolicyReason.PERMISSION_DENIED);
            }
            return PolicyDecision.permitted(revision);
        } catch (RuntimeException exception) {
            return PolicyDecision.denied(revision, PolicyReason.INVALID_REQUEST);
        }
    }

    private static boolean hasNullElement(List<MembershipAssignment> assignments) {
        for (MembershipAssignment assignment : assignments) {
            if (assignment == null) return true;
        }
        return false;
    }
}
