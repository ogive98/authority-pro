package com.authoritypro.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.AvailabilityDecision;
import com.authoritypro.platform.runtime.application.AvailabilityProjection;
import com.authoritypro.platform.runtime.application.ProviderAvailabilityObservationSource;
import com.authoritypro.platform.runtime.domain.AvailabilityActivation;
import com.authoritypro.platform.runtime.domain.AvailabilityConfigurationState;
import com.authoritypro.platform.runtime.domain.AvailabilityContractType;
import com.authoritypro.platform.runtime.domain.AvailabilityDependencyState;
import com.authoritypro.platform.runtime.domain.AvailabilityEntitlementState;
import com.authoritypro.platform.runtime.domain.AvailabilityException;
import com.authoritypro.platform.runtime.domain.AvailabilityHealth;
import com.authoritypro.platform.runtime.domain.AvailabilityQuery;
import com.authoritypro.platform.runtime.domain.AvailabilityReason;
import com.authoritypro.platform.runtime.domain.AvailabilityRules;
import com.authoritypro.platform.runtime.domain.AvailabilityState;
import com.authoritypro.platform.runtime.domain.ProviderAvailabilityObservation;
import com.authoritypro.platform.runtime.domain.ProviderCapabilityDeclaration;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Build-time boundary checks for the bounded FND-13 availability projection socle. */
class AvailabilityArchitectureTest {
    private static final String BASE = "com.authoritypro.platform";
    private static final List<String> ENGINE_TYPES = List.of(
            AvailabilityActivation.class.getName(),
            AvailabilityConfigurationState.class.getName(),
            AvailabilityContractType.class.getName(),
            AvailabilityDecision.class.getName(),
            AvailabilityDependencyState.class.getName(),
            AvailabilityEntitlementState.class.getName(),
            AvailabilityException.class.getName(),
            AvailabilityHealth.class.getName(),
            AvailabilityProjection.class.getName(),
            AvailabilityQuery.class.getName(),
            AvailabilityReason.class.getName(),
            AvailabilityRules.class.getName(),
            AvailabilityState.class.getName(),
            ProviderAvailabilityObservation.class.getName(),
            ProviderAvailabilityObservationSource.class.getName(),
            ProviderCapabilityDeclaration.class.getName());

    @Test
    void projectionSurfaceStaysInTheExistingRuntimeRootAndUsesNoFrameworkReflectionOrStorage() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        Map<String, JavaClass> byName = classes.stream().collect(Collectors.toMap(JavaClass::getName, type -> type));
        for (String name : ENGINE_TYPES) {
            JavaClass type = byName.get(name);
            assertNotNull(type, "Missing availability projection type: " + name);
            assertTrue(
                    type.getPackageName().equals("com.authoritypro.platform.runtime.application")
                            || type.getPackageName().equals("com.authoritypro.platform.runtime.domain"),
                    "Availability projection type outside the existing runtime layers: " + name);
            for (var dependency : type.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                if (target.isArray()) {
                    target = target.getBaseComponentType();
                }
                String targetName = target.getName();
                assertFalse(
                        targetName.startsWith("java.lang.reflect"),
                        "Reflective availability dispatch dependency: " + name + " -> " + targetName);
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
                    "Spring wiring annotation on availability projection type: " + name);
        }
    }
}
