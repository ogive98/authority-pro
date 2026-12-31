package com.authoritypro.platform.runtime.domain;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Server-constructed execution context. It is built after authentication, membership verification
 * and permission evaluation; actor or scope metadata supplied in a request body is never accepted.
 */
public record ContractContext(
        ContractScope scope,
        UUID actorId,
        boolean membershipVerified,
        Set<String> permissions,
        UUID requestId,
        UUID correlationId,
        Long expectedRevision) {

    public ContractContext {
        if (scope == null) {
            throw new ContractEngineException(ContractEngineException.Code.SCOPE_MISSING);
        }
        if (actorId == null) {
            throw new ContractEngineException(ContractEngineException.Code.ACTOR_MISSING);
        }
        if (!membershipVerified) {
            throw new ContractEngineException(ContractEngineException.Code.MEMBERSHIP_MISSING);
        }
        if (permissions == null) {
            throw ContractRules.invalid();
        }
        Set<String> copy = new LinkedHashSet<>();
        for (String permission : permissions) {
            copy.add(ContractRules.requireToken(permission));
        }
        permissions = Set.copyOf(copy);
        if (requestId == null) {
            throw new ContractEngineException(ContractEngineException.Code.REQUEST_ID_MISSING);
        }
        if (expectedRevision != null) {
            ContractRules.requireNonNegative(expectedRevision);
        }
    }

    public void requirePermission(String permission) {
        String required = ContractRules.requireToken(permission);
        if (!permissions.contains(required)) {
            throw new ContractEngineException(ContractEngineException.Code.PERMISSION_DENIED);
        }
    }

    public void requireCurrentRevision(long currentRevision) {
        ContractRules.requireNonNegative(currentRevision);
        if (expectedRevision != null && expectedRevision != currentRevision) {
            throw new ContractEngineException(ContractEngineException.Code.REVISION_CONFLICT);
        }
    }
}
