package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CommandExecutionResult;
import com.authoritypro.platform.runtime.domain.CommandFingerprint;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyException;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyPolicy;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRequest;
import com.authoritypro.platform.runtime.domain.CommandResult;
import com.authoritypro.platform.runtime.domain.CommandScope;
import com.authoritypro.platform.runtime.domain.IdempotencyErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcCommandIdempotency;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcRuntimeScheduler;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

class RuntimeP2JdbcContractTest {
    private static final UUID TENANT = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID COMPANY = UUID.fromString("10000000-0000-4000-8000-000000000002");
    private static final UUID SITE = UUID.fromString("10000000-0000-4000-8000-000000000003");
    private static final UUID ACTOR = UUID.fromString("10000000-0000-4000-8000-000000000004");
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");
    private static final String CONTRACT = "tenancy.task.create";
    private static final String KEY = "command-key-0001";
    private static final String FINGERPRINT =
            CommandFingerprint.compute(CommandScope.ofTenant(TENANT), CONTRACT, 1, "{\"name\":\"task\"}");
    private static final CommandIdempotencyPolicy POLICY = CommandIdempotencyPolicy.PRODUCTION;

    @Test
    void firstExecutionCommitsClaimEffectsAndMinimalResultOnOneTransaction() {
        ScriptedDatabase database = new ScriptedDatabase();
        List<Connection> effectConnections = new ArrayList<>();
        CommandIdempotencyRequest request = request(CommandScope.ofTenant(TENANT));
        CommandExecutionResult result = new JdbcCommandIdempotency(database.dataSource(), POLICY)
                .execute(request, connection -> true, connection -> {
                    effectConnections.add(connection);
                    return new CommandResult("command:result-1", 4);
                });

        assertEquals("command:result-1", result.resultReference());
        assertEquals(4, result.resultRevision());
        assertFalse(result.replayed());
        assertEquals(1, effectConnections.size());
        assertEquals(List.of("SET_CONTEXT", "DELETE_EXPIRED", "INSERT_CLAIM", "COMPLETE"), database.kinds());
        Map<Integer, Object> insert = database.params.get(2);
        assertEquals(TENANT, insert.get(1));
        assertEquals(ACTOR, insert.get(2));
        assertEquals(CONTRACT, insert.get(3));
        assertEquals(1, insert.get(4));
        assertEquals(KEY, insert.get(5));
        assertEquals(null, insert.get(6));
        assertEquals(null, insert.get(7));
        assertEquals(FINGERPRINT, insert.get(8));
        assertEquals(Timestamp.from(NOW), insert.get(9));
        assertEquals(Timestamp.from(NOW.plus(Duration.ofHours(24))), insert.get(10));
        Map<Integer, Object> complete = database.params.get(3);
        assertEquals("command:result-1", complete.get(1));
        assertEquals(4L, complete.get(2));
        assertEquals(Timestamp.from(NOW), complete.get(3));
        assertTrue(database.committed);
        assertFalse(database.rolledBack);
        assertTrue(database.closed);
    }

    @Test
    void completedReplayReturnsTheCommittedResultWithoutEffects() {
        ScriptedDatabase database = new ScriptedDatabase();
        database.updateResults = new ArrayDeque<>(List.of(0, 0));
        database.queryRows.add(List.of(row(
                "command_version",
                1,
                "company_id",
                null,
                "site_id",
                null,
                "request_fingerprint",
                FINGERPRINT,
                "status",
                "COMPLETED",
                "result_reference",
                "command:result-1",
                "result_revision",
                4L)));
        List<Connection> effects = new ArrayList<>();
        CommandExecutionResult result = new JdbcCommandIdempotency(database.dataSource(), POLICY)
                .execute(request(CommandScope.ofTenant(TENANT)), connection -> true, connection -> {
                    effects.add(connection);
                    return new CommandResult("should-not-run", 1);
                });

        assertEquals("command:result-1", result.resultReference());
        assertEquals(4, result.resultRevision());
        assertTrue(result.replayed());
        assertTrue(effects.isEmpty());
        assertEquals(List.of("SET_CONTEXT", "DELETE_EXPIRED", "INSERT_CLAIM", "READ_RECORD"), database.kinds());
        assertTrue(database.committed);
    }

