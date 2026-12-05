package com.authoritypro.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.AuthorityProApplication;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.ApplicationModule;
import org.springframework.modulith.NamedInterface;
import org.springframework.modulith.core.ApplicationModules;

class PlatformArchitectureTest {
    private static final String BASE = "com.authoritypro.platform";

    @Test
    void discoversExactlyFiveClosedRootsThenVerifiesTheApprovedGraph() throws ClassNotFoundException {
        // Do not replace discovery with a manually constructed module list or fixture scan.
        var modules = ApplicationModules.of(AuthorityProApplication.class);
        BoundaryRules.assertExactModules(modules, BASE, BoundaryRules.L02_ROOTS);

        for (var module : modules) {
            String id = module.getIdentifier().toString();
            var metadataClass = Class.forName(
                    module.getBasePackage().getName() + ".package-info",
                    false,
                    AuthorityProApplication.class.getClassLoader());
            var declaration = metadataClass.getPackage().getAnnotation(ApplicationModule.class);
            assertNotNull(declaration, "Missing compiled package metadata for " + id);
            assertEquals(ApplicationModule.Type.CLOSED, declaration.type());
            // Explicit declarations only: the annotation default is OPEN_TOKEN, not an empty array.
            Set<String> expectedDependencies = id.equals("access") ? Set.of(BoundaryRules.ATTEMPT_ADMISSION) : Set.of();
            assertEquals(
                    new TreeSet<>(expectedDependencies),
                    new TreeSet<>(Arrays.asList(declaration.allowedDependencies())),
                    "Unexpected allowed dependencies for " + id);
            assertFalse(module.isOpen(), "Open module: " + id);
            assertEquals(
                    expectedDependencies.size(),
                    module.getAllowedDependencies(modules).stream().count(),
                    "Unexpected allowed dependency: " + id);
            Set<String> named = module.getNamedInterfaces().stream()
                    .filter(org.springframework.modulith.core.NamedInterface::isNamed)
                    .map(org.springframework.modulith.core.NamedInterface::getName)
                    .collect(Collectors.toCollection(TreeSet::new));
            assertEquals(
                    id.equals("audit") ? new TreeSet<>(Set.of("attempt-admission")) : new TreeSet<>(),
                    named,
                    "L02 has no approved named exports: " + id);
            assertTrue(
                    module.getNamedInterfaces()
                            .getUnnamedInterface()
                            .asJavaClasses()
                            .findAny()
                            .isEmpty(),
                    "Do not publish implicit root-package APIs: " + id);
        }

        BoundaryRules.assertApprovedGraph(modules, BASE);
        modules.verify();
    }

    @Test
    void bytecodeBoundariesHaveNoCrossRootEdgesOrPrivateLayerLeaks() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        assertTrue(
                classes.stream().anyMatch(type -> type.isEquivalentTo(AuthorityProApplication.class)),
                "Production bytecode scan did not import the application");
        for (String root : BoundaryRules.L02_ROOTS) {
            assertTrue(
                    classes.stream().anyMatch(type -> type.getName().equals(BASE + "." + root + ".package-info")),
                    "Production bytecode scan omitted package metadata: " + root);
        }
        Set<String> namedExportHolders = classes.stream()
                .filter(type -> type.isAnnotatedWith(NamedInterface.class))
                .map(JavaClass::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(
                new TreeSet<>(Set.of(BASE + ".audit.admission.package-info")),
                namedExportHolders,
                "Only the approved attempt-admission export may carry @NamedInterface");

        BoundaryRules.onlyImmediateRoots(BASE, BoundaryRules.L02_ROOTS, AuthorityProApplication.class.getName())
                .check(classes);
        BoundaryRules.noCrossRootDependencies(BASE).check(classes);
        BoundaryRules.privatePackagesStayOwned(BASE).check(classes);
        BoundaryRules.layersPointInward(BASE).check(classes);
    }
}
