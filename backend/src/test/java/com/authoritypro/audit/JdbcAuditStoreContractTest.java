package com.authoritypro.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.audit.domain.AttemptReason;
import com.authoritypro.platform.audit.domain.AuditAction;
import com.authoritypro.platform.audit.domain.AuditActorKind;
import com.authoritypro.platform.audit.domain.AuditErrorCode;
import com.authoritypro.platform.audit.domain.AuditEvent;
import com.authoritypro.platform.audit.domain.AuditFamily;
import com.authoritypro.platform.audit.domain.AuditMetadata;
import com.authoritypro.platform.audit.domain.AuditQuery;
import com.authoritypro.platform.audit.domain.AuditRecordView;
import com.authoritypro.platform.audit.domain.AuditRejectedException;
import com.authoritypro.platform.audit.domain.FailedAttempt;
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
    private static final UUID ROW_RECORD = UUID.fromString("30000000-0000-0000-0000-000000000001");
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
        assertTrue(sql.contains("RETURNING occurred_at"));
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
    void aTenantAppendChecksMembershipThenWritesTheTenantColumns() throws SQLException {
        Capture capture = new Capture(false);
        AuditEvent event = tenantEvent(AuditActorKind.USER);

        AuditRecordView view = new JdbcAuditStore().appendCritical(capture.connection, event);

        assertEquals(2, capture.statements.size());
        assertTrue(normalized(capture, 0)
                .contains("SELECT count(*) FROM tenancy.memberships WHERE user_id = ? AND tenant_id = ? AND active"));
        assertEquals(ACTOR, capture.param(0, 1));
        assertEquals(TENANT, capture.param(0, 2));
        String insert = normalized(capture, 1);
        assertTrue(insert.contains("INSERT INTO audit.tenant_records"));
        assertTrue(insert.contains("tenant_id, company_id, site_id"));
        assertTrue(insert.contains("RETURNING occurred_at"));
        assertEquals(14, occurrences(insert, "?"));
        assertEquals(TENANT, capture.param(1, 12));
        assertNull(capture.param(1, 13));
        assertNull(capture.param(1, 14));
        assertEquals(TENANT, view.tenantId());
        assertEquals("committed", view.outcome());
    }

    @Test
    void aTenantAppendRequiresExactlyOneActiveMembership() {
        for (long count : new long[] {0L, 2L}) {
            Capture capture = Capture.membership(count);
            AuditRejectedException failure = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                    .appendCritical(capture.connection, tenantEvent(AuditActorKind.USER)));
            assertEquals(AuditErrorCode.AUDIT_SCOPE_MISMATCH, failure.code());
            assertEquals(1, capture.statements.size());
        }

        Capture failing = new Capture(true);
        AuditRejectedException outage = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                .appendCritical(failing.connection, tenantEvent(AuditActorKind.USER)));
        assertEquals(AuditErrorCode.AUDIT_PERSISTENCE_FAILED, outage.code());
        assertInstanceOf(SQLException.class, outage.getCause());
    }

    @Test
    void recordFailedAttemptWritesTheAttemptAndRefusesANonSingleInsert() {
        Capture capture = new Capture(false);
        UUID attemptId = new JdbcAuditStore()
                .recordFailedAttempt(
                        capture.connection, new FailedAttempt(AttemptReason.INVALID_CREDENTIALS, CORRELATION, "login"));

        assertNotNull(attemptId);
        String sql = normalized(capture, 0);
        assertTrue(sql.contains(
                "INSERT INTO audit.security_attempts (attempt_id, reason_code, correlation_id, source_class)"));
        assertEquals(4, occurrences(sql, "?"));
        assertEquals(attemptId, capture.param(1));
        assertEquals(AttemptReason.INVALID_CREDENTIALS.code(), capture.param(2));
        assertEquals(CORRELATION, capture.param(3));
        assertEquals("login", capture.param(4));

        Capture mismatched = new Capture(false, 0);
        AuditRejectedException failure = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                .recordFailedAttempt(
                        mismatched.connection,
                        new FailedAttempt(AttemptReason.INVALID_CREDENTIALS, CORRELATION, "login")));
        assertEquals(AuditErrorCode.AUDIT_PERSISTENCE_FAILED, failure.code());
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
        AuditEvent tenantEvent = tenantEvent(AuditActorKind.OPERATOR);
        AuditRejectedException scope = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                .appendCritical(rejected.connection, tenantEvent));
        assertEquals(AuditErrorCode.AUDIT_SCOPE_MISMATCH, scope.code());
        assertEquals(List.of(), rejected.statements);
    }

    @Test
    void aTenantReadAppliesTheCursorAndEveryFilterInOrderThenMapsTheRow() throws SQLException {
        Capture capture = Capture.reading(true);
        Instant from = OCCURRED_AT.minusSeconds(3600);
        Instant to = OCCURRED_AT.plusSeconds(60);
        AuditQuery query = new AuditQuery(
                AuditAction.TENANCY_SETTINGS_UPDATED,
                "settings",
                "settings-1",
                ACTOR,
                from,
                to,
                TENANT,
                OCCURRED_AT,
                ROW_RECORD,
                10);

        List<AuditRecordView> records = new JdbcAuditStore().read(capture.connection, AuditFamily.TENANT, query);

        String sql = normalized(capture, 0);
        assertTrue(sql.contains("FROM audit.tenant_records WHERE 1 = 1"));
        assertTrue(sql.contains("AND (occurred_at, record_id) < (?, ?)"));
        assertTrue(sql.contains("AND action_code = ?"));
        assertTrue(sql.contains("AND target_type = ? AND target_id = ?"));
        assertTrue(sql.contains("AND actor_id = ?"));
        assertTrue(sql.contains("AND occurred_at >= ?"));
        assertTrue(sql.contains("AND occurred_at <= ?"));
        assertTrue(sql.contains("AND company_id = ?"));
        assertTrue(sql.contains("ORDER BY occurred_at DESC, record_id DESC LIMIT ?"));
        assertEquals(10, occurrences(sql, "?"));
        assertEquals(OffsetDateTime.ofInstant(OCCURRED_AT, ZoneOffset.UTC), capture.param(1));
        assertEquals(ROW_RECORD, capture.param(2));
        assertEquals(AuditAction.TENANCY_SETTINGS_UPDATED.code(), capture.param(3));
        assertEquals("settings", capture.param(4));
        assertEquals("settings-1", capture.param(5));
        assertEquals(ACTOR, capture.param(6));
        assertEquals(OffsetDateTime.ofInstant(from, ZoneOffset.UTC), capture.param(7));
        assertEquals(OffsetDateTime.ofInstant(to, ZoneOffset.UTC), capture.param(8));
        assertEquals(TENANT, capture.param(9));
        assertEquals(10, capture.param(10));

        AuditRecordView view = records.get(0);
        assertEquals(ROW_RECORD, view.recordId());
        assertEquals(OCCURRED_AT, view.occurredAt());
        assertEquals(AuditAction.TENANCY_SETTINGS_UPDATED.code(), view.actionCode());
        assertEquals(AuditAction.TENANCY_SETTINGS_UPDATED.version(), view.actionVersion());
        assertEquals(ACTOR, view.actorId());
        assertEquals(AuditActorKind.USER, view.actorKind());
        assertEquals("settings", view.targetType());
        assertEquals("settings-1", view.targetId());
        assertEquals(OPERATION, view.operationId());
        assertEquals(CORRELATION, view.correlationId());
        assertEquals(AuditEvent.SCHEMA_VERSION, view.schemaVersion());
        assertEquals(SETTINGS_METADATA.encoded(), view.metadata());
        assertEquals("committed", view.outcome());
        assertEquals(TENANT, view.tenantId());
        assertNull(view.companyId());
        assertNull(view.siteId());
    }

    @Test
    void aControlPlaneReadLeavesTheTenantColumnsNull() throws SQLException {
        Capture capture = Capture.reading(false);

        List<AuditRecordView> records =
                new JdbcAuditStore().read(capture.connection, AuditFamily.CONTROL_PLANE, AuditQuery.firstPage(5));

        String sql = normalized(capture, 0);
        assertTrue(sql.contains("NULL::uuid, NULL::uuid, NULL::uuid FROM audit.control_plane_records WHERE 1 = 1"));
        assertEquals(1, occurrences(sql, "?"));
        assertEquals(5, capture.param(1));
        AuditRecordView view = records.get(0);
        assertEquals(AuditActorKind.OPERATOR, view.actorKind());
        assertNull(view.tenantId());
        assertNull(view.companyId());
        assertNull(view.siteId());
    }

    @Test
    void aReadFailureIsTranslatedAndNullReadInputsAreRefused() {
        Capture failing = new Capture(true);
        AuditRejectedException failure = assertThrows(AuditRejectedException.class, () -> new JdbcAuditStore()
                .read(failing.connection, AuditFamily.TENANT, AuditQuery.firstPage(5)));
        assertEquals(AuditErrorCode.AUDIT_PERSISTENCE_FAILED, failure.code());
        assertInstanceOf(SQLException.class, failure.getCause());

        JdbcAuditStore store = new JdbcAuditStore();
        assertThrows(
                IllegalArgumentException.class, () -> store.read(null, AuditFamily.TENANT, AuditQuery.firstPage(5)));
        assertThrows(
                IllegalArgumentException.class, () -> store.read(failing.connection, null, AuditQuery.firstPage(5)));
        assertThrows(IllegalArgumentException.class, () -> store.read(failing.connection, AuditFamily.TENANT, null));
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

    private static AuditEvent tenantEvent(AuditActorKind actorKind) {
        return new AuditEvent(
                AuditAction.TENANCY_SETTINGS_UPDATED,
                ACTOR,
                actorKind,
                "settings-1",
                OPERATION,
                CORRELATION,
                TENANT,
                null,
                null,
                SETTINGS_METADATA);
    }

    private static String normalized(Capture capture, int index) {
        return capture.statements.get(index).replaceAll("\\s+", " ");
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
        private final List<Map<Integer, Object>> statementParams = new ArrayList<>();
        private final Map<Integer, Object> params = new LinkedHashMap<>();
        private final Connection connection;

        Capture(boolean failOnQuery) {
            this(failOnQuery, 1);
        }

        Capture(boolean failOnQuery, int updateCount) {
            this(failOnQuery, updateCount, false, 1L);
        }

        static Capture reading(boolean tenantRow) {
            return new Capture(false, 1, tenantRow, 1L);
        }

        static Capture membership(long count) {
            return new Capture(false, 1, false, count);
        }

        private Capture(boolean failOnQuery, int updateCount, boolean tenantRow, long membershipCount) {
            this.connection = (Connection) Proxy.newProxyInstance(
                    JdbcAuditStoreContractTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    new ConnectionHandler(
                            statements, statementParams, params, failOnQuery, updateCount, tenantRow, membershipCount));
        }

        Object param(int index) {
            return params.get(index);
        }

        Object param(int statement, int index) {
            return statementParams.get(statement).get(index);
        }
    }

    private record ConnectionHandler(
            List<String> statements,
            List<Map<Integer, Object>> statementParams,
            Map<Integer, Object> params,
            boolean failOnQuery,
            int updateCount,
            boolean tenantRow,
            long membershipCount)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws SQLException {
            switch (method.getName()) {
                case "prepareStatement":
                    statements.add((String) arguments[0]);
                    Map<Integer, Object> statement = new LinkedHashMap<>();
                    statementParams.add(statement);
                    return Proxy.newProxyInstance(
                            JdbcAuditStoreContractTest.class.getClassLoader(),
                            new Class<?>[] {PreparedStatement.class},
                            new StatementHandler(
                                    statement, params, failOnQuery, updateCount, tenantRow, membershipCount));
                case "close":
                    return null;
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private record StatementHandler(
            Map<Integer, Object> statement,
            Map<Integer, Object> params,
            boolean failOnQuery,
            int updateCount,
            boolean tenantRow,
            long membershipCount)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws SQLException {
            switch (method.getName()) {
                case "setObject", "setString", "setInt" -> {
                    statement.put((Integer) arguments[0], arguments[1]);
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
                            new ResultSetHandler(tenantRow, membershipCount));
                }
                case "executeUpdate" -> {
                    if (failOnQuery) throw new SQLException("down");
                    return updateCount;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private static final class ResultSetHandler implements InvocationHandler {
        private final boolean tenantRow;
        private final long membershipCount;
        private boolean consumed;

        ResultSetHandler(boolean tenantRow, long membershipCount) {
            this.tenantRow = tenantRow;
            this.membershipCount = membershipCount;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            return switch (method.getName()) {
                case "next" -> {
                    if (consumed) yield false;
                    consumed = true;
                    yield true;
                }
                case "getObject" -> {
                    if (arguments.length > 1 && arguments[1] == UUID.class) {
                        yield uuid((Integer) arguments[0]);
                    }
                    yield OffsetDateTime.ofInstant(OCCURRED_AT, ZoneOffset.UTC);
                }
                case "getString" -> string((Integer) arguments[0]);
                case "getInt" -> integer((Integer) arguments[0]);
                case "getLong" -> membershipCount;
                case "close" -> null;
                default -> throw new UnsupportedOperationException(method.getName());
            };
        }

        private Object uuid(int column) {
            return switch (column) {
                case 1 -> ROW_RECORD;
                case 5 -> ACTOR;
                case 9 -> OPERATION;
                case 10 -> CORRELATION;
                case 14 -> tenantRow ? TENANT : null;
                default -> null;
            };
        }

        private String string(int column) {
            return switch (column) {
                case 3 -> AuditAction.TENANCY_SETTINGS_UPDATED.code();
                case 6 -> tenantRow ? AuditActorKind.USER.databaseValue() : AuditActorKind.OPERATOR.databaseValue();
                case 7 -> "settings";
                case 8 -> "settings-1";
                case 12 -> SETTINGS_METADATA.encoded();
                case 13 -> "committed";
                default -> null;
            };
        }

        private int integer(int column) {
            return switch (column) {
                case 4 -> AuditAction.TENANCY_SETTINGS_UPDATED.version();
                case 11 -> AuditEvent.SCHEMA_VERSION;
                default -> 0;
            };
        }
    }
}
