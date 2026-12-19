package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.DescriptorFamily;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.Outcome;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationResult;
import com.authoritypro.platform.runtime.application.CompatibilityEvaluator.TupleFact;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyDiagnostic;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyResolution;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Pure validation of an already-assembled technical package against registered declarations,
 * dependency resolution and recorded compatibility tuples. It returns {@code PASS} only when no
 * bounded code applies; {@code PASS} means structurally valid and consistent metadata only, never
 * installed, activated, authorized, entitled or executable. Provenance is checked for presence only
 * and never verified.
 */
public final class TechnicalPackageValidator {
    public static final String PASS = "PASS";
    public static final String REJECT = "REJECT";

    public static final String MANIFEST_REF_MISSING = "MANIFEST_REF_MISSING";
    public static final String CATALOGUE_RECORD_UNKNOWN = "CATALOGUE_RECORD_UNKNOWN";
    public static final String COMPATIBILITY_TUPLE_UNKNOWN = "COMPATIBILITY_TUPLE_UNKNOWN";
    public static final String UI_CONTRIBUTION_UNKNOWN = "UI_CONTRIBUTION_UNKNOWN";
    public static final String PROVENANCE_MISSING = "PROVENANCE_MISSING";
    public static final String UNSUPPORTED_PACKAGE_CONTENT = "UNSUPPORTED_PACKAGE_CONTENT";
    public static final String SIZE_LIMIT_EXCEEDED = "SIZE_LIMIT_EXCEEDED";
    public static final String OUTCOME_CODE_CONFLICT = "OUTCOME_CODE_CONFLICT";
    public static final String CODE_REQUIRED = "CODE_REQUIRED";
    public static final String MODULE_CATALOGUE_UNAVAILABLE = "MODULE_CATALOGUE_UNAVAILABLE";

