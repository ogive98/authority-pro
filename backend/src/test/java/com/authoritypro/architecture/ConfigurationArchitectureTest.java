package com.authoritypro.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.ConfigurationBoundary;
import com.authoritypro.platform.runtime.application.ConfigurationCatalogue;
import com.authoritypro.platform.runtime.application.ConfigurationResolution;
import com.authoritypro.platform.runtime.application.RuntimeDeploymentSettings;
import com.authoritypro.platform.runtime.domain.ConfigurationConstraints;
import com.authoritypro.platform.runtime.domain.ConfigurationContext;
import com.authoritypro.platform.runtime.domain.ConfigurationDefinition;
import com.authoritypro.platform.runtime.domain.ConfigurationException;
import com.authoritypro.platform.runtime.domain.ConfigurationMutability;
import com.authoritypro.platform.runtime.domain.ConfigurationRules;
import com.authoritypro.platform.runtime.domain.ConfigurationScope;
import com.authoritypro.platform.runtime.domain.ConfigurationSensitivity;
import com.authoritypro.platform.runtime.domain.ConfigurationValueType;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Build-time boundary checks for the bounded FND-18 configuration socle. */
class ConfigurationArchitectureTest {
    private static final String BASE = "com.authoritypro.platform";
    private static final List<String> ENGINE_TYPES = List.of(
            ConfigurationBoundary.class.getName(),
            ConfigurationCatalogue.class.getName(),
            ConfigurationConstraints.class.getName(),
            ConfigurationContext.class.getName(),
            ConfigurationDefinition.class.getName(),
            ConfigurationException.class.getName(),
            ConfigurationMutability.class.getName(),
            ConfigurationResolution.class.getName(),
            ConfigurationRules.class.getName(),
            ConfigurationScope.class.getName(),
            ConfigurationSensitivity.class.getName(),
            ConfigurationValueType.class.getName(),
            RuntimeDeploymentSettings.class.getName());

    @Test
    void engineSurfaceStaysInTheExistingRuntimeRootAndUsesNoFrameworkReflectionOrStorage() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        Map<String, JavaClass> byName = classes.stream().collect(Collectors.toMap(JavaClass::getName, type -> type));
        for (String name : ENGINE_TYPES) {
            JavaClass type = byName.get(name);
            assertNotNull(type, "Missing configuration engine type: " + name);
            assertTrue(
                    type.getPackageName().equals("com.authoritypro.platform.runtime.application")
                            || type.getPackageName().equals("com.authoritypro.platform.runtime.domain"),
                    "Configuration engine type outside the existing runtime layers: " + name);
            for (var dependency : type.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                if (target.isArray()) {
                    target = target.getBaseComponentType();
                }
                String targetName = target.getName();
                assertFalse(
                        targetName.startsWith("java.lang.reflect"),
                        "Reflective configuration dispatch dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("org.springframework"),
                        "Framework dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("jakarta.persistence")
                                || targetName.startsWith("javax.persistence")
                                || targetName.startsWith("org.hibernate"),
                        "Persistence dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("org.springframework.security")
                                || targetName.startsWith("org.springframework.session")
                                || targetName.startsWith("org.springframework.data"),
                        "Session, security or repository dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("java.sql")
                                || targetName.startsWith("javax.sql")
                                || targetName.startsWith("com.zaxxer.hikari"),
                        "Storage dependency: " + name + " -> " + targetName);
            }
            assertTrue(
                    type.getAnnotations().stream()
                            .map(annotation -> annotation.getRawType().getName())
                            .noneMatch(annotationName -> annotationName.startsWith("org.springframework")),
                    "Spring wiring annotation on configuration engine type: " + name);
        }
    }
}
