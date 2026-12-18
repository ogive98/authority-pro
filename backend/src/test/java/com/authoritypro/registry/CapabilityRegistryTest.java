package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.DescriptorFamily;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.Outcome;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationResult;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.RegistrationState;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.UiContributionEntry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.CatalogueRecordValidator;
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

class CapabilityRegistryTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final CapabilityRegistryAssembler ASSEMBLER = new CapabilityRegistryAssembler();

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

    private static ModuleCatalogue modules(ModuleManifest... manifests) {
        List<ModuleCatalogue.Entry> entries = new ArrayList<>();
        for (ModuleManifest manifest : manifests) {
            entries.add(new ModuleCatalogue.Entry(
                    manifest, ModuleCatalogueAssembler.digest(bytes("module:" + manifest.id()))));
        }
        return new ModuleCatalogue(entries, null);
    }

    private static ModuleManifest manifest(
            String id, List<ModuleManifest.Permission> permissions, List<ModuleManifest.UiContribution> ui) {
        return new ModuleManifest(
                "0.1.0",
                id,
                "0.1.0",
                "platform-module",
                "first-party",
                "compiled-first-party",
                List.of(),
                new ModuleManifest.Capabilities(List.of(), List.of()),
                permissions,
                new ModuleManifest.DataOwnership(List.of()),
                new ModuleManifest.Ui(ui));
    }

    private static ModuleManifest runtimeModule() {
        return manifest("runtime", List.of(), List.of());
    }

    private static String record(String id, String owner) {
        return RECORD.replace("authority.f01.platform.runtime.lifecycle-read", id)
                .replace("\"owner\": \"Runtime\"", "\"owner\": \"" + owner + "\"");
    }

    private static String recordWithPermission(String id, String owner, String permission) {
        return record(id, owner)
                .replace(
                        "\"extensions\": {}",
                        "\"extensions\": {\"security\": {\"requiredPermissions\": [\"" + permission + "\"]}}");
    }

    private static RegistrationResult result(CapabilityRegistry registry, String source) {
        return registry.results().stream()
                .filter(result ->
                        source.equals(result.source()) && result.family() == DescriptorFamily.CATALOGUE_RECORD)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void registersValidCatalogueRecordThroughDeclaredValidatedRegistered() {
        CapabilityRegistry registry =
                ASSEMBLER.assemble(descriptors("lifecycle-read.json", RECORD), modules(runtimeModule()), MAPPER);
        assertTrue(registry.available());
        assertEquals(1, registry.capabilities().size());
        CapabilityEntry entry = registry.capabilities().getFirst();
        assertEquals("authority.f01.platform.runtime.lifecycle-read", entry.catalogueId());
        assertEquals("Runtime", entry.owner());
        assertEquals("0.1.0", entry.version());
        assertEquals("0.1.0", entry.contractVersion());
        assertEquals("Capability", entry.componentType());
        assertEquals("F01", entry.family());
        assertEquals("DOCUMENTÉ", entry.status());
        assertEquals("Draft", entry.lifecycleState());
        assertEquals(RegistrationState.REGISTERED, entry.state());
        assertEquals(ModuleCatalogueAssembler.digest(bytes(RECORD)), entry.digest());
        assertEquals(1, registry.results().size());
        RegistrationResult result = registry.results().getFirst();
        assertEquals(DescriptorFamily.CATALOGUE_RECORD, result.family());
        assertEquals("lifecycle-read.json", result.source());
        assertEquals(Outcome.ACCEPTED, result.outcome());
        assertEquals(RegistrationState.REGISTERED, result.state());
        assertEquals("authority.f01.platform.runtime.lifecycle-read", result.entryRef());
        assertTrue(result.codes().isEmpty());
        assertTrue(registry.uiContributions().isEmpty());
    }

    @Test
    void emptyDeclarationsYieldHealthyEmptyRegistry() {
        CapabilityRegistry registry = ASSEMBLER.assemble(Map.of(), modules(runtimeModule()), MAPPER);
        assertTrue(registry.available());
        assertTrue(registry.capabilities().isEmpty());
        assertTrue(registry.uiContributions().isEmpty());
        assertTrue(registry.results().isEmpty());
        assertTrue(ASSEMBLER.assemble(null, modules(runtimeModule()), MAPPER).available());
    }

    @Test
    void unavailableModuleCatalogueMakesRegistryUnavailable() {
        CapabilityRegistry registry = ASSEMBLER.assemble(
                descriptors("lifecycle-read.json", RECORD), ModuleCatalogue.unavailable("OVERSIZED"), MAPPER);
        assertFalse(registry.available());
        assertEquals("MODULE_CATALOGUE_UNAVAILABLE", registry.unavailableReason());
        assertTrue(registry.capabilities().isEmpty());
        assertTrue(registry.uiContributions().isEmpty());
        assertTrue(registry.results().isEmpty());
    }

    @Test
    void rejectsInvalidRecordAtDeclaredAndKeepsValidOnes() {
        String invalid =
                RECORD.replace("\"domain\": \"runtime\",", "\"domain\": \"runtime\", \"customProperties\": {},");
        CapabilityRegistry registry = ASSEMBLER.assemble(
                descriptors("bad.json", invalid, "good.json", RECORD), modules(runtimeModule()), MAPPER);
        assertTrue(registry.available());
        assertEquals(1, registry.capabilities().size());
        assertEquals(
                "authority.f01.platform.runtime.lifecycle-read",
                registry.capabilities().getFirst().catalogueId());
        RegistrationResult rejected = result(registry, "bad.json");
        assertEquals(Outcome.REJECTED, rejected.outcome());
        assertEquals(RegistrationState.DECLARED, rejected.state());
        assertEquals(List.of("UNKNOWN_FIELD"), rejected.codes());
        assertNull(rejected.entryRef());
        assertTrue(result(registry, "good.json").accepted());
    }

    @Test
    void duplicateCapabilityIdsRejectEveryDeclarationWithoutWinner() {
        String id = "authority.f02.sales.orders.confirm";
        String first = record(id, "Sales");
        String second = record(id, "Sales").replace("\"version\": \"0.1.0\"", "\"version\": \"0.2.0\"");
        CapabilityRegistry registry = ASSEMBLER.assemble(
                descriptors("first.json", first, "second.json", second), modules(runtimeModule()), MAPPER);
        assertTrue(registry.capabilities().isEmpty());
        for (RegistrationResult result : registry.results()) {
            assertEquals(Outcome.REJECTED, result.outcome());
            assertEquals(RegistrationState.VALIDATED, result.state());
            assertEquals(List.of("CAPABILITY_AMBIGUOUS"), result.codes());
            assertNull(result.entryRef());
        }
        assertEquals(2, registry.results().size());
    }

    @Test
    void conflictingOwnersReportOwnershipConflictWithoutWinner() {
        String id = "authority.f02.sales.orders.confirm";
        CapabilityRegistry registry = ASSEMBLER.assemble(
                descriptors("sales.json", record(id, "Sales"), "finance.json", record(id, "Finance")),
                modules(runtimeModule()),
                MAPPER);
        assertTrue(registry.capabilities().isEmpty());
        assertEquals(2, registry.results().size());
        for (RegistrationResult result : registry.results()) {
            assertEquals(Outcome.REJECTED, result.outcome());
            assertEquals(RegistrationState.VALIDATED, result.state());
            assertEquals(List.of("CAPABILITY_AMBIGUOUS", "OWNERSHIP_CONFLICT"), result.codes());
            assertNull(result.entryRef());
        }
    }

    @Test
    void rejectsUndeclaredPermissionAndRegistersDeclaredOnes() {
        String id = "authority.f02.sales.orders.confirm";
        String declared = recordWithPermission(id, "Sales", "sales.order.confirm");
        CapabilityRegistry missing =
                ASSEMBLER.assemble(descriptors("confirm.json", declared), modules(runtimeModule()), MAPPER);
        assertTrue(missing.capabilities().isEmpty());
        RegistrationResult rejected = result(missing, "confirm.json");
        assertEquals(Outcome.REJECTED, rejected.outcome());
        assertEquals(RegistrationState.VALIDATED, rejected.state());
        assertEquals(List.of("PERMISSION_UNDECLARED"), rejected.codes());

        ModuleManifest access =
                manifest("access", List.of(new ModuleManifest.Permission("sales.order.confirm", "company")), List.of());
        CapabilityRegistry complete =
                ASSEMBLER.assemble(descriptors("confirm.json", declared), modules(runtimeModule(), access), MAPPER);
        assertEquals(1, complete.capabilities().size());
        assertEquals(id, complete.capabilities().getFirst().catalogueId());
        assertTrue(result(complete, "confirm.json").accepted());
    }

    @Test
    void rejectsMalformedOversizedNonObjectAndMissingRecords() {
        Map<String, byte[]> input = new LinkedHashMap<>();
        input.put("malformed.json", bytes("{\"catalogueVersion\":"));
        input.put("oversized.json", bytes(" ".repeat(CatalogueRecordValidator.MAX_RECORD_BYTES + 1)));
        input.put("not-object.json", bytes("[]"));
        input.put("missing.json", null);
        CapabilityRegistry registry = ASSEMBLER.assemble(input, modules(runtimeModule()), MAPPER);
        assertTrue(registry.capabilities().isEmpty());
        assertEquals(
                List.of("MALFORMED_JSON"), result(registry, "malformed.json").codes());
        assertEquals(
                List.of("RECORD_OVERSIZED"), result(registry, "oversized.json").codes());
        assertEquals(
                List.of("INVALID_RECORD"), result(registry, "not-object.json").codes());
        assertEquals(List.of("INVALID_RECORD"), result(registry, "missing.json").codes());
        for (RegistrationResult result : registry.results()) {
            assertEquals(Outcome.REJECTED, result.outcome());
            assertEquals(RegistrationState.DECLARED, result.state());
            assertNull(result.entryRef());
        }
    }

    @Test
    void registersUiContributionsFromTheCompiledModuleCatalogue() {
        ModuleManifest runtime = manifest(
                "runtime",
                List.of(new ModuleManifest.Permission("platform.inventory.read", "control-plane")),
                List.of(new ModuleManifest.UiContribution(
                        "platform.inventory", "navigation", "platform.inventory", "platform.inventory.read")));
        ModuleCatalogue modules = modules(runtime);
        CapabilityRegistry registry = ASSEMBLER.assemble(Map.of(), modules, MAPPER);
        assertTrue(registry.available());
        assertTrue(registry.capabilities().isEmpty());
        assertEquals(1, registry.uiContributions().size());
        UiContributionEntry entry = registry.uiContributions().getFirst();
        assertEquals("platform.inventory", entry.id());
        assertEquals("navigation", entry.kind());
        assertEquals("platform.inventory", entry.routeKey());
        assertEquals("platform.inventory.read", entry.permission());
        assertEquals("runtime", entry.moduleId());
        assertEquals(modules.modules().getFirst().digest(), entry.digest());
        RegistrationResult result = registry.results().getFirst();
        assertEquals(DescriptorFamily.UI_CONTRIBUTION, result.family());
        assertEquals("runtime", result.source());
        assertEquals(Outcome.ACCEPTED, result.outcome());
        assertEquals(RegistrationState.REGISTERED, result.state());
        assertEquals("platform.inventory", result.entryRef());
        assertTrue(result.codes().isEmpty());
    }

    @Test
    void duplicateUiContributionsRejectEveryDeclarationWithoutWinner() {
        List<ModuleManifest.Permission> permissions =
                List.of(new ModuleManifest.Permission("platform.inventory.read", "control-plane"));
        ModuleManifest.UiContribution contribution = new ModuleManifest.UiContribution(
                "platform.inventory", "navigation", "platform.inventory", "platform.inventory.read");
        CapabilityRegistry acrossModules = ASSEMBLER.assemble(
                Map.of(),
                modules(
                        manifest("runtime", permissions, List.of(contribution)),
                        manifest("identity", permissions, List.of(contribution))),
                MAPPER);
        assertTrue(acrossModules.uiContributions().isEmpty());
        assertEquals(2, acrossModules.results().size());
        for (RegistrationResult result : acrossModules.results()) {
            assertEquals(Outcome.REJECTED, result.outcome());
            assertEquals(RegistrationState.VALIDATED, result.state());
            assertEquals(List.of("CAPABILITY_AMBIGUOUS", "OWNERSHIP_CONFLICT"), result.codes());
            assertNull(result.entryRef());
        }
        CapabilityRegistry withinModule = ASSEMBLER.assemble(
                Map.of(), modules(manifest("runtime", permissions, List.of(contribution, contribution))), MAPPER);
        assertTrue(withinModule.uiContributions().isEmpty());
        assertEquals(2, withinModule.results().size());
        for (RegistrationResult result : withinModule.results()) {
            assertEquals(RegistrationState.VALIDATED, result.state());
            assertEquals(List.of("CAPABILITY_AMBIGUOUS"), result.codes());
        }
    }

    @Test
    void rejectsUiUndeclaredPermissionAndInvalidShapes() {
        ModuleManifest undeclared = manifest(
                "runtime",
                List.of(),
                List.of(new ModuleManifest.UiContribution(
                        "platform.inventory", "navigation", "platform.inventory", "platform.inventory.read")));
        CapabilityRegistry registry = ASSEMBLER.assemble(Map.of(), modules(undeclared), MAPPER);
        assertTrue(registry.uiContributions().isEmpty());
        RegistrationResult result = registry.results().getFirst();
        assertEquals(Outcome.REJECTED, result.outcome());
        assertEquals(RegistrationState.VALIDATED, result.state());
        assertEquals(List.of("PERMISSION_UNDECLARED"), result.codes());

        ModuleManifest malformed = manifest(
                "runtime",
                List.of(new ModuleManifest.Permission("platform.inventory.read", "control-plane")),
                List.of(
                        new ModuleManifest.UiContribution(
                                "platform.inventory.action", "action", "platform.inventory", "platform.inventory.read"),
                        new ModuleManifest.UiContribution(
                                "platform.inventory.route", "navigation", "../evil", "platform.inventory.read"),
                        new ModuleManifest.UiContribution(
                                "x", "navigation", "platform.inventory", "platform.inventory.read"),
                        new ModuleManifest.UiContribution(
                                "platform.inventory.permission", "navigation", "platform.inventory", "bad")));
        CapabilityRegistry shapes = ASSEMBLER.assemble(Map.of(), modules(malformed), MAPPER);
        assertTrue(shapes.uiContributions().isEmpty());
        assertEquals(4, shapes.results().size());
        List<List<String>> codes =
                shapes.results().stream().map(RegistrationResult::codes).toList();
        assertEquals(
                List.of(
                        List.of("INVALID_ENUM"),
                        List.of("INVALID_IDENTIFIER"),
                        List.of("INVALID_IDENTIFIER"),
                        List.of("INVALID_PERMISSION_ID")),
                codes);
        for (RegistrationResult rejected : shapes.results()) {
            assertEquals(Outcome.REJECTED, rejected.outcome());
            assertEquals(RegistrationState.DECLARED, rejected.state());
            assertNull(rejected.entryRef());
        }
    }

    @Test
    void assemblyIsDeterministicAndSorted() {
        String alpha = "authority.f01.platform.runtime.alpha";
        String beta = "authority.f01.platform.runtime.beta";
        String alphaRecord = record(alpha, "Runtime");
        String betaRecord = record(beta, "Runtime");
        Map<String, byte[]> forward = descriptors("alpha.json", alphaRecord, "beta.json", betaRecord);
        CapabilityRegistry first = ASSEMBLER.assemble(forward, modules(runtimeModule()), MAPPER);
        assertEquals(first, ASSEMBLER.assemble(forward, modules(runtimeModule()), MAPPER));
        Map<String, byte[]> reordered = descriptors("beta.json", betaRecord, "alpha.json", alphaRecord);
        assertEquals(first, ASSEMBLER.assemble(reordered, modules(runtimeModule()), MAPPER));
        assertEquals(
                List.of(alpha, beta),
                first.capabilities().stream().map(CapabilityEntry::catalogueId).toList());
    }
}