    @Test
    void sameKeyWithDifferentRequestFailsWithConflictAndCountsContractMetric() {
        CommandIdempotencyRequest base = request(CommandScope.ofTenant(TENANT));
        List<Map<String, Object>> variants = List.of(
                row(
                        "command_version",
                        2,
                        "company_id",
                        null,
                        "site_id",
                        null,
                        "request_fingerprint",
                        FINGERPRINT,
                        "status",
                        "COMPLETED",
                        "result_reference",
                        "r",
                        "result_revision",
                        1L),
                row(
                        "command_version",
                        1,
                        "company_id",
                        COMPANY,
                        "site_id",
                        null,
                        "request_fingerprint",
                        FINGERPRINT,
                        "status",
                        "COMPLETED",
                        "result_reference",
                        "r",
                        "result_revision",
                        1L),
                row(
                        "command_version",
                        1,
                        "company_id",
                        null,
                        "site_id",
                        null,
                        "request_fingerprint",
                        "0".repeat(64),
                        "status",
                        "COMPLETED",
                        "result_reference",
                        "r",
                        "result_revision",
                        1L));
        for (Map<String, Object> stored : variants) {
            SimpleMeterRegistry registry = new SimpleMeterRegistry();
            RuntimeMetrics metrics = new RuntimeMetrics(registry);
            ScriptedDatabase database = new ScriptedDatabase();
            database.updateResults = new ArrayDeque<>(List.of(0, 0));
            database.queryRows.add(List.of(stored));
            CommandIdempotencyException conflict =
                    assertThrows(CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(
                                    database.dataSource(), POLICY, metrics)
                            .execute(base, connection -> true, connection -> new CommandResult("result:1", 1)));
            assertEquals(IdempotencyErrorCode.IDEMPOTENCY_CONFLICT, conflict.code());
            assertEquals(
                    1.0,
                    registry.find("authority.runtime.idempotency.conflicts")
                            .tag("contract", CONTRACT)
                            .counter()
                            .count());
            assertTrue(database.rolledBack);
        }
    }

    @Test
    void missingOrInProgressRecordFailsClosedAsResultUnavailable() {
        for (List<Map<String, Object>> rows : List.of(
                List.<Map<String, Object>>of(),
                List.of(row(
                        "command_version",
                        1,
                        "company_id",
                        null,
                        "site_id",
                        null,
                        "request_fingerprint",
                        FINGERPRINT,
                        "status",
                        "IN_PROGRESS",
                        "result_reference",
                        null,
                        "result_revision",
                        null)))) {
            ScriptedDatabase database = new ScriptedDatabase();
            database.updateResults = new ArrayDeque<>(List.of(0, 0));
            database.queryRows.add(rows);
            CommandIdempotencyException unavailable = assertThrows(
                    CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(database.dataSource(), POLICY)
                            .execute(
                                    request(CommandScope.ofTenant(TENANT)),
                                    connection -> true,
                                    connection -> new CommandResult("result:1", 1)));
            assertEquals(IdempotencyErrorCode.IDEMPOTENCY_RESULT_UNAVAILABLE, unavailable.code());
            assertTrue(database.rolledBack);
        }
    }

