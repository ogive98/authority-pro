package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.DescriptorFamily;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.Outcome;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationResult;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.UiContributionEntry;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyDiagnostic;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyResolution;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator.LifecycleEvaluation;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator.LifecycleTransitionRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Internal read-only query port owned by Runtime over the startup projection. It answers the three
 * query kinds of the availability contract — resolve one capability, list one logical view, explain
 * one capability — from registered facts only. It is side-effect free, computes at query time and
 * never returns {@code executable: true}: no Access decision and no entitlement owner input exist
 * here, so missing owner states fail closed. No HTTP surface, no cache and no grant.
 */
public final class CapabilityReadModel {
    public static final String REGISTRY_UNAVAILABLE = "REGISTRY_UNAVAILABLE";
    public static final String TENANT_CONTEXT_MISSING = "TENANT_CONTEXT_MISSING";
    public static final String AUTHORIZATION_DENIED = "AUTHORIZATION_DENIED";
    public static final String ENTITLEMENT_MISSING = "ENTITLEMENT_MISSING";
    public static final String CAPABILITY_UNKNOWN = "CAPABILITY_UNKNOWN";
    public static final String CAPABILITY_AMBIGUOUS = "CAPABILITY_AMBIGUOUS";
    public static final String VIEW_SOURCE_UNDECLARED = "VIEW_SOURCE_UNDECLARED";
    public static final String INVALID_FIELD = "INVALID_FIELD";
    public static final List<String> LOGICAL_VIEWS =
            List.of("module", "capability", "contract", "policy", "connector", "ui", "tool");

    private static final List<String> OWNER_MISSING = List.of(AUTHORIZATION_DENIED, ENTITLEMENT_MISSING);
    private static final List<String> HELD_REGISTERED = List.of("declared", "validated", "registered");
    private static final String FRESHNESS_SOURCE = "startup-scan";
    private static final Comparator<ViewEntry> ENTRY_ORDER = Comparator.comparing(ViewEntry::entryRef);

    private final CapabilityRegistry registry;
    private final ModuleCatalogue modules;

    public CapabilityReadModel(CapabilityRegistry registry, ModuleCatalogue modules) {
        this.registry = registry;
        this.modules = modules;
    }

    public boolean available() {
        return unavailableReason() == null;
    }

    public String unavailableReason() {
        if (registry == null) return REGISTRY_UNAVAILABLE;
        if (!registry.available()) return registry.unavailableReason();
        if (modules == null || !modules.available()) return "MODULE_CATALOGUE_UNAVAILABLE";
        return null;
    }

    public DependencyResolution resolveDependencies() {
        return new DependencyResolver().resolve(registry, modules);
    }

    public LifecycleEvaluation evaluateLifecycleTransition(LifecycleTransitionRequest request) {
        return new LifecyclePlanEvaluator().evaluate(registry, request);
    }

    public CapabilityQueryResult resolve(String capabilityId, CallerContext context, Instant asOf) {
        Freshness freshness = freshness(asOf);
        String unavailable = unavailableReason();
        if (unavailable != null) {
            return new CapabilityQueryResult(
                    capabilityId, List.of(), false, unavailable, List.of(unavailable), freshness, List.of(), List.of());
        }
        if (context == null || !context.valid()) {
            return new CapabilityQueryResult(
                    capabilityId,
                    List.of(),
                    false,
                    TENANT_CONTEXT_MISSING,
                    List.of(TENANT_CONTEXT_MISSING),
                    freshness,
                    List.of(),
                    List.of());
        }
        DependencyResolution resolution = resolveDependencies();
        List<DependencyDiagnostic> conflicts = new ArrayList<>();
        for (DependencyDiagnostic diagnostic : resolution.diagnostics()) {
            if (diagnostic.capabilityId().equals(capabilityId)) conflicts.add(diagnostic);
        }
        CapabilityEntry entry = null;
        for (CapabilityEntry candidate : registry.capabilities()) {
            if (candidate.catalogueId().equals(capabilityId)) {
                entry = candidate;
                break;
            }
        }
        if (entry == null) {
            String failure = ambiguousRejected(capabilityId) ? CAPABILITY_AMBIGUOUS : CAPABILITY_UNKNOWN;
            return new CapabilityQueryResult(
                    capabilityId, List.of(), false, failure, List.of(failure), freshness, List.of(), conflicts);
        }
        String failure =
                conflicts.isEmpty() ? AUTHORIZATION_DENIED : conflicts.get(0).code();
        return new CapabilityQueryResult(
                capabilityId,
                HELD_REGISTERED,
                false,
                failure,
                OWNER_MISSING,
                freshness,
                List.of(entry.catalogueId()),
                conflicts);
    }

    public CapabilityQueryResult explain(String capabilityId, CallerContext context, Instant asOf) {
        return resolve(capabilityId, context, asOf);
    }

