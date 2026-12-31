package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.AvailabilityActivation;
import com.authoritypro.platform.runtime.domain.AvailabilityConfigurationState;
import com.authoritypro.platform.runtime.domain.AvailabilityDependencyState;
import com.authoritypro.platform.runtime.domain.AvailabilityEntitlementState;
import com.authoritypro.platform.runtime.domain.AvailabilityException.Code;
import com.authoritypro.platform.runtime.domain.AvailabilityHealth;
import com.authoritypro.platform.runtime.domain.AvailabilityQuery;
import com.authoritypro.platform.runtime.domain.AvailabilityReason;
import com.authoritypro.platform.runtime.domain.AvailabilityRules;
import com.authoritypro.platform.runtime.domain.ProviderAvailabilityObservation;
import com.authoritypro.platform.runtime.domain.ProviderCapabilityDeclaration;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Separately versioned read-only availability projection proposed in FND-13. It combines immutable
 * provider-owned declarations with an injected observation source and answers one query with an
 * explicit bounded state and reason. It never returns an executable reference, never grants a
 * permission, never caches and never reads live state itself. Missing, stale, ambiguous,
 * incompatible, disabled, unconfigured, unentitled or unhealthy required inputs cannot yield
 * {@code AVAILABLE}.
 */
public final class AvailabilityProjection {
    public static final String VERSION = "1.0.0";

    private final Map<String, List<ProviderCapabilityDeclaration>> declarationsByCapability;
    private final ProviderAvailabilityObservationSource observations;
    private final Duration freshnessBound;

    public AvailabilityProjection(
            Set<ProviderCapabilityDeclaration> declarations,
            ProviderAvailabilityObservationSource observations,
            Duration freshnessBound) {
        if (declarations == null || observations == null) {
            throw AvailabilityRules.invalid(Code.INVALID_PROJECTION);
        }
        this.observations = observations;
        this.freshnessBound = AvailabilityRules.requireFreshnessBound(freshnessBound);
        Map<String, List<ProviderCapabilityDeclaration>> grouped = new TreeMap<>();
        for (ProviderCapabilityDeclaration declaration : declarations) {
            if (declaration == null) {
                throw AvailabilityRules.invalid(Code.INVALID_DECLARATION);
            }
            grouped.computeIfAbsent(declaration.capabilityId(), ignored -> new ArrayList<>())
                    .add(declaration);
        }
        Map<String, List<ProviderCapabilityDeclaration>> immutable = new TreeMap<>();
        grouped.forEach((capabilityId, list) -> {
            list.sort(Comparator.comparing(ProviderCapabilityDeclaration::providerId));
            immutable.put(capabilityId, List.copyOf(list));
        });
        this.declarationsByCapability = Map.copyOf(immutable);
    }

    public String projectionVersion() {
        return VERSION;
    }

    public Duration freshnessBound() {
        return freshnessBound;
    }

