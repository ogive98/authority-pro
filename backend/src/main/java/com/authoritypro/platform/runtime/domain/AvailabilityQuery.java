package com.authoritypro.platform.runtime.domain;

import java.time.Instant;
import java.util.Set;

/** Read-only availability query carrying capability, actor, scope profile and evaluation time. */
public record AvailabilityQuery(
        String capabilityId,
        String contractVersion,
        AvailabilityContractType contractType,
        String actorId,
        String profile,
        Set<String> permissions,
        Instant asOf) {

    public AvailabilityQuery {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
