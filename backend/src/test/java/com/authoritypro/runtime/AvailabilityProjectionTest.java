package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.AvailabilityDecision;
import com.authoritypro.platform.runtime.application.AvailabilityProjection;
import com.authoritypro.platform.runtime.application.ProviderAvailabilityObservationSource;
import com.authoritypro.platform.runtime.domain.AvailabilityActivation;
import com.authoritypro.platform.runtime.domain.AvailabilityConfigurationState;
import com.authoritypro.platform.runtime.domain.AvailabilityContractType;
import com.authoritypro.platform.runtime.domain.AvailabilityDependencyState;
import com.authoritypro.platform.runtime.domain.AvailabilityEntitlementState;
import com.authoritypro.platform.runtime.domain.AvailabilityException;
import com.authoritypro.platform.runtime.domain.AvailabilityException.Code;
import com.authoritypro.platform.runtime.domain.AvailabilityHealth;
import com.authoritypro.platform.runtime.domain.AvailabilityQuery;
import com.authoritypro.platform.runtime.domain.AvailabilityReason;
import com.authoritypro.platform.runtime.domain.AvailabilityRules;
import com.authoritypro.platform.runtime.domain.AvailabilityState;
import com.authoritypro.platform.runtime.domain.ProviderAvailabilityObservation;
import com.authoritypro.platform.runtime.domain.ProviderCapabilityDeclaration;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class AvailabilityProjectionTest {
    private static final String PROVIDER = "provider.runtime";
    private static final String OTHER_PROVIDER = "provider.runtime.other";
    private static final String CAPABILITY = "authority.runtime.available";
    private static final String VERSION = "1.0.0";
    private static final String PROFILE = "production";
    private static final String PERMISSION = "runtime.availability.read";
    private static final String DIGEST_A = "a".repeat(64);
    private static final String DIGEST_B = "b".repeat(64);
    private static final Instant AS_OF = Instant.parse("2026-12-31T10:00:00Z");
    private static final Instant OBSERVED_AT = AS_OF.minusSeconds(10);
    private static final Duration FRESHNESS = Duration.ofSeconds(30);

    private static ProviderCapabilityDeclaration declaration() {
        return declaration(PROVIDER, CAPABILITY);
    }

    private static ProviderCapabilityDeclaration declaration(String providerId, String capabilityId) {
        return new ProviderCapabilityDeclaration(
                providerId,
                capabilityId,
                VERSION,
                AvailabilityContractType.COMMAND,
                List.of("authority.runtime.command.input.v1", "authority.runtime.command.output.v1"),
                "authority.runtime",
                "1.2.0",
                DIGEST_A,
                PROFILE,
                Set.of(PERMISSION));
    }

    private static ProviderAvailabilityObservation observation() {
        return observation(
                AvailabilityActivation.ACTIVE,
                AvailabilityHealth.HEALTHY,
                AvailabilityDependencyState.READY,
                AvailabilityConfigurationState.CONFIGURED,
                AvailabilityEntitlementState.ENTITLED);
    }

    private static ProviderAvailabilityObservation observation(
            AvailabilityActivation activation,
            AvailabilityHealth health,
            AvailabilityDependencyState dependencies,
            AvailabilityConfigurationState configuration,
            AvailabilityEntitlementState entitlement) {
        return new ProviderAvailabilityObservation(
                PROVIDER,
                CAPABILITY,
                "1.2.0",
                DIGEST_A,
                PROFILE,
                activation,
                health,
                dependencies,
                configuration,
                entitlement,
                "r-1",
                OBSERVED_AT);
    }

    private static ProviderAvailabilityObservation observation(
            String installedVersion, String digest, String observedProfile, Instant observedAt) {
        return new ProviderAvailabilityObservation(
                PROVIDER,
                CAPABILITY,
                installedVersion,
                digest,
                observedProfile,
                AvailabilityActivation.ACTIVE,
                AvailabilityHealth.HEALTHY,
                AvailabilityDependencyState.READY,
                AvailabilityConfigurationState.CONFIGURED,
                AvailabilityEntitlementState.ENTITLED,
                "r-1",
                observedAt);
    }

    private static AvailabilityQuery query() {
        return new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "actor-1", PROFILE, Set.of(PERMISSION), AS_OF);
    }

    private static AvailabilityProjection projection(ProviderAvailabilityObservationSource source) {
        return new AvailabilityProjection(Set.of(declaration()), source, FRESHNESS);
    }

    private static AvailabilityProjection projection(ProviderAvailabilityObservation observation) {
        return projection((providerId, capabilityId) -> Optional.of(observation));
    }

    private static void assertDenied(AvailabilityDecision decision, AvailabilityReason reason) {
        assertEquals(reason.state(), decision.state());
        assertEquals(reason, decision.reason());
        assertTrue(!decision.executable());
        assertTrue(decision.state() != AvailabilityState.AVAILABLE);
    }

    @Test
    void freshHealthyProviderYieldsAvailableWithoutExecutableAuthority() {
        AvailabilityDecision decision = projection(observation()).project(query());

        assertEquals("1.0.0", decision.projectionVersion());
        assertEquals(CAPABILITY, decision.capabilityId());
        assertEquals(VERSION, decision.contractVersion());
        assertEquals(AvailabilityContractType.COMMAND, decision.contractType());
        assertEquals(AvailabilityState.AVAILABLE, decision.state());
        assertEquals(AvailabilityReason.NONE, decision.reason());
        assertEquals(PROVIDER, decision.providerId());
        assertEquals("r-1", decision.revision());
        assertEquals(OBSERVED_AT, decision.observedAt());
        assertEquals(AS_OF, decision.evaluatedAt());
        assertTrue(!decision.executable());

        AvailabilityQuery boundary = new AvailabilityQuery(
                CAPABILITY,
                VERSION,
                AvailabilityContractType.COMMAND,
                "actor-1",
                PROFILE,
                Set.of(PERMISSION),
                OBSERVED_AT.plus(FRESHNESS));
        assertEquals(
                AvailabilityReason.NONE,
                projection(observation()).project(boundary).reason());
    }

    @Test
    void unknownAndAmbiguousCapabilitiesNeverYieldAvailable() {
        AtomicInteger calls = new AtomicInteger();
        AvailabilityProjection projection = new AvailabilityProjection(
                Set.of(declaration()),
                (providerId, capabilityId) -> {
                    calls.incrementAndGet();
                    return Optional.of(observation());
                },
                FRESHNESS);
        AvailabilityQuery unknown = new AvailabilityQuery(
                "authority.runtime.unknown",
                VERSION,
                AvailabilityContractType.COMMAND,
                "actor-1",
                PROFILE,
                Set.of(PERMISSION),
                AS_OF);
        AvailabilityDecision missing = projection.project(unknown);
        assertDenied(missing, AvailabilityReason.CAPABILITY_UNKNOWN);
        assertEquals(AvailabilityState.UNKNOWN, missing.state());
        assertNull(missing.providerId());

        AvailabilityProjection ambiguous = new AvailabilityProjection(
                Set.of(declaration(PROVIDER, CAPABILITY), declaration(OTHER_PROVIDER, CAPABILITY)),
                (providerId, capabilityId) -> {
                    calls.incrementAndGet();
                    return Optional.of(observation());
                },
                FRESHNESS);
        AvailabilityDecision duplicate = ambiguous.project(query());
        assertDenied(duplicate, AvailabilityReason.CAPABILITY_AMBIGUOUS);
        assertNull(duplicate.providerId());
        assertEquals(0, calls.get());
    }

    @Test
    void versionTypeAndProfileMismatchesRefuse() {
        AtomicInteger calls = new AtomicInteger();
        AvailabilityProjection projection = new AvailabilityProjection(
                Set.of(declaration()),
                (providerId, capabilityId) -> {
                    calls.incrementAndGet();
                    return Optional.of(observation());
                },
                FRESHNESS);
        AvailabilityQuery wrongVersion = new AvailabilityQuery(
                CAPABILITY, "2.0.0", AvailabilityContractType.COMMAND, "actor-1", PROFILE, Set.of(PERMISSION), AS_OF);
        assertDenied(projection.project(wrongVersion), AvailabilityReason.VERSION_MISMATCH);
        AvailabilityQuery wrongType = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.QUERY, "actor-1", PROFILE, Set.of(PERMISSION), AS_OF);
        assertDenied(projection.project(wrongType), AvailabilityReason.TYPE_MISMATCH);
        AvailabilityQuery wrongProfile = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "actor-1", "sandbox", Set.of(PERMISSION), AS_OF);
        assertDenied(projection.project(wrongProfile), AvailabilityReason.PROFILE_UNSUPPORTED);
        assertEquals(0, calls.get());

        AvailabilityDecision observedProfile = projection(observation("1.2.0", DIGEST_A, "sandbox", OBSERVED_AT))
                .project(query());
        assertDenied(observedProfile, AvailabilityReason.PROFILE_UNSUPPORTED);
        assertEquals(PROVIDER, observedProfile.providerId());
    }

    @Test
    void missingActorAndPermissionDenialAvoidObservationAndLeakNothing() {
        AtomicInteger calls = new AtomicInteger();
        AvailabilityProjection projection = new AvailabilityProjection(
                Set.of(declaration()),
                (providerId, capabilityId) -> {
                    calls.incrementAndGet();
                    return Optional.of(observation());
                },
                FRESHNESS);
        AvailabilityQuery missingActor = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, null, PROFILE, Set.of(PERMISSION), AS_OF);
        AvailabilityDecision noActor = projection.project(missingActor);
        assertDenied(noActor, AvailabilityReason.ACTOR_MISSING);
        assertNull(noActor.providerId());
        assertNull(noActor.revision());
        assertNull(noActor.observedAt());

        AvailabilityQuery blankActor = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "  ", PROFILE, Set.of(PERMISSION), AS_OF);
        assertDenied(projection.project(blankActor), AvailabilityReason.ACTOR_MISSING);

        AvailabilityQuery denied = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "actor-1", PROFILE, Set.of(), AS_OF);
        AvailabilityDecision decision = projection.project(denied);
        assertDenied(decision, AvailabilityReason.AUTHORIZATION_DENIED);
        assertNull(decision.providerId());
        assertNull(decision.revision());
        assertNull(decision.observedAt());
        assertEquals(0, calls.get());

        AvailabilityQuery invalidPermission = new AvailabilityQuery(
                CAPABILITY,
                VERSION,
                AvailabilityContractType.COMMAND,
                "actor-1",
                PROFILE,
                Set.of("Not A Permission"),
                AS_OF);
        assertDenied(projection.project(invalidPermission), AvailabilityReason.INVALID_QUERY);
        AvailabilityQuery invalidActor = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "bad actor", PROFILE, Set.of(PERMISSION), AS_OF);
        assertDenied(projection.project(invalidActor), AvailabilityReason.INVALID_QUERY);
        assertEquals(0, calls.get());
    }

    @Test
    void staleMissingFutureAndFailedObservationsNeverYieldAvailable() {
        AvailabilityProjection emptyObservation = new AvailabilityProjection(
                Set.of(declaration()), (providerId, capabilityId) -> Optional.empty(), FRESHNESS);
        AvailabilityDecision missing = emptyObservation.project(query());
        assertDenied(missing, AvailabilityReason.OBSERVATION_MISSING);
        assertEquals(AvailabilityState.UNKNOWN, missing.state());

        AvailabilityProjection failing = new AvailabilityProjection(
                Set.of(declaration()),
                (providerId, capabilityId) -> {
                    throw new IllegalStateException("observation source down");
                },
                FRESHNESS);
        assertDenied(failing.project(query()), AvailabilityReason.OBSERVATION_FAILED);

        AvailabilityDecision stale = projection(observation("1.2.0", DIGEST_A, PROFILE, AS_OF.minusSeconds(31)))
                .project(query());
        assertDenied(stale, AvailabilityReason.OBSERVATION_STALE);
        assertEquals(AvailabilityState.UNKNOWN, stale.state());
        assertEquals(PROVIDER, stale.providerId());
        assertEquals("r-1", stale.revision());
        assertEquals(AS_OF.minusSeconds(31), stale.observedAt());

        AvailabilityDecision future = projection(observation("1.2.0", DIGEST_A, PROFILE, AS_OF.plusSeconds(1)))
                .project(query());
        assertDenied(future, AvailabilityReason.OBSERVATION_STALE);
        assertEquals(AvailabilityState.UNKNOWN, future.state());
    }

    @Test
    void observationIdentityVersionDigestAndObservedProfileMismatchesRefuse() {
        ProviderAvailabilityObservation wrongProvider = new ProviderAvailabilityObservation(
                OTHER_PROVIDER,
                CAPABILITY,
                "1.2.0",
                DIGEST_A,
                PROFILE,
                AvailabilityActivation.ACTIVE,
                AvailabilityHealth.HEALTHY,
                AvailabilityDependencyState.READY,
                AvailabilityConfigurationState.CONFIGURED,
                AvailabilityEntitlementState.ENTITLED,
                "r-1",
                OBSERVED_AT);
        AvailabilityDecision mismatch = projection(wrongProvider).project(query());
        assertDenied(mismatch, AvailabilityReason.OBSERVATION_MISMATCH);
        assertEquals(PROVIDER, mismatch.providerId());
        assertNull(mismatch.revision());

        ProviderAvailabilityObservation wrongCapability = new ProviderAvailabilityObservation(
                PROVIDER,
                "authority.runtime.other",
                "1.2.0",
                DIGEST_A,
                PROFILE,
                AvailabilityActivation.ACTIVE,
                AvailabilityHealth.HEALTHY,
                AvailabilityDependencyState.READY,
                AvailabilityConfigurationState.CONFIGURED,
                AvailabilityEntitlementState.ENTITLED,
                "r-1",
                OBSERVED_AT);
        assertDenied(projection(wrongCapability).project(query()), AvailabilityReason.OBSERVATION_MISMATCH);

        assertDenied(
                projection(observation("1.3.0", DIGEST_A, PROFILE, OBSERVED_AT)).project(query()),
                AvailabilityReason.MODULE_VERSION_MISMATCH);
        assertDenied(
                projection(observation("1.2.0", DIGEST_B, PROFILE, OBSERVED_AT)).project(query()),
                AvailabilityReason.DIGEST_MISMATCH);
    }

    @Test
    void lifecycleHealthDependenciesConfigurationAndEntitlementFactsMapToBoundedStates() {
        assertEquals(
                AvailabilityReason.DISABLED,
                projection(observation(
                                AvailabilityActivation.DISABLED,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.READY,
                                AvailabilityConfigurationState.CONFIGURED,
                                AvailabilityEntitlementState.ENTITLED))
                        .project(query())
                        .reason());
        assertEquals(
                AvailabilityReason.UNHEALTHY,
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.UNHEALTHY,
                                AvailabilityDependencyState.READY,
                                AvailabilityConfigurationState.CONFIGURED,
                                AvailabilityEntitlementState.ENTITLED))
                        .project(query())
                        .reason());
        AvailabilityDecision degradedHealth = projection(observation(
                        AvailabilityActivation.ACTIVE,
                        AvailabilityHealth.DEGRADED,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED))
                .project(query());
        assertDenied(degradedHealth, AvailabilityReason.HEALTH_DEGRADED);
        assertEquals(AvailabilityState.DEGRADED, degradedHealth.state());
        AvailabilityDecision unknownHealth = projection(observation(
                        AvailabilityActivation.ACTIVE,
                        AvailabilityHealth.UNKNOWN,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED))
                .project(query());
        assertDenied(unknownHealth, AvailabilityReason.HEALTH_UNKNOWN);
        assertEquals(AvailabilityState.UNKNOWN, unknownHealth.state());
        assertDenied(
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.UNAVAILABLE,
                                AvailabilityConfigurationState.CONFIGURED,
                                AvailabilityEntitlementState.ENTITLED))
                        .project(query()),
                AvailabilityReason.DEPENDENCIES_UNREADY);
        assertDenied(
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.UNKNOWN,
                                AvailabilityConfigurationState.CONFIGURED,
                                AvailabilityEntitlementState.ENTITLED))
                        .project(query()),
                AvailabilityReason.DEPENDENCIES_UNKNOWN);
        assertDenied(
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.READY,
                                AvailabilityConfigurationState.UNCONFIGURED,
                                AvailabilityEntitlementState.ENTITLED))
                        .project(query()),
                AvailabilityReason.UNCONFIGURED);
        assertDenied(
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.READY,
                                AvailabilityConfigurationState.UNKNOWN,
                                AvailabilityEntitlementState.ENTITLED))
                        .project(query()),
                AvailabilityReason.CONFIGURATION_UNKNOWN);
        assertDenied(
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.READY,
                                AvailabilityConfigurationState.CONFIGURED,
                                AvailabilityEntitlementState.UNENTITLED))
                        .project(query()),
                AvailabilityReason.UNENTITLED);
        assertDenied(
                projection(observation(
                                AvailabilityActivation.ACTIVE,
                                AvailabilityHealth.HEALTHY,
                                AvailabilityDependencyState.READY,
                                AvailabilityConfigurationState.CONFIGURED,
                                AvailabilityEntitlementState.UNKNOWN))
                        .project(query()),
                AvailabilityReason.ENTITLEMENT_UNKNOWN);
        AvailabilityDecision draining = projection(observation(
                        AvailabilityActivation.DRAINING,
                        AvailabilityHealth.HEALTHY,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED))
                .project(query());
        assertDenied(draining, AvailabilityReason.DRAINING);
        assertEquals(AvailabilityState.DEGRADED, draining.state());

        AvailabilityDecision drainingUnhealthy = projection(observation(
                        AvailabilityActivation.DRAINING,
                        AvailabilityHealth.UNHEALTHY,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED))
                .project(query());
        assertDenied(drainingUnhealthy, AvailabilityReason.UNHEALTHY);
    }

    @Test
    void invalidDeclarationsObservationsQueriesAndBoundsFailClosed() {
        ProviderAvailabilityObservationSource source = (providerId, capabilityId) -> Optional.of(observation());
        assertCode(Code.INVALID_PROJECTION, () -> new AvailabilityProjection(null, source, FRESHNESS));
        assertCode(Code.INVALID_PROJECTION, () -> new AvailabilityProjection(Set.of(declaration()), null, FRESHNESS));
        assertCode(Code.INVALID_PROJECTION, () -> new AvailabilityProjection(Set.of(declaration()), source, null));
        assertCode(
                Code.INVALID_PROJECTION,
                () -> new AvailabilityProjection(Set.of(declaration()), source, Duration.ZERO));
        assertCode(
                Code.INVALID_PROJECTION,
                () -> new AvailabilityProjection(Set.of(declaration()), source, Duration.ofSeconds(-1)));
        assertCode(
                Code.INVALID_PROJECTION,
                () -> new AvailabilityProjection(
                        Set.of(declaration()), source, AvailabilityRules.MAX_FRESHNESS_BOUND.plusSeconds(1)));
        Set<ProviderCapabilityDeclaration> withNull = new HashSet<>();
        withNull.add(null);
        assertCode(Code.INVALID_DECLARATION, () -> new AvailabilityProjection(withNull, source, FRESHNESS));

        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        "Bad Capability",
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        List.of(),
                        "authority.runtime",
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        Set.of(PERMISSION)));
        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        CAPABILITY,
                        VERSION,
                        null,
                        List.of(),
                        "authority.runtime",
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        Set.of(PERMISSION)));
        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        null,
                        "authority.runtime",
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        Set.of(PERMISSION)));
        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        List.of("bad schema"),
                        "authority.runtime",
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        Set.of(PERMISSION)));
        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        List.of(),
                        "authority.runtime",
                        "1.2.0",
                        "not-a-digest",
                        PROFILE,
                        Set.of(PERMISSION)));
        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        List.of(),
                        "authority.runtime",
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        null));
        assertCode(
                Code.INVALID_DECLARATION,
                () -> new ProviderCapabilityDeclaration(
                        PROVIDER,
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        List.of(),
                        "authority.runtime",
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        Set.of("Invalid Permission")));

        assertCode(
                Code.INVALID_OBSERVATION,
                () -> new ProviderAvailabilityObservation(
                        PROVIDER,
                        CAPABILITY,
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        null,
                        AvailabilityHealth.HEALTHY,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED,
                        "r-1",
                        OBSERVED_AT));
        assertCode(
                Code.INVALID_OBSERVATION,
                () -> new ProviderAvailabilityObservation(
                        PROVIDER,
                        CAPABILITY,
                        "1.2.0",
                        "bad-digest",
                        PROFILE,
                        AvailabilityActivation.ACTIVE,
                        AvailabilityHealth.HEALTHY,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED,
                        "r-1",
                        OBSERVED_AT));
        assertCode(
                Code.INVALID_OBSERVATION,
                () -> new ProviderAvailabilityObservation(
                        PROVIDER,
                        CAPABILITY,
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        AvailabilityActivation.ACTIVE,
                        AvailabilityHealth.HEALTHY,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED,
                        "Bad Revision",
                        OBSERVED_AT));
        assertCode(
                Code.INVALID_OBSERVATION,
                () -> new ProviderAvailabilityObservation(
                        PROVIDER,
                        CAPABILITY,
                        "1.2.0",
                        DIGEST_A,
                        PROFILE,
                        AvailabilityActivation.ACTIVE,
                        AvailabilityHealth.HEALTHY,
                        AvailabilityDependencyState.READY,
                        AvailabilityConfigurationState.CONFIGURED,
                        AvailabilityEntitlementState.ENTITLED,
                        "r-1",
                        null));

        AtomicInteger calls = new AtomicInteger();
        AvailabilityProjection projection = new AvailabilityProjection(
                Set.of(declaration()),
                (providerId, capabilityId) -> {
                    calls.incrementAndGet();
                    return Optional.of(observation());
                },
                FRESHNESS);
        AvailabilityDecision nullQuery = projection.project(null);
        assertDenied(nullQuery, AvailabilityReason.INVALID_QUERY);
        assertNull(nullQuery.capabilityId());
        assertNull(nullQuery.evaluatedAt());
        assertDenied(
                projection.project(new AvailabilityQuery(
                        null,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        "actor-1",
                        PROFILE,
                        Set.of(PERMISSION),
                        AS_OF)),
                AvailabilityReason.INVALID_QUERY);
        assertDenied(
                projection.project(new AvailabilityQuery(
                        CAPABILITY, VERSION, null, "actor-1", PROFILE, Set.of(PERMISSION), AS_OF)),
                AvailabilityReason.INVALID_QUERY);
        assertDenied(
                projection.project(new AvailabilityQuery(
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        "actor-1",
                        PROFILE,
                        Set.of(PERMISSION),
                        null)),
                AvailabilityReason.INVALID_QUERY);
        assertDenied(
                projection.project(new AvailabilityQuery(
                        CAPABILITY,
                        "Bad Version",
                        AvailabilityContractType.COMMAND,
                        "actor-1",
                        PROFILE,
                        Set.of(PERMISSION),
                        AS_OF)),
                AvailabilityReason.INVALID_QUERY);
        assertDenied(
                projection.project(new AvailabilityQuery(
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        "actor-1",
                        null,
                        Set.of(PERMISSION),
                        AS_OF)),
                AvailabilityReason.INVALID_QUERY);
        assertEquals(0, calls.get());

        AvailabilityDecision nullPermissions = projection.project(new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "actor-1", PROFILE, null, AS_OF));
        assertDenied(nullPermissions, AvailabilityReason.AUTHORIZATION_DENIED);
        assertEquals(0, calls.get());

        AvailabilityException nullCode = new AvailabilityException(null);
        assertEquals(Code.INVALID_PROJECTION, nullCode.code());
        assertEquals("INVALID_PROJECTION", nullCode.getMessage());
        assertCode(
                Code.INVALID_PROJECTION,
                () -> new AvailabilityDecision(
                        "1.0.0",
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        AvailabilityState.AVAILABLE,
                        AvailabilityReason.NONE,
                        PROVIDER,
                        "r-1",
                        OBSERVED_AT,
                        AS_OF,
                        true));
        assertCode(
                Code.INVALID_PROJECTION,
                () -> new AvailabilityDecision(
                        "1.0.0",
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        AvailabilityState.AVAILABLE,
                        AvailabilityReason.DISABLED,
                        PROVIDER,
                        "r-1",
                        OBSERVED_AT,
                        AS_OF,
                        false));
        assertCode(
                Code.INVALID_PROJECTION,
                () -> new AvailabilityDecision(
                        "1.0.0",
                        CAPABILITY,
                        VERSION,
                        AvailabilityContractType.COMMAND,
                        AvailabilityState.AVAILABLE,
                        AvailabilityReason.NONE,
                        null,
                        "r-1",
                        OBSERVED_AT,
                        AS_OF,
                        false));
    }

    @Test
    void projectionIsDeterministicSideEffectFreeAndExposesNoLiveState() {
        AtomicInteger calls = new AtomicInteger();
        Set<ProviderCapabilityDeclaration> declarations = new HashSet<>(Set.of(declaration()));
        Set<String> permissions = new HashSet<>(Set.of(PERMISSION));
        AvailabilityProjection projection = new AvailabilityProjection(
                declarations,
                (providerId, capabilityId) -> {
                    calls.incrementAndGet();
                    return Optional.of(observation());
                },
                FRESHNESS);
        AvailabilityQuery query = new AvailabilityQuery(
                CAPABILITY, VERSION, AvailabilityContractType.COMMAND, "actor-1", PROFILE, permissions, AS_OF);
        declarations.clear();
        permissions.clear();

        AvailabilityDecision first = projection.project(query);
        AvailabilityDecision second = projection.project(query);

        assertEquals(AvailabilityState.AVAILABLE, first.state());
        assertEquals(first, second);
        assertEquals(2, calls.get());
        assertEquals("1.0.0", projection.projectionVersion());
        assertEquals(FRESHNESS, projection.freshnessBound());
        assertEquals(
                List.of("INVALID_DECLARATION", "INVALID_OBSERVATION", "INVALID_QUERY", "INVALID_PROJECTION"),
                Arrays.stream(Code.values()).map(Enum::name).toList());
    }

    private static void assertCode(Code expected, org.junit.jupiter.api.function.Executable executable) {
        AvailabilityException failure = assertThrows(AvailabilityException.class, executable);
        assertEquals(expected, failure.code());
        assertEquals(expected.name(), failure.getMessage());
    }
}
