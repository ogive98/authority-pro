package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.CapabilityRegistry.CapabilityEntry;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.application.ModuleManifest;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageFacts;
import com.authoritypro.platform.runtime.application.TechnicalPackageValidator.PackageValidationResult;
import com.authoritypro.platform.runtime.infrastructure.manifest.ClasspathModuleCatalogueLoader;
import com.authoritypro.platform.runtime.infrastructure.registry.ClasspathCapabilityRegistryLoader;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompiledPackageContractTest {
    private static final TechnicalPackageValidator VALIDATOR = new TechnicalPackageValidator();

    private static PackageFacts factsFor(ModuleManifest manifest, CapabilityRegistry registry) {
        String id = manifest.id();
        String prefix = "authority.f01.platform." + id + ".";
        List<String> catalogueRefs = new ArrayList<>();
        for (CapabilityEntry entry : registry.capabilities()) {
            if (entry.catalogueId().startsWith(prefix)) catalogueRefs.add(entry.catalogueId());
        }
        List<String> dependencyRefs = new ArrayList<>();
        for (ModuleManifest.Capability required : manifest.capabilities().requires()) {
            dependencyRefs.add(required.id() + "@" + required.version());
        }
        List<String> uiRefs = new ArrayList<>();
        for (ModuleManifest.UiContribution contribution : manifest.ui().contributions()) {
            uiRefs.add(contribution.id());
        }
        return new PackageFacts(
                "authority.f01.platform." + id + ".package",
                manifest.version(),
                id,
                catalogueRefs,
                dependencyRefs,
                // No packaged compatibility tuple source exists yet.
                List.of(),
                uiRefs,
                // No provenance reference exists before the release signing procedure (P3).
                "",
                null,
                null);
    }

    @Test
    void compiledFirstPartyPackagesAreRejectedForMissingProvenanceAlone() {
        ModuleCatalogue modules = new ClasspathModuleCatalogueLoader().load();
        assertTrue(modules.available(), () -> "modules unavailable: " + modules.unavailableReason());
        CapabilityRegistry registry = new ClasspathCapabilityRegistryLoader().load(modules);
        assertTrue(registry.available(), () -> "registry unavailable: " + registry.unavailableReason());
        assertTrue(registry.capabilities().isEmpty());
        assertTrue(registry.uiContributions().isEmpty());

        List<String> ids = new ArrayList<>();
        for (ModuleCatalogue.Entry entry : modules.modules()) {
            ModuleManifest manifest = entry.manifest();
            ids.add(manifest.id());
            PackageFacts facts = factsFor(manifest, registry);
            PackageValidationResult result = VALIDATOR.validate(facts, registry, modules, List.of());
            assertEquals(facts.packageId(), result.packageId());
            assertEquals("REJECT", result.outcome());
            assertFalse(result.accepted());
            assertEquals(List.of("PROVENANCE_MISSING"), result.codes());
            assertEquals(result, VALIDATOR.validate(facts, registry, modules, List.of()));
        }
        assertEquals(List.of("access", "audit", "identity", "runtime", "tenancy"), ids);
    }
}
