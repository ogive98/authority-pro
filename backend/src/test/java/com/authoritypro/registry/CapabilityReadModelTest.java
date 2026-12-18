package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityReadModel;
import com.authoritypro.platform.runtime.application.CapabilityReadModel.CallerContext;
import com.authoritypro.platform.runtime.application.CapabilityReadModel.CapabilityQueryResult;
import com.authoritypro.platform.runtime.application.CapabilityReadModel.Freshness;
import com.authoritypro.platform.runtime.application.CapabilityReadModel.ViewEntry;
import com.authoritypro.platform.runtime.application.CapabilityReadModel.ViewListing;
import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistryAssembler;
import com.authoritypro.platform.runtime.application.DependencyResolver;
import com.authoritypro.platform.runtime.application.DependencyResolver.DependencyDiagnostic;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator.LifecycleEvaluation;
import com.authoritypro.platform.runtime.application.LifecyclePlanEvaluator.LifecycleTransitionRequest;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ModuleCatalogueAssembler;
import com.authoritypro.platform.runtime.application.ModuleManifest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

class CapabilityReadModelTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final CapabilityRegistryAssembler ASSEMBLER = new CapabilityRegistryAssembler();
    private static final String ALPHA = "authority.f01.platform.runtime.alpha";
    private static final String BETA = "authority.f01.platform.runtime.beta";
    private static final String DELTA = "authority.f01.platform.runtime.delta";
    private static final String ECHO = "authority.f01.platform.runtime.echo";
    private static final String FOXTROT = "authority.f01.platform.runtime.foxtrot";
    private static final String ZETA = "authority.f01.platform.runtime.zeta";
    private static final Instant AS_OF = Instant.parse("2026-12-18T10:00:00Z");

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

    private static String record(String id, String extensions) {
        return RECORD.replace("authority.f01.platform.runtime.lifecycle-read", id)
                .replace("\"extensions\": {}", "\"extensions\": " + extensions);
    }

    private static String record(String id, String extensions, String owner) {
        return record(id, extensions).replace("\"owner\": \"Runtime\"", "\"owner\": \"" + owner + "\"");
    }

    private static String requires(String dependencyId, String version) {
        return "{\"dependency\": {\"requiredCapabilities\": [{\"id\": \"" + dependencyId + "\", \"version\": \""
                + version + "\"}]}}";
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

    private static ModuleCatalogue modules(ModuleManifest... manifests) {
        List<ModuleCatalogue.Entry> entries = new ArrayList<>();
        for (ModuleManifest manifest : manifests) {
            entries.add(new ModuleCatalogue.Entry(
                    manifest, ModuleCatalogueAssembler.digest(bytes("module:" + manifest.id()))));
        }
        return new ModuleCatalogue(entries, null);
    }

    private static ModuleCatalogue runtimeOnly() {
        return modules(manifest("runtime", List.of(), List.of()));
    }

    private static ModuleCatalogue runtimeWithUi() {
        ModuleManifest runtime = manifest(
                "runtime",
                List.of(new ModuleManifest.Permission("platform.inventory.read", "control-plane")),
                List.of(new ModuleManifest.UiContribution(
                        "platform.inventory", "navigation", "platform.inventory", "platform.inventory.read")));
        return modules(manifest("access", List.of(), List.of()), runtime);
    }

    private static CapabilityReadModel model(Map<String, byte[]> input, ModuleCatalogue modules) {
        return new CapabilityReadModel(ASSEMBLER.assemble(input, modules, MAPPER), modules);
    }

    @Test
    void resolveAndExplainReportHeldStatesAndMissingOwnerInputsNeverExecutable() {
        CapabilityReadModel model = model(descriptors("alpha.json", record(ALPHA, "{}")), runtimeOnly());
        assertTrue(model.available());
        assertNull(model.unavailableReason());
        CallerContext context = new CallerContext("tenant-demo");
        CapabilityQueryResult result = model.resolve(ALPHA, context, AS_OF);
        assertEquals(ALPHA, result.capabilityId());
        assertEquals(List.of("declared", "validated", "registered"), result.heldStates());
        assertFalse(result.executable());
        assertEquals("AUTHORIZATION_DENIED", result.failure());
        assertEquals(List.of("AUTHORIZATION_DENIED", "ENTITLEMENT_MISSING"), result.missingInputs());
        assertEquals(new Freshness("startup-scan", AS_OF, false), result.freshness());
        assertEquals(List.of(ALPHA), result.entryRefs());
        assertTrue(result.conflicts().isEmpty());
        assertEquals(result, model.explain(ALPHA, context, AS_OF));
        assertEquals(
                new Freshness("startup-scan", null, false),
                model.resolve(ALPHA, context, null).freshness());
    }

    @Test
    void resolveReportsDependencyConflictsUnknownAndAmbiguousCapabilities() {
        Map<String, byte[]> input = descriptors(
                "alpha.json", record(ALPHA, requires(ZETA, "0.1.0")),
                "delta-sales.json", record(DELTA, "{}", "Sales"),
                "delta-finance.json", record(DELTA, "{}", "Finance"),
                "echo.json", record(ECHO, requires(FOXTROT, "0.1.0")),
                "foxtrot-sales.json", record(FOXTROT, "{}", "Sales"),
                "foxtrot-finance.json", record(FOXTROT, "{}", "Finance"));
        CapabilityReadModel model = model(input, runtimeOnly());
        CallerContext context = new CallerContext("tenant-demo");

        CapabilityQueryResult alpha = model.resolve(ALPHA, context, AS_OF);
        assertFalse(alpha.executable());
        assertEquals("DEPENDENCY_UNSATISFIED", alpha.failure());
        assertEquals(
                List.of(new DependencyDiagnostic(ALPHA, "DEPENDENCY_UNSATISFIED", ZETA + "@0.1.0")), alpha.conflicts());
        assertEquals(List.of("declared", "validated", "registered"), alpha.heldStates());
        assertEquals(List.of("AUTHORIZATION_DENIED", "ENTITLEMENT_MISSING"), alpha.missingInputs());
        assertEquals(List.of(ALPHA), alpha.entryRefs());

        CapabilityQueryResult unknown = model.resolve("authority.f01.platform.runtime.absent", context, AS_OF);
        assertEquals("CAPABILITY_UNKNOWN", unknown.failure());
        assertEquals(List.of("CAPABILITY_UNKNOWN"), unknown.missingInputs());
        assertTrue(unknown.heldStates().isEmpty());
        assertTrue(unknown.entryRefs().isEmpty());
        assertTrue(unknown.conflicts().isEmpty());
        assertFalse(unknown.executable());

        CapabilityQueryResult ambiguous = model.resolve(DELTA, context, AS_OF);
        assertEquals("CAPABILITY_AMBIGUOUS", ambiguous.failure());
        assertEquals(List.of("CAPABILITY_AMBIGUOUS"), ambiguous.missingInputs());
        assertTrue(ambiguous.entryRefs().isEmpty());
        assertFalse(ambiguous.executable());

        CapabilityQueryResult echo = model.resolve(ECHO, context, AS_OF);
        assertEquals("CAPABILITY_AMBIGUOUS", echo.failure());
        assertEquals(
                List.of(
                        new DependencyDiagnostic(ECHO, "CAPABILITY_AMBIGUOUS", FOXTROT),
                        new DependencyDiagnostic(ECHO, "OWNERSHIP_CONFLICT", FOXTROT)),
                echo.conflicts());
        assertEquals(List.of(ECHO), echo.entryRefs());
        assertFalse(echo.executable());
    }

    @Test
    void missingCallerContextFailsClosedOnEveryQueryKind() {
        CapabilityReadModel model = model(descriptors("alpha.json", record(ALPHA, "{}")), runtimeOnly());
        for (CallerContext context : new CallerContext[] {null, new CallerContext(null), new CallerContext("  ")}) {
            CapabilityQueryResult resolved = model.resolve(ALPHA, context, AS_OF);
            assertEquals("TENANT_CONTEXT_MISSING", resolved.failure());
            assertEquals(List.of("TENANT_CONTEXT_MISSING"), resolved.missingInputs());
            assertFalse(resolved.executable());
            assertTrue(resolved.heldStates().isEmpty());
            assertTrue(resolved.entryRefs().isEmpty());
            assertTrue(resolved.conflicts().isEmpty());
            assertEquals(new Freshness("startup-scan", AS_OF, false), resolved.freshness());
            assertEquals(resolved, model.explain(ALPHA, context, AS_OF));

            ViewListing listing = model.list("capability", context, AS_OF);
            assertEquals("TENANT_CONTEXT_MISSING", listing.failure());
            assertEquals(List.of("TENANT_CONTEXT_MISSING"), listing.missingInputs());
            assertTrue(listing.entries().isEmpty());
            assertTrue(listing.conflicts().isEmpty());
            assertFalse(listing.executable());
        }
    }

    @Test
    void listsLogicalViewsDeterministicallyWithExplicitMissingSources() {
        Map<String, byte[]> input = descriptors(
                "alpha.json", record(ALPHA, requires(ZETA, "0.1.0")),
                "beta.json", record(BETA, "{}"));
        CapabilityReadModel model = model(input, runtimeWithUi());
        CallerContext context = new CallerContext("tenant-demo");
        assertEquals(
                List.of("module", "capability", "contract", "policy", "connector", "ui", "tool"),
                CapabilityReadModel.LOGICAL_VIEWS);

        ViewListing capabilities = model.list("capability", context, AS_OF);
        assertFalse(capabilities.executable());
        assertEquals("capability", capabilities.view());
        assertEquals("DEPENDENCY_UNSATISFIED", capabilities.failure());
        assertEquals(
                List.of(
                        new ViewEntry(ALPHA, "registered", "DEPENDENCY_UNSATISFIED"),
                        new ViewEntry(BETA, "registered", "AUTHORIZATION_DENIED")),
                capabilities.entries());
        assertEquals(List.of("AUTHORIZATION_DENIED", "ENTITLEMENT_MISSING"), capabilities.missingInputs());
        assertEquals(
                List.of(new DependencyDiagnostic(ALPHA, "DEPENDENCY_UNSATISFIED", ZETA + "@0.1.0")),
                capabilities.conflicts());
        assertEquals(new Freshness("startup-scan", AS_OF, false), capabilities.freshness());
        assertEquals(capabilities, model.list("capability", context, AS_OF));

        ViewListing moduleView = model.list("module", context, AS_OF);
        assertEquals("module", moduleView.view());
        assertEquals("AUTHORIZATION_DENIED", moduleView.failure());
        assertEquals(
                List.of(
                        new ViewEntry("access", "validated", "AUTHORIZATION_DENIED"),
                        new ViewEntry("runtime", "validated", "AUTHORIZATION_DENIED")),
                moduleView.entries());
        assertEquals(List.of("AUTHORIZATION_DENIED", "ENTITLEMENT_MISSING"), moduleView.missingInputs());
        assertTrue(moduleView.conflicts().isEmpty());
        assertFalse(moduleView.executable());

        ViewListing uiView = model.list("ui", context, AS_OF);
        assertEquals("ui", uiView.view());
        assertEquals("AUTHORIZATION_DENIED", uiView.failure());
        assertEquals(
                List.of(new ViewEntry("platform.inventory", "registered", "AUTHORIZATION_DENIED")), uiView.entries());
        assertTrue(uiView.conflicts().isEmpty());

        for (String undeclared : List.of("contract", "policy", "connector", "tool")) {
            ViewListing listing = model.list(undeclared, context, AS_OF);
            assertEquals(undeclared, listing.view());
            assertEquals("VIEW_SOURCE_UNDECLARED", listing.failure());
            assertEquals(List.of("VIEW_SOURCE_UNDECLARED"), listing.missingInputs());
            assertTrue(listing.entries().isEmpty());
            assertTrue(listing.conflicts().isEmpty());
            assertFalse(listing.executable());
        }

        ViewListing invalid = model.list("bogus", context, AS_OF);
        assertEquals("INVALID_FIELD", invalid.failure());
        assertEquals(List.of("INVALID_FIELD"), invalid.missingInputs());
        assertTrue(invalid.entries().isEmpty());
        assertEquals("INVALID_FIELD", model.list(null, context, AS_OF).failure());
    }

    @Test
    void failsClosedWhenRegistryOrModuleCatalogueIsUnavailable() {
        CapabilityReadModel noRegistry = new CapabilityReadModel(null, runtimeOnly());
        assertFalse(noRegistry.available());
        assertEquals("REGISTRY_UNAVAILABLE", noRegistry.unavailableReason());
        CallerContext context = new CallerContext("tenant-demo");
        CapabilityQueryResult unresolved = noRegistry.resolve(ALPHA, context, AS_OF);
        assertEquals("REGISTRY_UNAVAILABLE", unresolved.failure());
        assertEquals(List.of("REGISTRY_UNAVAILABLE"), unresolved.missingInputs());
        assertFalse(unresolved.executable());
        assertEquals(
                "REGISTRY_UNAVAILABLE",
                noRegistry.list("capability", context, AS_OF).failure());

        CapabilityRegistry unavailableRegistry =
                ASSEMBLER.assemble(Map.of(), ModuleCatalogue.unavailable("OVERSIZED"), MAPPER);
        CapabilityReadModel bothUnavailable = new CapabilityReadModel(unavailableRegistry, runtimeOnly());
        assertFalse(bothUnavailable.available());
        assertEquals("MODULE_CATALOGUE_UNAVAILABLE", bothUnavailable.unavailableReason());
        assertEquals(
                "MODULE_CATALOGUE_UNAVAILABLE",
                bothUnavailable.resolve(ALPHA, context, AS_OF).failure());
        assertEquals(
                "MODULE_CATALOGUE_UNAVAILABLE",
                bothUnavailable.explain(ALPHA, context, AS_OF).failure());
        assertEquals(
                "MODULE_CATALOGUE_UNAVAILABLE",
                bothUnavailable.list("module", context, AS_OF).failure());

        CapabilityRegistry registry =
                ASSEMBLER.assemble(descriptors("alpha.json", record(ALPHA, "{}")), runtimeOnly(), MAPPER);
        assertEquals("MODULE_CATALOGUE_UNAVAILABLE", new CapabilityReadModel(registry, null).unavailableReason());
        assertEquals(
                "MODULE_CATALOGUE_UNAVAILABLE",
                new CapabilityReadModel(registry, ModuleCatalogue.unavailable("OVERSIZED")).unavailableReason());
    }

    @Test
    void delegatesDependencyResolutionAndLifecycleEvaluationWithoutMutatingFacts() {
        ModuleCatalogue modules = runtimeOnly();
        CapabilityRegistry registry =
                ASSEMBLER.assemble(descriptors("alpha.json", record(ALPHA, "{}")), modules, MAPPER);
        CapabilityReadModel model = new CapabilityReadModel(registry, modules);
        assertEquals(new DependencyResolver().resolve(registry, modules), model.resolveDependencies());
        assertEquals(List.of(ALPHA), model.resolveDependencies().order());
        assertTrue(model.resolveDependencies().available());
        LifecycleTransitionRequest request = new LifecycleTransitionRequest(
                ALPHA,
                "Draft",
                "Validated",
                List.of("guard:runtime/verify-v1"),
                List.of("evidence:runtime/review-2026-12-18"),
                "owner:approval-2026-12-18",
                "2026-12-18");
        LifecycleEvaluation allowed = model.evaluateLifecycleTransition(request);
        assertTrue(allowed.allowed());
        assertTrue(allowed.codes().isEmpty());
        LifecycleEvaluation refused = model.evaluateLifecycleTransition(new LifecycleTransitionRequest(
                "authority.f01.platform.runtime.absent",
                "Draft",
                "Validated",
                List.of("guard:runtime/verify-v1"),
                List.of("evidence:runtime/review-2026-12-18"),
                "owner:approval-2026-12-18",
                "2026-12-18"));
        assertFalse(refused.allowed());
        assertEquals(List.of(LifecyclePlanEvaluator.CAPABILITY_UNKNOWN), refused.codes());
    }
}
