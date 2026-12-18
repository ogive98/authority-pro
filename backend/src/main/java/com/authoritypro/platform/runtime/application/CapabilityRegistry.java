package com.authoritypro.platform.runtime.application;

import java.util.List;

/**
 * Immutable in-memory projection written once at startup by {@link CapabilityRegistryAssembler}. An
 * entry records that a declaration passed validation and registration; it never grants a
 * permission, entitlement or flag and never proves an implementation. An unavailable registry is
 * served as such, never partially.
 */
public record CapabilityRegistry(
        List<CapabilityEntry> capabilities,
        List<UiContributionEntry> uiContributions,
        List<RegistrationResult> results,
        String unavailableReason) {

    public CapabilityRegistry {
        capabilities = List.copyOf(capabilities);
        uiContributions = List.copyOf(uiContributions);
        results = List.copyOf(results);
    }

    public boolean available() {
        return unavailableReason == null;
    }

    public static CapabilityRegistry unavailable(String reason) {
        return new CapabilityRegistry(List.of(), List.of(), List.of(), reason);
    }

    /** Registered capability declaration; its state is always {@code REGISTERED}. */
    public record CapabilityEntry(
            String catalogueId,
            String owner,
            String version,
            String contractVersion,
            String componentType,
            String family,
            String status,
            String lifecycleState,
            String digest,
            CatalogueRecord.DependencyFacts dependency,
            RegistrationState state) {}

    /** Registered first-party UI contribution; it declares visibility, never authorization. */
    public record UiContributionEntry(
            String id, String kind, String routeKey, String permission, String moduleId, String digest) {}

    public enum RegistrationState {
        DECLARED,
        VALIDATED,
        REGISTERED
    }

    public enum DescriptorFamily {
        CATALOGUE_RECORD,
        UI_CONTRIBUTION
    }

    public enum Outcome {
        ACCEPTED,
        REJECTED
    }

    /**
     * Outcome of one declaration. {@code source} is the compiled resource name for a catalogue
     * record or the module id for a UI contribution; {@code entryRef} is the registered reference
     * (catalogue id or contribution id) when accepted and {@code null} otherwise; {@code state} is
     * the highest state the declaration reached; {@code declaredId} is the validated catalogue id
     * when a record passed validation, including later rejections, and {@code null} otherwise;
     * {@code codes} is bounded.
     */
    public record RegistrationResult(
            DescriptorFamily family,
            String source,
            Outcome outcome,
            RegistrationState state,
            String entryRef,
            List<String> codes,
            String declaredId) {

        public RegistrationResult {
            codes = List.copyOf(codes);
        }

        public boolean accepted() {
            return outcome == Outcome.ACCEPTED;
        }
    }
}
