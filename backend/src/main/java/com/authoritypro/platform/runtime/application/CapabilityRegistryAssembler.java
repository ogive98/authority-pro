package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.DescriptorFamily;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.Outcome;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationResult;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationState;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.UiContributionEntry;
import com.authoritypro.platform.runtime.application.CatalogueRecordException.Code;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Single writer of the capability registry. Declarations move {@code declared -> validated ->
 * registered}; a failure stops the declaration at the state it reached and is reported with bounded
 * codes. Duplicate capability or contribution ids and conflicting owners fail closed with no
 * winner, undeclared permissions are rejected, and a registered entry is never a grant.
 */
public final class CapabilityRegistryAssembler {
    private static final Pattern CONTRACT_ID = Pattern.compile("^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+$");
    private static final Pattern PERMISSION_ID = Pattern.compile("^[a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*)+$");

    public CapabilityRegistry assemble(
            Map<String, byte[]> catalogueDescriptors, ModuleCatalogue modules, JsonMapper mapper) {
        if (modules == null || !modules.available()) {
            return CapabilityRegistry.unavailable("MODULE_CATALOGUE_UNAVAILABLE");
        }
        Set<String> declaredPermissions = declaredPermissions(modules);
        Map<String, byte[]> inputs = catalogueDescriptors == null ? Map.of() : new TreeMap<>(catalogueDescriptors);
        List<RegistrationResult> results = new ArrayList<>();
        List<CatalogueCandidate> validated = new ArrayList<>();

        for (Map.Entry<String, byte[]> input : inputs.entrySet()) {
            String source = input.getKey();
            byte[] bytes = input.getValue();
            if (bytes == null) {
                results.add(rejected(
                        DescriptorFamily.CATALOGUE_RECORD,
                        source,
                        RegistrationState.DECLARED,
                        List.of(Code.INVALID_RECORD.name())));
                continue;
            }
            if (bytes.length > CatalogueRecordValidator.MAX_RECORD_BYTES) {
                results.add(rejected(
                        DescriptorFamily.CATALOGUE_RECORD,
                        source,
                        RegistrationState.DECLARED,
                        List.of(Code.RECORD_OVERSIZED.name())));
                continue;
            }
            JsonNode root;
            try {
                root = mapper.readTree(bytes);
            } catch (JacksonException malformed) {
                results.add(rejected(
                        DescriptorFamily.CATALOGUE_RECORD,
                        source,
                        RegistrationState.DECLARED,
                        List.of(Code.MALFORMED_JSON.name())));
                continue;
            }
            CatalogueRecord record;
            try {
                record = CatalogueRecordValidator.validate(root, source);
            } catch (CatalogueRecordException invalid) {
                results.add(rejected(
                        DescriptorFamily.CATALOGUE_RECORD,
                        source,
                        RegistrationState.DECLARED,
                        List.of(invalid.code().name())));
                continue;
            }
            validated.add(new CatalogueCandidate(source, ModuleCatalogueAssembler.digest(bytes), record));
        }

        Map<String, List<CatalogueCandidate>> byId = new LinkedHashMap<>();
        for (CatalogueCandidate candidate : validated) {
            byId.computeIfAbsent(candidate.record().id(), ignored -> new ArrayList<>())
                    .add(candidate);
        }
        Map<String, List<String>> conflicts = new HashMap<>();
        for (List<CatalogueCandidate> group : byId.values()) {
            if (group.size() < 2) continue;
            List<String> codes = new ArrayList<>();
            codes.add("CAPABILITY_AMBIGUOUS");
            Set<String> owners = new HashSet<>();
            for (CatalogueCandidate candidate : group)
                owners.add(candidate.record().owner());
            if (owners.size() > 1) codes.add("OWNERSHIP_CONFLICT");
            for (CatalogueCandidate candidate : group) {
                conflicts.put(candidate.source(), List.copyOf(codes));
            }
        }
        List<CapabilityEntry> capabilities = new ArrayList<>();
        for (CatalogueCandidate candidate : validated) {
            List<String> conflict = conflicts.get(candidate.source());
            if (conflict != null) {
                results.add(rejected(
                        DescriptorFamily.CATALOGUE_RECORD,
                        candidate.source(),
                        RegistrationState.VALIDATED,
                        conflict,
                        candidate.record().id()));
                continue;
            }
            CatalogueRecord record = candidate.record();
            if (!declaredPermissions.containsAll(record.requiredPermissions())) {
                results.add(rejected(
                        DescriptorFamily.CATALOGUE_RECORD,
                        candidate.source(),
                        RegistrationState.VALIDATED,
                        List.of("PERMISSION_UNDECLARED"),
                        record.id()));
                continue;
            }
            capabilities.add(new CapabilityEntry(
                    record.id(),
                    record.owner(),
                    record.version(),
                    record.contractVersion(),
                    record.componentType(),
                    record.family(),
                    record.status(),
                    record.lifecycleState(),
                    candidate.digest(),
                    record.dependency(),
                    RegistrationState.REGISTERED));
            results.add(new RegistrationResult(
                    DescriptorFamily.CATALOGUE_RECORD,
                    candidate.source(),
                    Outcome.ACCEPTED,
                    RegistrationState.REGISTERED,
                    record.id(),
                    List.of(),
                    record.id()));
        }

        List<UiCandidate> uiValidated = new ArrayList<>();
        for (ModuleCatalogue.Entry moduleEntry : modules.modules()) {
            ModuleManifest manifest = moduleEntry.manifest();
            for (ModuleManifest.UiContribution contribution : manifest.ui().contributions()) {
                String code = uiShapeCode(contribution);
                if (code != null) {
                    results.add(rejected(
                            DescriptorFamily.UI_CONTRIBUTION,
                            manifest.id(),
                            RegistrationState.DECLARED,
                            List.of(code)));
                    continue;
                }
                uiValidated.add(new UiCandidate(manifest.id(), moduleEntry.digest(), contribution));
            }
        }
        Map<String, List<Integer>> uiGroups = new LinkedHashMap<>();
        for (int index = 0; index < uiValidated.size(); index++) {
            uiGroups.computeIfAbsent(uiValidated.get(index).contribution().id(), ignored -> new ArrayList<>())
                    .add(index);
        }
        Map<Integer, List<String>> uiConflicts = new HashMap<>();
        for (List<Integer> group : uiGroups.values()) {
            if (group.size() < 2) continue;
            List<String> codes = new ArrayList<>();
            codes.add("CAPABILITY_AMBIGUOUS");
            Set<String> moduleIds = new HashSet<>();
            for (int index : group) moduleIds.add(uiValidated.get(index).moduleId());
            if (moduleIds.size() > 1) codes.add("OWNERSHIP_CONFLICT");
            for (int index : group) uiConflicts.put(index, List.copyOf(codes));
        }
        List<UiContributionEntry> uiContributions = new ArrayList<>();
        for (int index = 0; index < uiValidated.size(); index++) {
            UiCandidate candidate = uiValidated.get(index);
            List<String> conflict = uiConflicts.get(index);
            if (conflict != null) {
                results.add(rejected(
                        DescriptorFamily.UI_CONTRIBUTION, candidate.moduleId(), RegistrationState.VALIDATED, conflict));
                continue;
            }
            ModuleManifest.UiContribution contribution = candidate.contribution();
            if (!declaredPermissions.contains(contribution.permission())) {
                results.add(rejected(
                        DescriptorFamily.UI_CONTRIBUTION,
                        candidate.moduleId(),
                        RegistrationState.VALIDATED,
                        List.of("PERMISSION_UNDECLARED")));
                continue;
            }
            uiContributions.add(new UiContributionEntry(
                    contribution.id(),
                    contribution.kind(),
                    contribution.routeKey(),
                    contribution.permission(),
                    candidate.moduleId(),
                    candidate.digest()));
            results.add(new RegistrationResult(
                    DescriptorFamily.UI_CONTRIBUTION,
                    candidate.moduleId(),
                    Outcome.ACCEPTED,
                    RegistrationState.REGISTERED,
                    contribution.id(),
                    List.of(),
                    null));
        }

        capabilities.sort(Comparator.comparing(CapabilityEntry::catalogueId));
        uiContributions.sort(
                Comparator.comparing(UiContributionEntry::id).thenComparing(UiContributionEntry::moduleId));
        results.sort(Comparator.comparingInt(
                        (RegistrationResult result) -> result.family().ordinal())
                .thenComparing(RegistrationResult::source)
                .thenComparing(result -> result.entryRef() == null ? "" : result.entryRef()));
        return new CapabilityRegistry(capabilities, uiContributions, results, null);
    }

