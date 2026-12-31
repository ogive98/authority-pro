package com.authoritypro.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.ContractBoundary;
import com.authoritypro.platform.runtime.application.ContractCatalogue;
import com.authoritypro.platform.runtime.application.ContractPayload;
import com.authoritypro.platform.runtime.application.ContractRegistration;
import com.authoritypro.platform.runtime.application.ContractResult;
import com.authoritypro.platform.runtime.application.TypedCommand;
import com.authoritypro.platform.runtime.application.TypedQuery;
import com.authoritypro.platform.runtime.domain.ContractContext;
import com.authoritypro.platform.runtime.domain.ContractDescriptor;
import com.authoritypro.platform.runtime.domain.ContractEngineException;
import com.authoritypro.platform.runtime.domain.ContractKind;
import com.authoritypro.platform.runtime.domain.ContractRules;
import com.authoritypro.platform.runtime.domain.ContractScope;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Build-time boundary checks for the bounded FND-14 contract socle. */
class ContractArchitectureTest {
    private static final String BASE = "com.authoritypro.platform";
    private static final List<String> ENGINE_TYPES = List.of(
            ContractBoundary.class.getName(),
            ContractCatalogue.class.getName(),
            ContractContext.class.getName(),
            ContractDescriptor.class.getName(),
            ContractEngineException.class.getName(),
            ContractKind.class.getName(),
            ContractPayload.class.getName(),
            ContractRegistration.class.getName(),
            ContractResult.class.getName(),
            ContractRules.class.getName(),
            ContractScope.class.getName(),
            TypedCommand.class.getName(),
            TypedQuery.class.getName());

    @Test
    void engineSurfaceStaysInTheExistingRuntimeRootAndUsesNoFrameworkReflectionOrStorage() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        Map<String, JavaClass> byName = classes.stream().collect(Collectors.toMap(JavaClass::getName, type -> type));
        for (String name : ENGINE_TYPES) {
            JavaClass type = byName.get(name);
            assertNotNull(type, "Missing contract engine type: " + name);
            assertTrue(
                    type.getPackageName().equals("com.authoritypro.platform.runtime.application")
                            || type.getPackageName().equals("com.authoritypro.platform.runtime.domain"),
                    "Contract engine type outside the existing runtime layers: " + name);
            for (var dependency : type.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                if (target.isArray()) {
                    target = target.getBaseComponentType();
                }
                String targetName = target.getName();
                assertFalse(
                        targetName.startsWith("java.lang.reflect"),
                        "Reflective contract dispatch dependency: " + name + " -> " + targetName);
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
                    "Spring wiring annotation on contract engine type: " + name);
        }
    }
}