    private static final int MAX_REFERENCE = 256;
    private static final int MAX_REFS = 256;
    private static final int MAX_TOTAL = 64 * 1024;
    private static final Pattern CATALOGUE_ID = Pattern.compile(
            "^authority\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$");
    private static final Pattern VERSION = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");
    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:/@-]*$");
    private static final Pattern ERROR_CODE = Pattern.compile("^[A-Z][A-Z0-9_]*$");
    private static final List<String> PROHIBITED = List.of(
            "<script",
            "javascript:",
            "data:text/html",
            "eval(",
            "new function",
            "class:",
            "jar:",
            "password=",
            "secret=",
            "token=",
            "-----begin",
            "bearer ");

    public PackageValidationResult validate(
            PackageFacts facts, CapabilityRegistry registry, ModuleCatalogue modules, List<TupleFact> tuples) {
        if (facts == null) {
            return result(null, Set.of(CompatibilityEvaluator.INVALID_RECORD));
        }
        Set<String> codes = new TreeSet<>();
        boolean resolvable = validateShape(facts, codes);
        boolean registryAvailable = registry != null && registry.available();
        boolean modulesAvailable = modules != null && modules.available();
        if (!registryAvailable) {
            codes.add(registry == null ? CapabilityReadModel.REGISTRY_UNAVAILABLE : registry.unavailableReason());
        }
        if (!modulesAvailable) {
            codes.add(MODULE_CATALOGUE_UNAVAILABLE);
        }
        if (resolvable && registryAvailable && modulesAvailable) {
            validateReferences(facts, registry, modules, tuples, codes);
        }
        validateClaimedOutcome(facts, codes);
        return result(facts.packageId(), codes);
    }

    private static boolean validateShape(PackageFacts facts, Set<String> codes) {
        boolean resolvable = true;
        if (!catalogueId(facts.packageId())) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
            resolvable = false;
        }
        if (!version(facts.moduleVersion())) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
            resolvable = false;
        }
        for (List<String> refs : Arrays.asList(
                facts.catalogueRecordRefs(),
                facts.dependencyRefs(),
                facts.compatibilityTupleRefs(),
                facts.uiContributionRefs())) {
            if (refs == null) {
                codes.add(CompatibilityEvaluator.INVALID_RECORD);
                resolvable = false;
            }
        }
        if (!resolvable) {
            checkProhibited(facts, codes);
            return false;
        }
        int total = 0;
        total += length(facts.packageId())
                + length(facts.moduleVersion())
                + length(facts.manifestRef())
                + length(facts.provenanceRef());
        for (List<String> refs : Arrays.asList(
                facts.catalogueRecordRefs(),
                facts.dependencyRefs(),
                facts.compatibilityTupleRefs(),
                facts.uiContributionRefs(),
                facts.claimedCodes())) {
            if (refs == null) continue;
            if (refs.size() > MAX_REFS) {
                codes.add(SIZE_LIMIT_EXCEEDED);
                continue;
            }
            for (String ref : refs) {
                if (ref == null || ref.length() > MAX_REFERENCE) {
                    codes.add(SIZE_LIMIT_EXCEEDED);
                    continue;
                }
                total += ref.length();
            }
        }
        if (total > MAX_TOTAL) {
            codes.add(SIZE_LIMIT_EXCEEDED);
        }
        for (String ref : facts.catalogueRecordRefs()) {
            if (!catalogueId(ref)) {
                codes.add(CompatibilityEvaluator.INVALID_RECORD);
                resolvable = false;
            }
        }
        for (String ref : facts.dependencyRefs()) {
            if (!dependencyRef(ref)) {
                codes.add(CompatibilityEvaluator.INVALID_RECORD);
                resolvable = false;
            }
        }
        for (String ref : facts.compatibilityTupleRefs()) {
            if (!reference(ref)) {
                codes.add(CompatibilityEvaluator.INVALID_RECORD);
                resolvable = false;
            }
        }
        for (String ref : facts.uiContributionRefs()) {
            if (!reference(ref)) {
                codes.add(CompatibilityEvaluator.INVALID_RECORD);
                resolvable = false;
            }
        }
        if (facts.manifestRef() == null || facts.manifestRef().isBlank()) {
            codes.add(MANIFEST_REF_MISSING);
        } else if (!reference(facts.manifestRef())) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
            resolvable = false;
        }
        if (facts.provenanceRef() == null || facts.provenanceRef().isBlank()) {
            codes.add(PROVENANCE_MISSING);
        } else if (!reference(facts.provenanceRef())) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
            resolvable = false;
        }
        checkProhibited(facts, codes);
        return resolvable;
    }

    private static void checkProhibited(PackageFacts facts, Set<String> codes) {
        if (prohibited(facts.packageId())
                || prohibited(facts.moduleVersion())
                || prohibited(facts.manifestRef())
                || prohibited(facts.provenanceRef())) {
            codes.add(UNSUPPORTED_PACKAGE_CONTENT);
            return;
        }
        for (List<String> refs : Arrays.asList(
                facts.catalogueRecordRefs(),
                facts.dependencyRefs(),
                facts.compatibilityTupleRefs(),
                facts.uiContributionRefs(),
                facts.claimedCodes())) {
            if (refs == null) continue;
            for (String ref : refs) {
                if (prohibited(ref)) {
                    codes.add(UNSUPPORTED_PACKAGE_CONTENT);
                    return;
                }
            }
        }
    }

    private static void validateReferences(
            PackageFacts facts,
            CapabilityRegistry registry,
            ModuleCatalogue modules,
            List<TupleFact> tuples,
            Set<String> codes) {
        Map<String, CapabilityEntry> registered = new HashMap<>();
        for (CapabilityEntry entry : registry.capabilities()) {
            registered.put(entry.catalogueId(), entry);
        }
        Set<String> duplicateIds = duplicateIds(registry);
        Set<String> moduleIds = new HashSet<>();
        for (ModuleCatalogue.Entry entry : modules.modules()) {
            moduleIds.add(entry.manifest().id());
        }
        if (!moduleIds.contains(facts.manifestRef())) {
            codes.add(MANIFEST_REF_MISSING);
        }
        for (String ref : facts.catalogueRecordRefs()) {
            if (registered.containsKey(ref)) continue;
            codes.add(duplicateIds.contains(ref) ? DependencyResolver.CAPABILITY_AMBIGUOUS : CATALOGUE_RECORD_UNKNOWN);
        }
        Set<String> referenced = new HashSet<>(facts.catalogueRecordRefs());
        for (String ref : facts.dependencyRefs()) {
            int at = ref.lastIndexOf('@');
            String id = ref.substring(0, at);
            String version = ref.substring(at + 1);
            referenced.add(id);
            CapabilityEntry entry = registered.get(id);
            if (entry != null) {
                if (!entry.contractVersion().equals(version)) {
                    codes.add(DependencyResolver.CONTRACT_INCOMPATIBLE);
                }
            } else if (duplicateIds.contains(id)) {
                codes.add(DependencyResolver.CAPABILITY_AMBIGUOUS);
            } else {
                codes.add(LifecyclePlanEvaluator.CAPABILITY_UNKNOWN);
            }
        }
        DependencyResolution resolution = new DependencyResolver().resolve(registry, modules);
        if (!resolution.available()) {
            codes.add(resolution.unavailableReason());
        } else {
            for (DependencyDiagnostic diagnostic : resolution.diagnostics()) {
                if (referenced.contains(diagnostic.capabilityId())) {
                    codes.add(diagnostic.code());
                }
            }
        }
        Set<String> contributionIds = new HashSet<>();
        for (CapabilityRegistry.UiContributionEntry entry : registry.uiContributions()) {
            contributionIds.add(entry.id());
        }
        for (String ref : facts.uiContributionRefs()) {
            if (!contributionIds.contains(ref)) {
                codes.add(UI_CONTRIBUTION_UNKNOWN);
            }
        }
        Set<String> tupleRefs = new HashSet<>();
        if (tuples != null) {
            for (TupleFact tuple : tuples) {
                if (tuple != null) {
                    tupleRefs.add(tuple.ref());
                }
            }
        }
        for (String ref : facts.compatibilityTupleRefs()) {
            if (!tupleRefs.contains(ref)) {
                codes.add(COMPATIBILITY_TUPLE_UNKNOWN);
            }
        }
    }

    private static Set<String> duplicateIds(CapabilityRegistry registry) {
        Set<String> ids = new HashSet<>();
        for (RegistrationResult result : registry.results()) {
            if (result.family() == DescriptorFamily.CATALOGUE_RECORD
                    && result.outcome() == Outcome.REJECTED
                    && result.declaredId() != null
                    && result.codes().contains(DependencyResolver.CAPABILITY_AMBIGUOUS)) {
                ids.add(result.declaredId());
            }
        }
        return ids;
    }

    private static void validateClaimedOutcome(PackageFacts facts, Set<String> codes) {
        String claimed = facts.claimedOutcome();
        List<String> claimedCodes = facts.claimedCodes();
        if (claimed != null) {
            if (!PASS.equals(claimed) && !REJECT.equals(claimed)) {
                codes.add(CompatibilityEvaluator.INVALID_RECORD);
            }
        }
        if (claimedCodes != null) {
            for (String code : claimedCodes) {
                if (code == null || !ERROR_CODE.matcher(code).matches()) {
                    codes.add(CompatibilityEvaluator.INVALID_RECORD);
                }
            }
        }
        if (claimed == null && claimedCodes != null && !claimedCodes.isEmpty()) {
            codes.add(CompatibilityEvaluator.INVALID_RECORD);
        }
        if (PASS.equals(claimed) && claimedCodes != null && !claimedCodes.isEmpty()) {
            codes.add(OUTCOME_CODE_CONFLICT);
        }
        if (REJECT.equals(claimed)) {
            if (claimedCodes == null || claimedCodes.isEmpty()) {
                codes.add(CODE_REQUIRED);
            } else {
                for (String code : claimedCodes) {
                    if (code != null) codes.add(code);
                }
            }
        }
    }

    private static PackageValidationResult result(String packageId, Set<String> codes) {
        List<String> ordered = List.copyOf(codes);
        return new PackageValidationResult(packageId, ordered.isEmpty() ? PASS : REJECT, ordered);
    }

    private static boolean catalogueId(String value) {
        if (value == null || !CATALOGUE_ID.matcher(value).matches()) return false;
        String[] segments = value.split("\\.");
        int sum = 0;
        for (int index = 1; index < segments.length; index++) sum += segments[index].length();
        return sum <= CatalogueRecordValidator.SEGMENT_BUDGET;
    }

    private static boolean version(String value) {
        return value != null && VERSION.matcher(value).matches();
    }

    private static boolean reference(String value) {
        return value != null
                && !value.isEmpty()
                && value.length() <= MAX_REFERENCE
                && REFERENCE.matcher(value).matches();
    }

    private static boolean dependencyRef(String value) {
        if (!reference(value)) return false;
        int at = value.lastIndexOf('@');
        return at > 0
                && at < value.length() - 1
                && catalogueId(value.substring(0, at))
                && version(value.substring(at + 1));
    }

    private static boolean prohibited(String value) {
        if (value == null) return false;
        String lower = value.toLowerCase(Locale.ROOT);
        for (String marker : PROHIBITED) {
            if (lower.contains(marker)) return true;
        }
        return false;
    }

    private static int length(String value) {
        return value == null ? 0 : value.length();
    }

    /**
     * Already-assembled package facts: the shape of the §9 package record plus the claim it carries.
     * Lists are immutable copies; no file, storage or build output is read.
     */
    public record PackageFacts(
            String packageId,
            String moduleVersion,
            String manifestRef,
            List<String> catalogueRecordRefs,
            List<String> dependencyRefs,
            List<String> compatibilityTupleRefs,
            List<String> uiContributionRefs,
            String provenanceRef,
            String claimedOutcome,
            List<String> claimedCodes) {

        public PackageFacts {
            catalogueRecordRefs = catalogueRecordRefs == null ? null : List.copyOf(catalogueRecordRefs);
            dependencyRefs = dependencyRefs == null ? null : List.copyOf(dependencyRefs);
            compatibilityTupleRefs = compatibilityTupleRefs == null ? null : List.copyOf(compatibilityTupleRefs);
            uiContributionRefs = uiContributionRefs == null ? null : List.copyOf(uiContributionRefs);
            claimedCodes = claimedCodes == null ? null : List.copyOf(claimedCodes);
        }
    }

    /** Validation outcome with bounded, sorted codes; {@code PASS} always has an empty code list. */
    public record PackageValidationResult(String packageId, String outcome, List<String> codes) {
        public PackageValidationResult {
            codes = List.copyOf(codes);
        }

        public boolean accepted() {
            return PASS.equals(outcome);
        }
    }
}