    private static String uiShapeCode(ModuleManifest.UiContribution contribution) {
        if (contribution == null) return Code.INVALID_RECORD.name();
        if (!"navigation".equals(contribution.kind())) return Code.INVALID_ENUM.name();
        if (!contractId(contribution.id())) return Code.INVALID_IDENTIFIER.name();
        if (!contractId(contribution.routeKey())) return Code.INVALID_IDENTIFIER.name();
        if (!permissionId(contribution.permission())) return Code.INVALID_PERMISSION_ID.name();
        return null;
    }

    private static boolean contractId(String value) {
        return value != null
                && value.length() >= 3
                && value.length() <= 128
                && CONTRACT_ID.matcher(value).matches();
    }

    private static boolean permissionId(String value) {
        return value != null
                && value.length() >= 3
                && value.length() <= 128
                && PERMISSION_ID.matcher(value).matches();
    }

    private static Set<String> declaredPermissions(ModuleCatalogue modules) {
        Set<String> permissions = new HashSet<>();
        for (ModuleCatalogue.Entry entry : modules.modules()) {
            for (ModuleManifest.Permission permission : entry.manifest().permissions()) {
                permissions.add(permission.id());
            }
        }
        return Set.copyOf(permissions);
    }

    private static RegistrationResult rejected(
            DescriptorFamily family, String source, RegistrationState state, List<String> codes) {
        return rejected(family, source, state, codes, null);
    }

    private static RegistrationResult rejected(
            DescriptorFamily family, String source, RegistrationState state, List<String> codes, String declaredId) {
        return new RegistrationResult(family, source, Outcome.REJECTED, state, null, codes, declaredId);
    }

    private record CatalogueCandidate(String source, String digest, CatalogueRecord record) {}

    private record UiCandidate(String moduleId, String digest, ModuleManifest.UiContribution contribution) {}
}
