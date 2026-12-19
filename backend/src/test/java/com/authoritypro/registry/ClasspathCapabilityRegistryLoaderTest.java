package com.authoritypro.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CapabilityRegistry;
import com.authoritypro.platform.runtime.application.ModuleCatalogue;
import com.authoritypro.platform.runtime.infrastructure.manifest.ClasspathModuleCatalogueLoader;
import com.authoritypro.platform.runtime.infrastructure.registry.ClasspathCapabilityRegistryLoader;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClasspathCapabilityRegistryLoaderTest {
    private final ModuleCatalogue modules = new ClasspathModuleCatalogueLoader().load();

    @Test
    void packagedScanFindsNoCatalogueRecordYetAndStaysAvailable() {
        CapabilityRegistry registry = new ClasspathCapabilityRegistryLoader().load(modules);
        assertTrue(registry.available(), () -> "unavailable: " + registry.unavailableReason());
        assertTrue(registry.capabilities().isEmpty());
        assertTrue(registry.uiContributions().isEmpty());
        assertTrue(registry.results().isEmpty());
        assertEquals(new ClasspathCapabilityRegistryLoader().load(modules), registry);
    }

    @Test
    void scansCompiledFixtureRecordsAndRegistersValidOnes() {
        CapabilityRegistry registry = new ClasspathCapabilityRegistryLoader(
                        "classpath*:authority-pro/registry-fixtures/*.json")
                .load(modules);
        assertTrue(registry.available(), () -> "unavailable: " + registry.unavailableReason());
        assertEquals(1, registry.capabilities().size());
        assertEquals(
                "authority.f01.platform.runtime.lifecycle-read",
                registry.capabilities().getFirst().catalogueId());
        assertEquals(1, registry.results().size());
        assertTrue(registry.results().getFirst().accepted());
        assertTrue(registry.capabilities().getFirst().digest().matches("sha256:[0-9a-f]{64}"));
    }

    @Test
    void unavailableModuleCatalogueIsPropagatedByTheLoader() {
        CapabilityRegistry registry =
                new ClasspathCapabilityRegistryLoader().load(ModuleCatalogue.unavailable("OVERSIZED"));
        assertEquals("MODULE_CATALOGUE_UNAVAILABLE", registry.unavailableReason());
    }

    @Test
    void keepsEveryResourceWhenTwoFilesShareTheSameName() {
        CapabilityRegistry registry = new ClasspathCapabilityRegistryLoader(
                        "classpath*:authority-pro/registry-collision-*/*.json")
                .load(modules);
        assertTrue(registry.available(), () -> "unavailable: " + registry.unavailableReason());
        assertTrue(registry.capabilities().isEmpty());
        assertTrue(registry.uiContributions().isEmpty());
        assertEquals(2, registry.results().size());
        for (CapabilityRegistry.RegistrationResult result : registry.results()) {
            assertFalse(result.accepted());
            assertEquals(List.of("CAPABILITY_AMBIGUOUS"), result.codes());
        }
    }
}
