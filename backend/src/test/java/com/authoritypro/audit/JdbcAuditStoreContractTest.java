package com.authoritypro.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.audit.domain.AuditAction;
import com.authoritypro.platform.audit.domain.AuditActorKind;
import com.authoritypro.platform.audit.domain.AuditErrorCode;
import com.authoritypro.platform.audit.domain.AuditEvent;
import com.authoritypro.platform.audit.domain.AuditFamily;
import com.authoritypro.platform.audit.domain.AuditMetadata;
import com.authoritypro.platform.audit.domain.AuditQuery;
import com.authoritypro.platform.audit.domain.AuditRecordView;
import com.authoritypro.platform.audit.domain.AuditRejectedException;
import com.authoritypro.platform.audit.infrastructure.persistence.JdbcAuditStore;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PGobject;

class JdbcAuditStoreContractTest {
    private static final UUID ACTOR = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID TENANT = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID OPERATION = UUID.randomUUID();
    private static final UUID CORRELATION = UUID.randomUUID();
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-05T12:00:00Z");
    private static final AuditMetadata MODULE_METADATA = AuditMetadata.of(
            AuditAction.RUNTIME_MODULE_LIFECYCLE_CHANGED,
            Map.of(
                    "moduleId",
                    "orders",
                    "fromState",
                    "STOPPED",
                    "toState",
                    "STARTED",
                    "descriptorDigest",
                    "a".repeat(64)));
    private static final AuditMetadata SETTINGS_METADATA = AuditMetadata.of(
            AuditAction.TENANCY_SETTINGS_UPDATED,
            Map.of("changedKeys", List.of("displayName"), "fromRevision", 1, "toRevision", 2));

    @Test
    void aControlPlaneAppendWritesOnlyTheApprovedColumnsAndReturnsTheCommittedView() throws SQLException {
        Capture capture = new Capture(false);
        AuditEvent event = controlEvent();

        AuditRecordView view = new JdbcAuditStore().appendCritical(capture.connection, event);

        String sql = capture.statements.get(0).replaceAll("\\s+", " ");
        assertTrue(sql.contains("INSERT INTO audit.control_plane_records (record_id, action_code, action_version,"
                + " actor_id, actor_kind, target_type, target_id, operation_id, correlation_id, schema_version,"
                + " metadata)"));
        assertTrue(sql.contains("VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"));
        assertFalse(sql.contains("tenant_id"));
        assertEquals(11, occurrences(sql, "?"));
        assertEquals(AuditAction.RUNTIME_MODULE_LIFECYCLE_CHANGED.code(), capture.param(2));
        assertEquals(AuditAction.RUNTIME_MODULE_LIFECYCLE_CHANGED.version(), capture.param(3));
        assertEquals(ACTOR, capture.param(4));
        assertEquals(AuditActorKind.OPERATOR.databaseValue(), capture.param(5));
        assertEquals("module", capture.param(6));
        assertEquals("orders-1", capture.param(7));
        assertEquals(OPERATION, capture.param(8));
        assertEquals(CORRELATION, capture.param(9));
        assertEquals(AuditEvent.SCHEMA_VERSION, capture.param(10));
        PGobject metadata = assertInstanceOf(PGobject.class, capture.param(11));
        assertEquals("jsonb", metadata.getType());
        assertEquals(event.metadata().encoded(), metadata.getValue());

        assertEquals(event.action().code(), view.actionCode());
        assertEquals(ACTOR, view.actorId());
        assertEquals(AuditActorKind.OPERATOR, view.actorKind());
        assertEquals("orders-1", view.targetId());
        assertEquals(OCCURRED_AT, view.occurredAt());
        assertEquals("committed", view.outcome());
        assertNull(view.tenantId());
    }

