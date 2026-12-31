package com.authoritypro.platform.runtime.domain;

import com.authoritypro.platform.runtime.domain.AvailabilityException.Code;
import java.time.Instant;

/** Injection-ready observation fact supplied by a provider owner or an inert test source. */
public record ProviderAvailabilityObservation(
        String providerId,
        String capabilityId,
        String installedVersion,
        String installedDigest,
        String observedProfile,
        AvailabilityActivation activation,
        AvailabilityHealth health,
        AvailabilityDependencyState dependencyState,
        AvailabilityConfigurationState configurationState,
        AvailabilityEntitlementState entitlementState,
        String revision,
        Instant observedAt) {

    public ProviderAvailabilityObservation {
        providerId = AvailabilityRules.requireToken(providerId, Code.INVALID_OBSERVATION);
        capabilityId = AvailabilityRules.requireToken(capabilityId, Code.INVALID_OBSERVATION);
        installedVersion = AvailabilityRules.requireToken(installedVersion, Code.INVALID_OBSERVATION);
        installedDigest = AvailabilityRules.requireDigest(installedDigest, Code.INVALID_OBSERVATION);
        observedProfile = AvailabilityRules.requireToken(observedProfile, Code.INVALID_OBSERVATION);
        if (activation == null
                || health == null
                || dependencyState == null
                || configurationState == null
                || entitlementState == null) {
            throw AvailabilityRules.invalid(Code.INVALID_OBSERVATION);
        }
        revision = AvailabilityRules.requireToken(revision, Code.INVALID_OBSERVATION);
        observedAt = AvailabilityRules.requireInstant(observedAt, Code.INVALID_OBSERVATION);
    }
}