    public ViewListing list(String view, CallerContext context, Instant asOf) {
        Freshness freshness = freshness(asOf);
        String unavailable = unavailableReason();
        if (unavailable != null) {
            return new ViewListing(view, false, unavailable, List.of(), List.of(unavailable), freshness, List.of());
        }
        if (context == null || !context.valid()) {
            return new ViewListing(
                    view,
                    false,
                    TENANT_CONTEXT_MISSING,
                    List.of(),
                    List.of(TENANT_CONTEXT_MISSING),
                    freshness,
                    List.of());
        }
        if (view == null || !LOGICAL_VIEWS.contains(view)) {
            return new ViewListing(view, false, INVALID_FIELD, List.of(), List.of(INVALID_FIELD), freshness, List.of());
        }
        if ("module".equals(view)) {
            List<ViewEntry> entries = new ArrayList<>();
            for (ModuleCatalogue.Entry module : modules.modules()) {
                entries.add(new ViewEntry(module.manifest().id(), "validated", AUTHORIZATION_DENIED));
            }
            entries.sort(ENTRY_ORDER);
            return new ViewListing(view, false, AUTHORIZATION_DENIED, entries, OWNER_MISSING, freshness, List.of());
        }
        if ("capability".equals(view)) {
            DependencyResolution resolution = resolveDependencies();
            List<ViewEntry> entries = new ArrayList<>();
            for (CapabilityEntry entry : registry.capabilities()) {
                String failure = firstCode(resolution.diagnostics(), entry.catalogueId(), AUTHORIZATION_DENIED);
                entries.add(new ViewEntry(entry.catalogueId(), "registered", failure));
            }
            entries.sort(ENTRY_ORDER);
            String failure = resolution.diagnostics().isEmpty()
                    ? AUTHORIZATION_DENIED
                    : resolution.diagnostics().get(0).code();
            return new ViewListing(view, false, failure, entries, OWNER_MISSING, freshness, resolution.diagnostics());
        }
        if ("ui".equals(view)) {
            List<ViewEntry> entries = new ArrayList<>();
            for (UiContributionEntry contribution : registry.uiContributions()) {
                entries.add(new ViewEntry(contribution.id(), "registered", AUTHORIZATION_DENIED));
            }
            entries.sort(ENTRY_ORDER);
            return new ViewListing(view, false, AUTHORIZATION_DENIED, entries, OWNER_MISSING, freshness, List.of());
        }
        return new ViewListing(
                view, false, VIEW_SOURCE_UNDECLARED, List.of(), List.of(VIEW_SOURCE_UNDECLARED), freshness, List.of());
    }

    private boolean ambiguousRejected(String capabilityId) {
        for (RegistrationResult result : registry.results()) {
            if (result.family() == DescriptorFamily.CATALOGUE_RECORD
                    && result.outcome() == Outcome.REJECTED
                    && result.declaredId() != null
                    && result.declaredId().equals(capabilityId)
                    && result.codes().contains(CAPABILITY_AMBIGUOUS)) {
                return true;
            }
        }
        return false;
    }

    private static String firstCode(List<DependencyDiagnostic> diagnostics, String capabilityId, String fallback) {
        for (DependencyDiagnostic diagnostic : diagnostics) {
            if (diagnostic.capabilityId().equals(capabilityId)) return diagnostic.code();
        }
        return fallback;
    }

    private static Freshness freshness(Instant asOf) {
        return new Freshness(FRESHNESS_SOURCE, asOf, false);
    }

    /** Caller reference: tenant or organization identifier only, never credentials or payloads. */
    public record CallerContext(String tenantOrOrganizationId) {
        public boolean valid() {
            return tenantOrOrganizationId != null
                    && !tenantOrOrganizationId.trim().isEmpty();
        }
    }

    /** Query-time freshness fact: source, echoed as-of and stale flag. */
    public record Freshness(String source, Instant asOf, boolean stale) {}

    /** Availability projection facts for one capability; never a grant and never executable here. */
    public record CapabilityQueryResult(
            String capabilityId,
            List<String> heldStates,
            boolean executable,
            String failure,
            List<String> missingInputs,
            Freshness freshness,
            List<String> entryRefs,
            List<DependencyDiagnostic> conflicts) {

        public CapabilityQueryResult {
            heldStates = List.copyOf(heldStates);
            missingInputs = List.copyOf(missingInputs);
            entryRefs = List.copyOf(entryRefs);
            conflicts = List.copyOf(conflicts);
        }
    }

    /** One entry of a logical view listing with its highest observed state and failure code. */
    public record ViewEntry(String entryRef, String state, String failure) {}

    /** Deterministic listing of one logical view; missing sources stay explicit facts. */
    public record ViewListing(
            String view,
            boolean executable,
            String failure,
            List<ViewEntry> entries,
            List<String> missingInputs,
            Freshness freshness,
            List<DependencyDiagnostic> conflicts) {

        public ViewListing {
            entries = List.copyOf(entries);
            missingInputs = List.copyOf(missingInputs);
            conflicts = List.copyOf(conflicts);
        }
    }
}
