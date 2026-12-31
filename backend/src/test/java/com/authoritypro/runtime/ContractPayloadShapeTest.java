package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.authoritypro.platform.runtime.application.ContractPayload;
import com.authoritypro.platform.runtime.application.ContractResult;
import java.sql.Connection;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

/** Build-time shape and non-leakage validation of provider-owned contract payloads and results. */
class ContractPayloadShapeTest {
    private static final int MAX_COMPONENTS = 16;
    private static final int MAX_DEPTH = 4;
    private static final Set<Class<?>> ALLOWED_SCALARS = Set.of(
            boolean.class,
            byte.class,
            short.class,
            int.class,
            long.class,
            float.class,
            double.class,
            char.class,
            Boolean.class,
            Byte.class,
            Short.class,
            Integer.class,
            Long.class,
            Float.class,
            Double.class,
            Character.class,
            String.class,
            UUID.class,
            Instant.class,
            LocalDate.class,
            Duration.class);
    private static final List<String> FORBIDDEN_PREFIXES = List.of(
            "jakarta.persistence.",
            "javax.persistence.",
            "org.hibernate.",
            "org.springframework.data.",
            "org.springframework.security.",
            "org.springframework.session.",
            "java.sql.",
            "javax.sql.",
            "com.zaxxer.hikari.");

    @Test
    void immutableScalarAndNestedRecordsAreAccepted() {
        assertNull(violation(GoodPayload.class));
        assertNull(violation(GoodResult.class));
    }

    @Test
    void mutableAndCollectionContractsAreRejected() {
        assertEquals("NON_RECORD", violation(MutablePayload.class));
        assertEquals("NON_RECORD", violation(MutableResult.class));
        assertEquals("DISALLOWED_FIELD_TYPE", violation(CollectionPayload.class));
        assertEquals("DISALLOWED_FIELD_TYPE", violation(MapPayload.class));
    }

    @Test
    void frameworkEntityRepositoryAndStorageTypesAreRejected() {
        assertEquals("FORBIDDEN_TYPE", violation(FrameworkPayload.class));
        assertEquals("FORBIDDEN_TYPE", violation(EntityPayload.class));
        assertEquals("FORBIDDEN_TYPE", violation(RepositoryPayload.class));
        assertEquals("FORBIDDEN_TYPE", violation(StoragePayload.class));
    }

    @Test
    void depthAndWidthAreBounded() {
        assertNull(violation(Level4Payload.class));
        assertEquals("DEPTH_EXCEEDED", violation(Level5Payload.class));
        assertEquals("TOO_MANY_COMPONENTS", violation(WidePayload.class));
    }

    private static String violation(Class<?> declaration) {
        if (!ContractPayload.class.isAssignableFrom(declaration)
                && !ContractResult.class.isAssignableFrom(declaration)) {
            return "NOT_A_CONTRACT_TYPE";
        }
        return requireRecord(declaration, 1);
    }

    private static String requireRecord(Class<?> type, int depth) {
        if (!type.isRecord()) {
            return "NON_RECORD";
        }
        if (depth > MAX_DEPTH) {
            return "DEPTH_EXCEEDED";
        }
        var components = type.getRecordComponents();
        if (components.length > MAX_COMPONENTS) {
            return "TOO_MANY_COMPONENTS";
        }
        for (var component : components) {
            String code = validateComponent(component.getType(), depth);
            if (code != null) {
                return code;
            }
        }
        return null;
    }

    private static String validateComponent(Class<?> type, int depth) {
        if (forbidden(type.getName())) {
            return "FORBIDDEN_TYPE";
        }
        if (ALLOWED_SCALARS.contains(type) || type.isEnum()) {
            return null;
        }
        if (ContractPayload.class.isAssignableFrom(type) || ContractResult.class.isAssignableFrom(type)) {
            return requireRecord(type, depth + 1);
        }
        return "DISALLOWED_FIELD_TYPE";
    }

    private static boolean forbidden(String name) {
        if (FORBIDDEN_PREFIXES.stream().anyMatch(name::startsWith)) {
            return true;
        }
        String simpleName = name.substring(name.lastIndexOf('.') + 1);
        return simpleName.endsWith("Entity") || simpleName.endsWith("Repository");
    }

    private enum Mode {
        READ,
        WRITE
    }

    private record GoodResult(String value) implements ContractResult {}

    private record NestedPayload(String name, Mode mode) implements ContractPayload {}

    private record GoodPayload(
            String name,
            int count,
            long total,
            boolean active,
            UUID id,
            Instant at,
            LocalDate day,
            Duration ttl,
            NestedPayload nested)
            implements ContractPayload {}

    private static final class MutablePayload implements ContractPayload {}

    private static final class MutableResult implements ContractResult {}

    private record CollectionPayload(List<String> values) implements ContractPayload {}

    private record MapPayload(Map<String, String> values) implements ContractPayload {}

    private record FrameworkPayload(Authentication principal) implements ContractPayload {}

    private static final class FakeEntity {}

    private interface FakeRepository {}

    private record EntityPayload(FakeEntity entity) implements ContractPayload {}

    private record RepositoryPayload(FakeRepository repository) implements ContractPayload {}

    private record StoragePayload(Connection connection) implements ContractPayload {}

    private record Level1Payload(String value) implements ContractPayload {}

    private record Level2Payload(Level1Payload next) implements ContractPayload {}

    private record Level3Payload(Level2Payload next) implements ContractPayload {}

    private record Level4Payload(Level3Payload next) implements ContractPayload {}

    private record Level5Payload(Level4Payload next) implements ContractPayload {}

    private record WidePayload(
            String f1,
            String f2,
            String f3,
            String f4,
            String f5,
            String f6,
            String f7,
            String f8,
            String f9,
            String f10,
            String f11,
            String f12,
            String f13,
            String f14,
            String f15,
            String f16,
            String f17)
            implements ContractPayload {}
}