    @Test
    void nullInputsAndAControlPlaneCompanyFilterAreRefusedBeforeAnyStatement() {
        Capture capture = new Capture(false);
        JdbcAuditStore store = new JdbcAuditStore();
        AuditQuery companyFiltered =
                new AuditQuery(null, null, null, null, null, null, UUID.randomUUID(), null, null, 10);

        assertThrows(IllegalArgumentException.class, () -> store.appendCritical(null, controlEvent()));
        assertThrows(IllegalArgumentException.class, () -> store.appendCritical(capture.connection, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> store.read(capture.connection, AuditFamily.CONTROL_PLANE, companyFiltered));
        assertEquals(List.of(), capture.statements);
    }

    @Test
    void aFailedInsertIsTranslatedAndTenantEventsRejectNonUserActors() {
        Capture failing = new Capture(true);
        AuditRejectedException failure = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                .appendCritical(failing.connection, controlEvent()));
        assertEquals(AuditErrorCode.AUDIT_PERSISTENCE_FAILED, failure.code());
        assertInstanceOf(SQLException.class, failure.getCause());

        Capture rejected = new Capture(false);
        AuditEvent tenantEvent = new AuditEvent(
                AuditAction.TENANCY_SETTINGS_UPDATED,
                ACTOR,
                AuditActorKind.OPERATOR,
                "settings-1",
                OPERATION,
                CORRELATION,
                TENANT,
                null,
                null,
                SETTINGS_METADATA);
        AuditRejectedException scope = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                .appendCritical(rejected.connection, tenantEvent));
        assertEquals(AuditErrorCode.AUDIT_SCOPE_MISMATCH, scope.code());
        assertEquals(List.of(), rejected.statements);
    }

    private static AuditEvent controlEvent() {
        return new AuditEvent(
                AuditAction.RUNTIME_MODULE_LIFECYCLE_CHANGED,
                ACTOR,
                AuditActorKind.OPERATOR,
                "orders-1",
                OPERATION,
                CORRELATION,
                null,
                null,
                null,
                MODULE_METADATA);
    }

    private static int occurrences(String text, String token) {
        int count = 0;
        for (int index = text.indexOf(token); index >= 0; index = text.indexOf(token, index + token.length())) {
            count++;
        }
        return count;
    }

    private static final class Capture {
        private final List<String> statements = new ArrayList<>();
        private final Map<Integer, Object> params = new LinkedHashMap<>();
        private final Connection connection;

        Capture(boolean failOnQuery) {
            this.connection = (Connection) Proxy.newProxyInstance(
                    JdbcAuditStoreContractTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    new ConnectionHandler(statements, params, failOnQuery));
        }

        Object param(int index) {
            return params.get(index);
        }
    }

    private record ConnectionHandler(List<String> statements, Map<Integer, Object> params, boolean failOnQuery)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws SQLException {
            switch (method.getName()) {
                case "prepareStatement":
                    statements.add((String) arguments[0]);
                    return Proxy.newProxyInstance(
                            JdbcAuditStoreContractTest.class.getClassLoader(),
                            new Class<?>[] {PreparedStatement.class},
                            new StatementHandler(params, failOnQuery));
                case "close":
                    return null;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private record StatementHandler(Map<Integer, Object> params, boolean failOnQuery) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws SQLException {
            switch (method.getName()) {
                case "setObject", "setString", "setInt" -> {
                    params.put((Integer) arguments[0], arguments[1]);
                    return null;
                }
                case "close" -> {
                    return null;
                }
                case "executeQuery" -> {
                    if (failOnQuery) throw new SQLException("down");
                    return Proxy.newProxyInstance(
                            JdbcAuditStoreContractTest.class.getClassLoader(),
                            new Class<?>[] {ResultSet.class},
                            new ResultSetHandler());
                }
                default -> throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private static final class ResultSetHandler implements InvocationHandler {
        private boolean consumed;

        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            switch (method.getName()) {
                case "next":
                    if (consumed) return false;
                    consumed = true;
                    return true;
                case "getObject":
                    return OffsetDateTime.ofInstant(OCCURRED_AT, ZoneOffset.UTC);
                case "close":
                    return null;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }
    }
}