    public AvailabilityDecision project(AvailabilityQuery query) {
        if (query == null) {
            return decision(null, AvailabilityReason.INVALID_QUERY, null, null, null);
        }
        if (!validQuery(query)) {
            return decision(query, AvailabilityReason.INVALID_QUERY, null, null, null);
        }
        if (query.actorId() == null || query.actorId().isBlank()) {
            return decision(query, AvailabilityReason.ACTOR_MISSING, null, null, null);
        }
        if (!AvailabilityRules.isActor(query.actorId())) {
            return decision(query, AvailabilityReason.INVALID_QUERY, null, null, null);
        }
        List<ProviderCapabilityDeclaration> declarations = declarationsByCapability.get(query.capabilityId());
        if (declarations == null || declarations.isEmpty()) {
            return decision(query, AvailabilityReason.CAPABILITY_UNKNOWN, null, null, null);
        }
        if (declarations.size() > 1) {
            return decision(query, AvailabilityReason.CAPABILITY_AMBIGUOUS, null, null, null);
        }
        ProviderCapabilityDeclaration declaration = declarations.get(0);
        if (!declaration.contractVersion().equals(query.contractVersion())) {
            return decision(query, AvailabilityReason.VERSION_MISMATCH, null, null, null);
        }
        if (declaration.contractType() != query.contractType()) {
            return decision(query, AvailabilityReason.TYPE_MISMATCH, null, null, null);
        }
        if (!declaration.supportedProfile().equals(query.profile())) {
            return decision(query, AvailabilityReason.PROFILE_UNSUPPORTED, null, null, null);
        }
        if (!query.permissions().containsAll(declaration.requiredPermissions())) {
            return decision(query, AvailabilityReason.AUTHORIZATION_DENIED, null, null, null);
        }
        ProviderAvailabilityObservation observation;
        try {
            Optional<ProviderAvailabilityObservation> found =
                    observations.observe(declaration.providerId(), declaration.capabilityId());
            if (found == null || found.isEmpty()) {
                return decision(query, AvailabilityReason.OBSERVATION_MISSING, null, null, null);
            }
            observation = found.get();
        } catch (RuntimeException failure) {
            return decision(query, AvailabilityReason.OBSERVATION_FAILED, null, null, null);
        }
        String providerId = declaration.providerId();
        if (!observation.providerId().equals(providerId)
                || !observation.capabilityId().equals(declaration.capabilityId())) {
            return decision(query, AvailabilityReason.OBSERVATION_MISMATCH, providerId, null, null);
        }
        Instant observedAt = observation.observedAt();
        String revision = observation.revision();
        if (observedAt.isAfter(query.asOf())
                || Duration.between(observedAt, query.asOf()).compareTo(freshnessBound) > 0) {
            return decision(query, AvailabilityReason.OBSERVATION_STALE, providerId, revision, observedAt);
        }
        if (!observation.installedVersion().equals(declaration.moduleVersion())) {
            return decision(query, AvailabilityReason.MODULE_VERSION_MISMATCH, providerId, revision, observedAt);
        }
        if (!observation.installedDigest().equals(declaration.artifactDigest())) {
            return decision(query, AvailabilityReason.DIGEST_MISMATCH, providerId, revision, observedAt);
        }
        if (!observation.observedProfile().equals(query.profile())) {
            return decision(query, AvailabilityReason.PROFILE_UNSUPPORTED, providerId, revision, observedAt);
        }
        if (observation.activation() == AvailabilityActivation.DISABLED) {
            return decision(query, AvailabilityReason.DISABLED, providerId, revision, observedAt);
        }
        if (observation.dependencyState() == AvailabilityDependencyState.UNAVAILABLE) {
            return decision(query, AvailabilityReason.DEPENDENCIES_UNREADY, providerId, revision, observedAt);
        }
        if (observation.dependencyState() == AvailabilityDependencyState.UNKNOWN) {
            return decision(query, AvailabilityReason.DEPENDENCIES_UNKNOWN, providerId, revision, observedAt);
        }
        if (observation.health() == AvailabilityHealth.UNHEALTHY) {
            return decision(query, AvailabilityReason.UNHEALTHY, providerId, revision, observedAt);
        }
        if (observation.health() == AvailabilityHealth.DEGRADED) {
            return decision(query, AvailabilityReason.HEALTH_DEGRADED, providerId, revision, observedAt);
        }
        if (observation.health() == AvailabilityHealth.UNKNOWN) {
            return decision(query, AvailabilityReason.HEALTH_UNKNOWN, providerId, revision, observedAt);
        }
        if (observation.configurationState() == AvailabilityConfigurationState.UNCONFIGURED) {
            return decision(query, AvailabilityReason.UNCONFIGURED, providerId, revision, observedAt);
        }
        if (observation.configurationState() == AvailabilityConfigurationState.UNKNOWN) {
            return decision(query, AvailabilityReason.CONFIGURATION_UNKNOWN, providerId, revision, observedAt);
        }
        if (observation.entitlementState() == AvailabilityEntitlementState.UNENTITLED) {
            return decision(query, AvailabilityReason.UNENTITLED, providerId, revision, observedAt);
        }
        if (observation.entitlementState() == AvailabilityEntitlementState.UNKNOWN) {
            return decision(query, AvailabilityReason.ENTITLEMENT_UNKNOWN, providerId, revision, observedAt);
        }
        if (observation.activation() == AvailabilityActivation.DRAINING) {
            return decision(query, AvailabilityReason.DRAINING, providerId, revision, observedAt);
        }
        return decision(query, AvailabilityReason.NONE, providerId, revision, observedAt);
    }

    private static boolean validQuery(AvailabilityQuery query) {
        if (!AvailabilityRules.isToken(query.capabilityId())
                || !AvailabilityRules.isToken(query.contractVersion())
                || query.contractType() == null
                || !AvailabilityRules.isToken(query.profile())
                || query.asOf() == null) {
            return false;
        }
        for (String permission : query.permissions()) {
            if (!AvailabilityRules.isToken(permission)) {
                return false;
            }
        }
        return true;
    }

    private static AvailabilityDecision decision(
            AvailabilityQuery query,
            AvailabilityReason reason,
            String providerId,
            String revision,
            Instant observedAt) {
        return new AvailabilityDecision(
                VERSION,
                query == null ? null : query.capabilityId(),
                query == null ? null : query.contractVersion(),
                query == null ? null : query.contractType(),
                reason.state(),
                reason,
                providerId,
                revision,
                observedAt,
                query == null ? null : query.asOf(),
                false);
    }
}