    @Test
    void authorizationDenialHappensBeforeLookupAndReplay() {
        ScriptedDatabase database = new ScriptedDatabase();
        List<Connection> effects = new ArrayList<>();
        CommandIdempotencyException denied = assertThrows(
                CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(database.dataSource(), POLICY)
                        .execute(request(CommandScope.ofTenant(TENANT)), connection -> false, connection -> {
                            effects.add(connection);
                            return new CommandResult("result:1", 1);
                        }));
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_AUTHORIZATION_DENIED, denied.code());
        assertEquals(List.of("SET_CONTEXT"), database.kinds());
        assertTrue(effects.isEmpty());
        assertTrue(database.rolledBack);
    }

    @Test
    void rollbackReleasesClaimWhenEffectsFailOrReturnNull() {
        ScriptedDatabase failing = new ScriptedDatabase();
        IllegalStateException sentinel = new IllegalStateException("domain failure");
        IllegalStateException propagated =
                assertThrows(IllegalStateException.class, () -> new JdbcCommandIdempotency(failing.dataSource(), POLICY)
                        .execute(request(CommandScope.ofTenant(TENANT)), connection -> true, connection -> {
                            throw sentinel;
                        }));
        assertEquals(sentinel, propagated);
        assertEquals(List.of("SET_CONTEXT", "DELETE_EXPIRED", "INSERT_CLAIM"), failing.kinds());
        assertTrue(failing.rolledBack);
        assertFalse(failing.committed);

        ScriptedDatabase nullResult = new ScriptedDatabase();
        CommandIdempotencyException invalid = assertThrows(
                CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(nullResult.dataSource(), POLICY)
                        .execute(request(CommandScope.ofTenant(TENANT)), connection -> true, connection -> null));
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_INPUT_INVALID, invalid.code());
        assertTrue(nullResult.rolledBack);
    }

    @Test
    void sqlFailuresAndIncompleteCompletionTranslateToPersistenceFailure() {
        ScriptedDatabase insertFailure = new ScriptedDatabase();
        insertFailure.failOnSql = "INSERT INTO runtime.command_idempotency";
        CommandIdempotencyException failed = assertThrows(
                CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(insertFailure.dataSource(), POLICY)
                        .execute(
                                request(CommandScope.ofTenant(TENANT)),
                                connection -> true,
                                connection -> new CommandResult("result:1", 1)));
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_PERSISTENCE_FAILED, failed.code());
        assertInstanceOf(SQLException.class, failed.getCause());
        assertTrue(insertFailure.rolledBack);

        ScriptedDatabase zeroComplete = new ScriptedDatabase();
        zeroComplete.updateResults = new ArrayDeque<>(List.of(0, 1, 0));
        CommandIdempotencyException incomplete = assertThrows(
                CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(zeroComplete.dataSource(), POLICY)
                        .execute(
                                request(CommandScope.ofTenant(TENANT)),
                                connection -> true,
                                connection -> new CommandResult("result:1", 1)));
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_PERSISTENCE_FAILED, incomplete.code());
        assertTrue(zeroComplete.rolledBack);

        ScriptedDatabase ambient = new ScriptedDatabase();
        ambient.autoCommit = false;
        CommandIdempotencyException refused = assertThrows(
                CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(ambient.dataSource(), POLICY)
                        .execute(
                                request(CommandScope.ofTenant(TENANT)),
                                connection -> true,
                                connection -> new CommandResult("result:1", 1)));
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_PERSISTENCE_FAILED, refused.code());
        assertTrue(ambient.closed);
        assertFalse(ambient.rolledBack);
    }

    @Test
    void commandIdempotencyValidatesConstructorAndArguments() {
        ScriptedDatabase database = new ScriptedDatabase();
        CommandIdempotencyRequest request = request(CommandScope.ofTenant(TENANT));
        assertThrows(CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(null, POLICY));
        assertThrows(CommandIdempotencyException.class, () -> new JdbcCommandIdempotency(database.dataSource(), null));
        JdbcCommandIdempotency adapter = new JdbcCommandIdempotency(database.dataSource(), POLICY);
        assertThrows(
                CommandIdempotencyException.class, () -> adapter.execute(null, connection -> true, connection -> null));
        assertThrows(CommandIdempotencyException.class, () -> adapter.execute(request, null, connection -> null));
        assertThrows(CommandIdempotencyException.class, () -> adapter.execute(request, connection -> true, null));
        assertEquals(List.of(), database.kinds());
    }

    @Test
    void schedulerMetadataReadsLockRegistersAndRefreshesTheMinimalScheduleRow() {
        JdbcRuntimeScheduler scheduler = new JdbcRuntimeScheduler();
        ScriptedDatabase scan = new ScriptedDatabase();
        scan.queryRows.add(List.of(Map.of("tenant_id", TENANT), Map.of("tenant_id", UUID.randomUUID())));
        List<UUID> tenants = assertDoesNotThrowScheduler(() -> scheduler.dueTenants(scan.connection(), NOW, 20));
        assertEquals(2, tenants.size());
        assertEquals(TENANT, tenants.get(0));
        assertTrue(scan.statements.get(0).contains("SELECT tenant_id FROM runtime.work_schedule"));
        assertEquals(Timestamp.from(NOW), scan.params.get(0).get(1));
        assertEquals(20, scan.params.get(0).get(2));

        ScriptedDatabase lock = new ScriptedDatabase();
        lock.queryRows.add(List.of(row("next_due_at", Timestamp.from(NOW.minusSeconds(3)), "due", true)));
        Optional<Instant> due = assertDoesNotThrowScheduler(() -> scheduler.lockDue(lock.connection(), TENANT, NOW));
        assertEquals(Optional.of(NOW.minusSeconds(3)), due);
        assertTrue(lock.statements.get(0).contains("FOR UPDATE SKIP LOCKED"));

        ScriptedDatabase notDue = new ScriptedDatabase();
        notDue.queryRows.add(List.of(row("next_due_at", Timestamp.from(NOW.plusSeconds(3)), "due", false)));
        assertEquals(
                Optional.empty(),
                assertDoesNotThrowScheduler(() -> scheduler.lockDue(notDue.connection(), TENANT, NOW)));
        ScriptedDatabase missing = new ScriptedDatabase();
        assertEquals(
                Optional.empty(),
                assertDoesNotThrowScheduler(() -> scheduler.lockDue(missing.connection(), TENANT, NOW)));

        ScriptedDatabase register = new ScriptedDatabase();
        assertDoesNotThrowScheduler(() -> {
            scheduler.register(register.connection(), TENANT, NOW);
            return null;
        });
        assertTrue(register.statements.get(0).contains("INSERT INTO runtime.work_schedule"));
        assertTrue(
                register.statements.get(0).contains("LEAST(runtime.work_schedule.next_due_at, EXCLUDED.next_due_at)"));
        assertEquals(TENANT, register.params.get(0).get(1));
        assertEquals(Timestamp.from(NOW), register.params.get(0).get(2));

        ScriptedDatabase refresh = new ScriptedDatabase();
        assertDoesNotThrowScheduler(() -> {
            scheduler.refresh(refresh.connection(), TENANT, OutboxPolicy.PRODUCTION);
            return null;
        });
        assertTrue(refresh.statements.get(0).contains("UPDATE runtime.work_schedule"));
        assertTrue(refresh.statements.get(0).contains("runtime.workflow_instance"));
        assertEquals(8, refresh.params.get(0).get(1));
        assertEquals(TENANT, refresh.params.get(0).get(2));

        ScriptedDatabase zero = new ScriptedDatabase();
        zero.updateResults = new ArrayDeque<>(List.of(0));
        SQLException mismatch =
                assertThrows(SQLException.class, () -> scheduler.register(zero.connection(), TENANT, NOW));
        assertEquals("Missing schedule upsert result", mismatch.getMessage());
    }

    @Test
    void schedulerRejectsInvalidInputsBeforeAnyStatement() {
        JdbcRuntimeScheduler scheduler = new JdbcRuntimeScheduler();
        ScriptedDatabase database = new ScriptedDatabase();
        assertThrows(OutboxRejectedException.class, () -> scheduler.dueTenants(null, NOW, 20));
        assertThrows(OutboxRejectedException.class, () -> scheduler.dueTenants(database.connection(), null, 20));
        assertThrows(OutboxRejectedException.class, () -> scheduler.dueTenants(database.connection(), NOW, 0));
        assertThrows(OutboxRejectedException.class, () -> scheduler.lockDue(null, TENANT, NOW));
        assertThrows(OutboxRejectedException.class, () -> scheduler.lockDue(database.connection(), null, NOW));
        assertThrows(OutboxRejectedException.class, () -> scheduler.lockDue(database.connection(), TENANT, null));
        assertThrows(OutboxRejectedException.class, () -> scheduler.register(null, TENANT, NOW));
        assertThrows(OutboxRejectedException.class, () -> scheduler.register(database.connection(), null, NOW));
        assertThrows(OutboxRejectedException.class, () -> scheduler.register(database.connection(), TENANT, null));
        assertThrows(OutboxRejectedException.class, () -> scheduler.refresh(null, TENANT, OutboxPolicy.PRODUCTION));
        assertThrows(
                OutboxRejectedException.class,
                () -> scheduler.refresh(database.connection(), null, OutboxPolicy.PRODUCTION));
        assertThrows(OutboxRejectedException.class, () -> scheduler.refresh(database.connection(), TENANT, null));
        assertEquals(List.of(), database.kinds());
    }

    private static CommandIdempotencyRequest request(CommandScope scope) {
        return new CommandIdempotencyRequest(scope, ACTOR, CONTRACT, 1, KEY, FINGERPRINT, NOW);
    }

    private static Map<String, Object> row(Object... keyValues) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            row.put((String) keyValues[index], keyValues[index + 1]);
        }
        return row;
    }

    @FunctionalInterface
    private interface SchedulerCall<T> {
        T run() throws SQLException;
    }

    private static <T> T assertDoesNotThrowScheduler(SchedulerCall<T> call) {
        try {
            return call.run();
        } catch (SQLException failure) {
            throw new AssertionError("Unexpected SQL failure", failure);
        }
    }

    private static final class ScriptedDatabase {
        private final List<String> statements = new ArrayList<>();
        private final List<Map<Integer, Object>> params = new ArrayList<>();
        private Deque<Integer> updateResults = new ArrayDeque<>();
        private final Deque<List<Map<String, Object>>> queryRows = new ArrayDeque<>();
        private boolean autoCommit = true;
        private boolean committed;
        private boolean rolledBack;
        private boolean closed;
        private String failOnSql;

        DataSource dataSource() {
            return (DataSource) Proxy.newProxyInstance(
                    RuntimeP2JdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {DataSource.class},
                    (proxy, method, arguments) -> {
                        if ("getConnection".equals(method.getName())) return connection();
                        if ("toString".equals(method.getName())) return "scripted-datasource";
                        if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                        if ("equals".equals(method.getName())) return proxy == arguments[0];
                        throw new UnsupportedOperationException(method.getName());
                    });
        }

        List<String> kinds() {
            return statements.stream().map(ScriptedDatabase::kind).toList();
        }

        private static String kind(String sql) {
            if (sql.contains("set_config")) return "SET_CONTEXT";
            if (sql.contains("DELETE FROM runtime.command_idempotency")) return "DELETE_EXPIRED";
            if (sql.contains("INSERT INTO runtime.command_idempotency")) return "INSERT_CLAIM";
            if (sql.contains("SELECT command_version")) return "READ_RECORD";
            if (sql.contains("UPDATE runtime.command_idempotency")) return "COMPLETE";
            return sql;
        }

        Connection connection() {
            return (Connection) Proxy.newProxyInstance(
                    RuntimeP2JdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    new ConnectionHandler(this));
        }
    }

    private record ConnectionHandler(ScriptedDatabase state) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            switch (method.getName()) {
                case "getAutoCommit" -> {
                    return state.autoCommit;
                }
                case "setAutoCommit" -> {
                    state.autoCommit = (Boolean) arguments[0];
                    return null;
                }
                case "prepareStatement" -> {
                    String sql = (String) arguments[0];
                    state.statements.add(sql);
                    Map<Integer, Object> statementParams = new LinkedHashMap<>();
                    state.params.add(statementParams);
                    return Proxy.newProxyInstance(
                            RuntimeP2JdbcContractTest.class.getClassLoader(),
                            new Class<?>[] {PreparedStatement.class},
                            new StatementHandler(sql, statementParams, state));
                }
                case "commit" -> {
                    state.committed = true;
                    return null;
                }
                case "rollback" -> {
                    state.rolledBack = true;
                    return null;
                }
                case "close" -> {
                    state.closed = true;
                    return null;
                }
                case "toString" -> {
                    return "scripted-connection";
                }
                case "hashCode" -> {
                    return System.identityHashCode(proxy);
                }
                case "equals" -> {
                    return proxy == arguments[0];
                }
                default -> throw new UnsupportedOperationException(method.getName());
            }
        }
    }

    private record StatementHandler(String sql, Map<Integer, Object> params, ScriptedDatabase state)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            switch (method.getName()) {
                case "setObject", "setString", "setInt", "setLong", "setTimestamp" -> {
                    params.put((Integer) arguments[0], arguments[1]);
                    return null;
                }
                case "execute" -> {
                    return true;
                }
                case "executeUpdate" -> {
                    if (state.failOnSql != null && sql.contains(state.failOnSql)) {
                        throw new SQLException("update failed");
                    }
                    Integer next = state.updateResults.pollFirst();
                    return next == null ? 1 : next;
                }
                case "executeQuery" -> {
                    if (state.failOnSql != null && sql.contains(state.failOnSql)) {
                        throw new SQLException("query failed");
                    }
                    List<Map<String, Object>> rows =
                            state.queryRows.isEmpty() ? List.of() : state.queryRows.pollFirst();
                    return resultSet(rows);
                }
                case "close" -> {
                    return null;
                }
                case "toString" -> {
                    return "scripted-statement";
                }
                case "hashCode" -> {
                    return System.identityHashCode(proxy);
                }
                case "equals" -> {
                    return proxy == arguments[0];
                }
                default -> throw new UnsupportedOperationException(method.getName());
            }
        }

        private static ResultSet resultSet(List<Map<String, Object>> rows) {
            final int[] index = {-1};
            final boolean[] lastWasNull = {false};
            return (ResultSet) Proxy.newProxyInstance(
                    RuntimeP2JdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {ResultSet.class},
                    (proxy, method, arguments) -> {
                        switch (method.getName()) {
                            case "next" -> {
                                index[0]++;
                                return index[0] < rows.size();
                            }
                            case "getString" -> {
                                Object value = value(rows, index[0], arguments[0]);
                                lastWasNull[0] = value == null;
                                return value == null ? null : value.toString();
                            }
                            case "getInt" -> {
                                Object value = value(rows, index[0], arguments[0]);
                                lastWasNull[0] = value == null;
                                return value == null ? 0 : ((Number) value).intValue();
                            }
                            case "getLong" -> {
                                Object value = value(rows, index[0], arguments[0]);
                                lastWasNull[0] = value == null;
                                return value == null ? 0L : ((Number) value).longValue();
                            }
                            case "getBoolean" -> {
                                Object value = value(rows, index[0], arguments[0]);
                                lastWasNull[0] = value == null;
                                return Boolean.TRUE.equals(value);
                            }
                            case "getTimestamp" -> {
                                Object value = value(rows, index[0], arguments[0]);
                                lastWasNull[0] = value == null;
                                if (value == null) return null;
                                return value instanceof Timestamp timestamp
                                        ? timestamp
                                        : Timestamp.from((Instant) value);
                            }
                            case "getObject" -> {
                                Object value = value(rows, index[0], arguments[0]);
                                lastWasNull[0] = value == null;
                                return value;
                            }
                            case "wasNull" -> {
                                return lastWasNull[0];
                            }
                            case "close" -> {
                                return null;
                            }
                            case "toString" -> {
                                return "scripted-result-set";
                            }
                            case "hashCode" -> {
                                return System.identityHashCode(proxy);
                            }
                            case "equals" -> {
                                return proxy == arguments[0];
                            }
                            default -> throw new UnsupportedOperationException(method.getName());
                        }
                    });
        }

        private static Object value(List<Map<String, Object>> rows, int index, Object column) {
            Map<String, Object> row = rows.get(index);
            if (column instanceof Integer position) {
                return new ArrayList<>(row.values()).get(position - 1);
            }
            return row.get(column.toString());
        }
    }
}
