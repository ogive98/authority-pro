package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CatalogueRecord.DependencyFacts;
import com.authoritypro.platform.runtime.application.CatalogueRecord.DependencyRef;
import com.authoritypro.platform.runtime.application.DependencyResolver;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyDiagnostic;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyResolution;
import com.authoritypro.platform.runtime.application.DependencyResolver.OptionalDependency;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ModuleCatalogueAssembler;
import com.authoritypro.platform.runtime.application.ModuleManifest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

class DependencyResolverTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final CapabilityRegistryAssembler ASSEMBLER = new CapabilityRegistryAssembler();
    private static final DependencyResolver RESOLVER = new DependencyResolver();

    private static final String RECORD =
            """
            {
              "catalogueVersion": "0.1.0",
              "id": "authority.f01.platform.runtime.lifecycle-read",
              "technicalName": "lifecycleRead",
              "displayName": "Lifecycle read",
              "description": "Illustrative read-only declaration of a lifecycle state query; inert example, no implementation.",
              "publisher": "AUTHORITY Architecture",
              "owner": "Runtime",
              "domain": "runtime",
              "componentType": "Capability",
              "family": "F01",
              "version": "0.1.0",
              "contractVersion": "0.1.0",
              "status": "DOCUMENTÉ",
              "lifecycleState": "Draft",
              "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
              "extensions": {}
            }
            """;

    private static final String ALPHA = "authority.f01.platform.runtime.alpha";
    private static final String BETA = "authority.f01.platform.runtime.beta";

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }

    private static Map<String, byte[]> descriptors(String... namesAndJson) {
        Map<String, byte[]> map = new LinkedHashMap<>();
        for (int index = 0; index < namesAndJson.length; index += 2) {
            map.put(namesAndJson[index], bytes(namesAndJson[index + 1]));
        }
        return map;
    }

    private static String record(String id, String contractVersion, String extensions) {
        return RECORD.replace("authority.f01.platform.runtime.lifecycle-read", id)
                .replace("\"contractVersion\": \"0.1.0\"", "\"contractVersion\": \"" + contractVersion + "\"")
                .replace("\"extensions\": {}", "\"extensions\": " + extensions);
    }

    private static String record(String id, String contractVersion, String dependencyJson, String owner) {
        return record(id, contractVersion, dependencyJson)
                .replace("\"owner\": \"Runtime\"", "\"owner\": \"" + owner + "\"");
    }

    private static String dependency(String body) {
        return "{\"dependency\": " + body + "}";
    }

    private static String ref(String id, String version) {
        return "{\"id\": \"" + id + "\", \"version\": \"" + version + "\"}";
    }

    private static ModuleCatalogue modules(String... idsAndVersions) {
        List<ModuleManifest> manifests = new ArrayList<>();
        for (int index = 0; index < idsAndVersions.length; index += 2) {
            manifests.add(manifest(idsAndVersions[index], idsAndVersions[index + 1]));
        }
        return modules(manifests.toArray(ModuleManifest[]::new));
    }

    private static ModuleCatalogue modules(ModuleManifest... manifests) {
        List<ModuleCatalogue.Entry> entries = new ArrayList<>();
        for (ModuleManifest manifest : manifests) {
            entries.add(new ModuleCatalogue.Entry(
                    manifest, ModuleCatalogueAssembler.digest(bytes("module:" + manifest.id()))));
        }
        return new ModuleCatalogue(entries, null);
    }

    private static ModuleManifest manifest(String id, String version) {
        return new ModuleManifest(
                "0.1.0",
                id,
                version,
                "platform-module",
                "first-party",
                "compiled-first-party",
                List.of(),
                new ModuleManifest.Capabilities(List.of(), List.of()),
                List.of(),
                new ModuleManifest.DataOwnership(List.of()),
                new ModuleManifest.Ui(List.of()));
    }

    private static CapabilityRegistry registry(Map<String, byte[]> descriptors) {
        return ASSEMBLER.assemble(descriptors, modules("runtime", "0.1.0"), MAPPER);
    }

    @Test
    void resolvesExactDependenciesProvidersBeforeDependentsDeterministically() {
        String gamma = "authority.f01.platform.runtime.gamma";
        String alphaRecord = record(
                ALPHA,
                "0.1.0",
                dependency("{\"requiredCapabilities\": [" + ref(BETA, "0.1.0")
                        + "], \"resolutionPolicy\": \"exact-only\"}"));
        String betaRecord =
                record(BETA, "0.1.0", dependency("{\"requiredCapabilities\": [" + ref(gamma, "0.1.0") + "]}"));
        String gammaRecord = record(gamma, "0.1.0", "{}");
        Map<String, byte[]> forward = descriptors(
                "alpha.json", alphaRecord,
                "beta.json", betaRecord,
                "gamma.json", gammaRecord);
        DependencyResolution first = RESOLVER.resolve(registry(forward), modules("runtime", "0.1.0"));
        assertTrue(first.available());
        assertTrue(first.diagnostics().isEmpty());
        assertTrue(first.degradedOptional().isEmpty());
        assertEquals(List.of(gamma, BETA, ALPHA), first.order());

        Map<String, byte[]> reordered = descriptors(
                "gamma.json", gammaRecord,
                "alpha.json", alphaRecord,
                "beta.json", betaRecord);
        assertEquals(first, RESOLVER.resolve(registry(reordered), modules("runtime", "0.1.0")));
    }

    @Test
    void reportsContractMismatchMissingRequiredAndAmbiguousProviderWithNoWinner() {
        String delta = "authority.f01.platform.runtime.delta";
        String echo = "authority.f01.platform.runtime.echo";
        String foxtrot = "authority.f01.platform.runtime.foxtrot";
        String golf = "authority.f01.platform.runtime.golf";
        Map<String, byte[]> input = descriptors(
                "alpha.json",
                        record(ALPHA, "0.1.0", dependency("{\"requiredCapabilities\": [" + ref(BETA, "0.2.0") + "]}")),
                "beta.json", record(BETA, "0.1.0", "{}"),
                "charlie.json",
                        record(
                                "authority.f01.platform.runtime.charlie",
                                "0.1.0",
                                dependency("{\"requiredCapabilities\": [" + ref(delta, "0.1.0") + "]}")),
                "echo.json",
                        record(
                                echo,
                                "0.1.0",
                                dependency("{\"requiredCapabilities\": [" + ref(foxtrot, "0.1.0") + "]}")),
                "foxtrot-sales.json", record(foxtrot, "0.1.0", "{}", "Sales"),
                "foxtrot-finance.json", record(foxtrot, "0.1.0", "{}", "Finance"),
                "golf.json",
                        record(golf, "0.1.0", dependency("{\"requiredCapabilities\": [" + ref(ALPHA, "0.1.0") + "]}")));
        CapabilityRegistry assembled = registry(input);
        DependencyResolution resolution = RESOLVER.resolve(assembled, modules("runtime", "0.1.0"));
        assertTrue(resolution.available());
        List<DependencyDiagnostic> expected = List.of(
                new DependencyDiagnostic(ALPHA, "CONTRACT_INCOMPATIBLE", BETA + "@0.2.0"),
                new DependencyDiagnostic(
                        "authority.f01.platform.runtime.charlie", "DEPENDENCY_UNSATISFIED", delta + "@0.1.0"),
                new DependencyDiagnostic(echo, "CAPABILITY_AMBIGUOUS", foxtrot),
                new DependencyDiagnostic(echo, "OWNERSHIP_CONFLICT", foxtrot),
                new DependencyDiagnostic(golf, "DEPENDENCY_UNSATISFIED", ALPHA));
        assertEquals(expected, resolution.diagnostics());
        assertTrue(resolution.order().contains(BETA));
        assertFalse(resolution.order().contains(ALPHA));
        assertFalse(resolution.order().contains("authority.f01.platform.runtime.charlie"));
        assertFalse(resolution.order().contains(echo));
        assertFalse(resolution.order().contains(golf));
        assertFalse(resolution.order().contains(foxtrot));
    }

    @Test
    void treatsMissingOptionalAsDegradedAndMisversionedOptionalAsContractConflict() {
        String charlie = "authority.f01.platform.runtime.charlie";
        String delta = "authority.f01.platform.runtime.delta";
        Map<String, byte[]> degradedInput = descriptors(
                "alpha.json",
                record(ALPHA, "0.1.0", dependency("{\"optionalCapabilities\": [" + ref(BETA, "0.1.0") + "]}")));
        DependencyResolution degraded = RESOLVER.resolve(registry(degradedInput), modules("runtime", "0.1.0"));
        assertTrue(degraded.diagnostics().isEmpty());
        assertEquals(List.of(new OptionalDependency(ALPHA, BETA, "0.1.0")), degraded.degradedOptional());
        assertEquals(List.of(ALPHA), degraded.order());

        Map<String, byte[]> conflictInput = descriptors(
                "alpha.json",
                        record(ALPHA, "0.1.0", dependency("{\"optionalCapabilities\": [" + ref(BETA, "0.1.0") + "]}")),
                "beta.json", record(BETA, "0.1.2", "{}"));
        DependencyResolution conflict = RESOLVER.resolve(registry(conflictInput), modules("runtime", "0.1.0"));
        assertEquals(
                List.of(new DependencyDiagnostic(ALPHA, "CONTRACT_INCOMPATIBLE", BETA + "@0.1.0")),
                conflict.diagnostics());
        assertTrue(conflict.degradedOptional().isEmpty());
        assertEquals(List.of(BETA), conflict.order());

        Map<String, byte[]> orderedInput = descriptors(
                "charlie.json",
                        record(
                                charlie,
                                "0.1.0",
                                dependency("{\"optionalCapabilities\": [" + ref(BETA, "0.1.0") + "]}")),
                "beta.json", record(BETA, "0.1.0", "{}"),
                "delta.json", record(delta, "0.1.0", "{}"));
        DependencyResolution ordered = RESOLVER.resolve(registry(orderedInput), modules("runtime", "0.1.0"));
        assertTrue(ordered.diagnostics().isEmpty());
        assertTrue(ordered.degradedOptional().isEmpty());
        assertEquals(List.of(BETA, charlie, delta), ordered.order());
    }

    @Test
    void reportsDeclaredIncompatibilitiesOnlyWhenBothSidesMatchAtDeclaredVersions() {
        Map<String, byte[]> input = descriptors(
                "alpha.json",
                        record(
                                ALPHA,
                                "0.1.0",
                                dependency("{\"incompatibilities\": ["
                                        + ref(BETA, "0.1.0") + ", "
                                        + ref("authority.f01.platform.runtime.absent", "0.1.0")
                                        + "]}")),
                "beta.json", record(BETA, "0.1.0", "{}"));
        DependencyResolution resolution = RESOLVER.resolve(registry(input), modules("runtime", "0.1.0"));
        assertEquals(
                List.of(new DependencyDiagnostic(ALPHA, "CONTRACT_INCOMPATIBLE", BETA + "@0.1.0")),
                resolution.diagnostics());
        assertFalse(resolution.order().contains(ALPHA));
        assertTrue(resolution.order().contains(BETA));

        Map<String, byte[]> nonMatching = descriptors(
                "alpha.json",
                        record(ALPHA, "0.1.0", dependency("{\"incompatibilities\": [" + ref(BETA, "0.9.0") + "]}")),
                "beta.json", record(BETA, "0.1.0", "{}"));
        DependencyResolution tolerated = RESOLVER.resolve(registry(nonMatching), modules("runtime", "0.1.0"));
        assertTrue(tolerated.diagnostics().isEmpty());
        assertTrue(tolerated.order().contains(ALPHA));
    }

    @Test
    void checksRequiredModulesAgainstCompiledModuleCatalogue() {
        String charlie = "authority.f01.platform.runtime.charlie";
        String delta = "authority.f01.platform.runtime.delta";
        Map<String, byte[]> input = descriptors(
                "alpha.json",
                        record(ALPHA, "0.1.0", dependency("{\"requiredModules\": [" + ref("runtime", "0.1.0") + "]}")),
                "charlie.json",
                        record(
                                charlie,
                                "0.1.0",
                                dependency("{\"requiredModules\": [" + ref("runtime", "0.2.0") + "]}")),
                "delta.json",
                        record(delta, "0.1.0", dependency("{\"requiredModules\": [" + ref("ledger", "0.1.0") + "]}")));
        DependencyResolution resolution = RESOLVER.resolve(registry(input), modules("runtime", "0.1.0"));
        assertEquals(
                List.of(
                        new DependencyDiagnostic(charlie, "CONTRACT_INCOMPATIBLE", "runtime@0.2.0"),
                        new DependencyDiagnostic(delta, "DEPENDENCY_UNSATISFIED", "ledger@0.1.0")),
                resolution.diagnostics());
        assertEquals(List.of(ALPHA), resolution.order());
    }

    @Test
    void reportsPlatformVersionsUnresolvedAndCarriesConstraintsWithoutSolver() {
        Map<String, byte[]> input = descriptors(
                "alpha.json",
                record(
                        ALPHA,
                        "0.1.0",
                        dependency("{\"platformVersions\": [" + ref("platform", "1.0.0") + "], "
                                + "\"constraints\": [\"no downgrade without owner approval\", \"evidence first\"], "
                                + "\"resolutionPolicy\": \"exact-only\"}")));
        CapabilityRegistry assembled = registry(input);
        DependencyResolution resolution = RESOLVER.resolve(assembled, modules("runtime", "0.1.0"));
        assertEquals(
                List.of(new DependencyDiagnostic(ALPHA, "DEPENDENCY_UNSATISFIED", "platform@1.0.0")),
                resolution.diagnostics());
        assertTrue(resolution.order().isEmpty());
        DependencyFacts facts = assembled.capabilities().getFirst().dependency();
        assertEquals(List.of("no downgrade without owner approval", "evidence first"), facts.constraints());
        assertEquals("exact-only", facts.resolutionPolicy());
        assertEquals(1, facts.platformVersions().size());
    }

    @Test
    void reportsCyclesOnceBlocksDependentsAndOrdersUnaffectedEntries() {
        String echo = "authority.f01.platform.runtime.echo";
        String foxtrot = "authority.f01.platform.runtime.foxtrot";
        Map<String, byte[]> input = descriptors(
                "alpha.json",
                        record(ALPHA, "0.1.0", dependency("{\"requiredCapabilities\": [" + ref(BETA, "0.1.0") + "]}")),
                "beta.json",
                        record(BETA, "0.1.0", dependency("{\"requiredCapabilities\": [" + ref(ALPHA, "0.1.0") + "]}")),
                "echo.json",
                        record(echo, "0.1.0", dependency("{\"requiredCapabilities\": [" + ref(ALPHA, "0.1.0") + "]}")),
                "foxtrot.json",
                        record(
                                foxtrot,
                                "0.1.0",
                                dependency("{\"requiredCapabilities\": [" + ref(echo, "0.1.0") + "]}")));
        DependencyResolution resolution = RESOLVER.resolve(registry(input), modules("runtime", "0.1.0"));
        assertEquals(
                List.of(
                        new DependencyDiagnostic(ALPHA, "DEPENDENCY_CYCLE", ALPHA),
                        new DependencyDiagnostic(BETA, "DEPENDENCY_CYCLE", BETA),
                        new DependencyDiagnostic(echo, "DEPENDENCY_CYCLE", ALPHA),
                        new DependencyDiagnostic(foxtrot, "DEPENDENCY_CYCLE", echo)),
                resolution.diagnostics());
        assertTrue(resolution.order().isEmpty());
    }

    @Test
    void failsClosedWhenRegistryOrModuleCatalogueIsUnavailableAndHandlesEmptyHealthyInput() {
        CapabilityRegistry unavailableRegistry =
                ASSEMBLER.assemble(Map.of(), ModuleCatalogue.unavailable("OVERSIZED"), MAPPER);
        DependencyResolution fromUnavailableRegistry =
                RESOLVER.resolve(unavailableRegistry, modules("runtime", "0.1.0"));
        assertFalse(fromUnavailableRegistry.available());
        assertEquals("MODULE_CATALOGUE_UNAVAILABLE", fromUnavailableRegistry.unavailableReason());
        assertTrue(fromUnavailableRegistry.order().isEmpty());
        assertTrue(fromUnavailableRegistry.diagnostics().isEmpty());
        assertFalse(RESOLVER.resolve(null, modules("runtime", "0.1.0")).available());

        CapabilityRegistry healthy = registry(Map.of());
        DependencyResolution unavailableModules = RESOLVER.resolve(healthy, ModuleCatalogue.unavailable("OVERSIZED"));
        assertFalse(unavailableModules.available());
        assertEquals("MODULE_CATALOGUE_UNAVAILABLE", unavailableModules.unavailableReason());
        assertFalse(RESOLVER.resolve(healthy, null).available());

        DependencyResolution empty = RESOLVER.resolve(healthy, modules("runtime", "0.1.0"));
        assertTrue(empty.available());
        assertTrue(empty.order().isEmpty());
        assertTrue(empty.diagnostics().isEmpty());
        assertTrue(empty.degradedOptional().isEmpty());
    }

    private static CapabilityRegistry handBuilt(Map<String, List<String>> required) {
        List<CapabilityRegistry.CapabilityEntry> entries = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : required.entrySet()) {
            List<DependencyRef> refs = new ArrayList<>();
            for (String target : entry.getValue()) {
                refs.add(new DependencyRef(target, "0.1.0"));
            }
            DependencyFacts facts =
                    new DependencyFacts(refs, List.of(), List.of(), List.of(), List.of(), List.of(), "exact-only");
            entries.add(new CapabilityRegistry.CapabilityEntry(
                    entry.getKey(),
                    "Runtime",
                    "0.1.0",
                    "0.1.0",
                    "Capability",
                    "F01",
                    "DOCUMENTÉ",
                    "Draft",
                    "sha256:" + "0".repeat(64),
                    facts,
                    CapabilityRegistry.RegistrationState.REGISTERED));
        }
        return new CapabilityRegistry(entries, List.of(), List.of(), null);
    }

    @Test
    void reportsASelfDependencyAsACycle() {
        DependencyResolution resolution =
                RESOLVER.resolve(handBuilt(Map.of(ALPHA, List.of(ALPHA))), modules("runtime", "0.1.0"));
        assertTrue(resolution.available());
        assertEquals(List.of(new DependencyDiagnostic(ALPHA, "DEPENDENCY_CYCLE", ALPHA)), resolution.diagnostics());
        assertTrue(resolution.order().isEmpty());
    }

    @Test
    void resolvesADeepDependencyChainWithoutExhaustingTheStack() {
        int length = 20000;
        Map<String, List<String>> required = new LinkedHashMap<>();
        for (int index = 0; index < length; index++) {
            String id = String.format("authority.f01.platform.runtime.chain-%05d", index);
            String next = String.format("authority.f01.platform.runtime.chain-%05d", index + 1);
            required.put(id, index + 1 < length ? List.of(next) : List.of());
        }
        DependencyResolution resolution = RESOLVER.resolve(handBuilt(required), modules("runtime", "0.1.0"));
        assertTrue(resolution.available());
        assertTrue(resolution.diagnostics().isEmpty());
        assertEquals(length, resolution.order().size());
        assertEquals(
                "authority.f01.platform.runtime.chain-19999", resolution.order().getFirst());
    }
}
