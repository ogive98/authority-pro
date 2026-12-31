package com.authoritypro.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.access.application.PolicyEvaluator;
import com.authoritypro.platform.access.domain.PolicyDecision;
import com.authoritypro.platform.access.domain.PolicyOutcome;
import com.authoritypro.platform.access.domain.PolicyReason;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Build-time boundary checks for the bounded FND-19 policy contract socle. */
class PolicyArchitectureTest {
    private static final String BASE = "com.authoritypro.platform";
    private static final List<String> ENGINE_TYPES = List.of(
            PolicyDecision.class.getName(),
            PolicyEvaluator.class.getName(),
            PolicyOutcome.class.getName(),
            PolicyReason.class.getName());

    @Test
    void policySurfaceStaysInTheExistingAccessRootAndUsesNoFrameworkReflectionIoOrStorage() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
        Map<String, JavaClass> byName = classes.stream().collect(Collectors.toMap(JavaClass::getName, type -> type));
        for (String name : ENGINE_TYPES) {
            JavaClass type = byName.get(name);
            assertNotNull(type, "Missing policy engine type: " + name);
            assertTrue(
                    type.getPackageName().equals("com.authoritypro.platform.access.application")
                            || type.getPackageName().equals("com.authoritypro.platform.access.domain"),
                    "Policy engine type outside the existing access layers: " + name);
            for (var dependency : type.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                if (target.isArray()) {
                    target = target.getBaseComponentType();
                }
                String targetName = target.getName();
                assertFalse(
                        targetName.startsWith("java.lang.reflect"),
                        "Reflective policy dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("org.springframework")
                                || targetName.startsWith("com.fasterxml.jackson")
                                || targetName.startsWith("jakarta.persistence")
                                || targetName.startsWith("javax.persistence")
                                || targetName.startsWith("org.hibernate")
                                || targetName.startsWith("org.springframework.security")
                                || targetName.startsWith("org.springframework.session")
                                || targetName.startsWith("org.springframework.data"),
                        "Framework, serialization, persistence or security dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("java.sql")
                                || targetName.startsWith("javax.sql")
                                || targetName.startsWith("com.zaxxer.hikari"),
                        "Storage dependency: " + name + " -> " + targetName);
                assertFalse(
                        targetName.startsWith("java.io")
                                || targetName.startsWith("java.nio")
                                || targetName.startsWith("java.net")
                                || targetName.startsWith("java.time")
                                || targetName.startsWith("java.util.concurrent")
                                || targetName.equals("java.util.Random")
                                || targetName.equals("java.lang.Thread")
                                || targetName.startsWith("java.lang.management"),
                        "I/O, clock, random or concurrency dependency: " + name + " -> " + targetName);
            }
            assertTrue(
                    type.getAnnotations().stream()
                            .map(annotation -> annotation.getRawType().getName())
                            .noneMatch(annotationName -> annotationName.startsWith("org.springframework")),
                    "Spring wiring annotation on policy engine type: " + name);
            try {
                for (var field : Class.forName(name).getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers())) {
                        assertTrue(
                                Modifier.isFinal(field.getModifiers()),
                                "Mutable static policy state: " + name + "." + field.getName());
                    }
                }
            } catch (ClassNotFoundException exception) {
                throw new AssertionError("Policy engine type not loadable: " + name, exception);
            }
        }
    }
}
