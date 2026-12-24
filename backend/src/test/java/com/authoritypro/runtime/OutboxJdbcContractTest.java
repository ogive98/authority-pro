package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.InboxEffects;
import com.authoritypro.platform.runtime.application.PublicationReceipt;
import com.authoritypro.platform.runtime.domain.InboxOutcome;
import com.authoritypro.platform.runtime.domain.OutboxConsumerException;
import com.authoritypro.platform.runtime.domain.OutboxConsumerRegistry;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxMessage;
import com.authoritypro.platform.runtime.domain.OutboxRegistration;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcConsumerInbox;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcOutboxPublisher;
import com.authoritypro.platform.runtime.infrastructure.persistence.OutboxTransactions;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

class OutboxJdbcContractTest {
    private static final UUID TENANT = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID ACTOR = UUID.fromString("10000000-0000-4000-8000-000000000002");
    private static final UUID EVENT = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID CORRELATION = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID CAUSATION = UUID.fromString("30000000-0000-4000-8000-000000000002");
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");
    private static final OutboxConsumerRegistry REGISTRY = OutboxConsumerRegistry.of(List.of(
            new OutboxRegistration("projection", "settings.changed", 1),
            new OutboxRegistration("audit", "settings.changed", 1),
            new OutboxRegistration("solo", "solo.changed", 1)));

    @Test
    void publisherWritesIntentDeliveriesAndScheduleOnTheCallerConnectionWithoutCommit() throws SQLException {
        ScriptedConnection script = new ScriptedConnection();
        PublicationReceipt receipt =
                new JdbcOutboxPublisher(REGISTRY).publish(script.connection, TENANT, message("settings.changed"), NOW);

        assertEquals(4, script.statements.size());
        String eventSql = normalized(script, 0);
        assertTrue(eventSql.contains("INSERT INTO runtime.outbox_event"));
        assertTrue(eventSql.contains("tenant_id, event_id, producer, event_type, event_version"));
        assertEquals(13, occurrences(eventSql, "?"));
        assertEquals(TENANT, script.param(0, 1));
        assertEquals(receipt.eventId(), script.param(0, 2));
        assertEquals("settings", script.param(0, 3));
        assertEquals("settings.changed", script.param(0, 4));
        assertEquals(1, script.param(0, 5));
        assertEquals("settings", script.param(0, 6));
        assertEquals("aggregate-1", script.param(0, 7));
        assertEquals(Long.valueOf(1L), script.param(0, 8));
        assertEquals("{\"value\":\"on\"}", script.param(0, 9));
        assertEquals(Timestamp.from(NOW), script.param(0, 10));
        assertEquals(CORRELATION, script.param(0, 11));
        assertEquals(CAUSATION, script.param(0, 12));
        assertEquals(Timestamp.from(NOW), script.param(0, 13));

        for (int index = 1; index <= 2; index++) {
            String deliverySql = normalized(script, index);
            assertTrue(deliverySql.contains("INSERT INTO runtime.outbox_delivery"));
            assertTrue(deliverySql.contains("'PENDING', 0, 0"));
            assertEquals(5, occurrences(deliverySql, "?"));
            assertEquals(TENANT, script.param(index, 1));
            assertEquals(index == 1 ? "projection" : "audit", script.param(index, 2));
            assertEquals(receipt.eventId(), script.param(index, 3));
            assertEquals(Timestamp.from(NOW), script.param(index, 4));
            assertEquals(Timestamp.from(NOW), script.param(index, 5));
        }
        String scheduleSql = normalized(script, 3);
        assertTrue(scheduleSql.contains("INSERT INTO runtime.work_schedule"));
        assertTrue(scheduleSql.contains("LEAST(runtime.work_schedule.next_due_at, EXCLUDED.next_due_at)"));
        assertEquals(TENANT, script.param(3, 1));
        assertEquals(Timestamp.from(NOW), script.param(3, 2));
        assertEquals(List.of("projection", "audit"), receipt.consumers());
        assertThrows(
                UnsupportedOperationException.class, () -> receipt.consumers().add("x"));
        assertFalse(script.committed);
        assertFalse(script.rolledBack);
        assertFalse(script.closed);
    }

    @Test
    void publisherRefusesUnknownContractsAndInvalidInputsBeforeAnyStatement() {
        ScriptedConnection script = new ScriptedConnection();
        JdbcOutboxPublisher publisher = new JdbcOutboxPublisher(REGISTRY);
        OutboxRejectedException unknown = assertThrows(
                OutboxRejectedException.class,
                () -> publisher.publish(script.connection, TENANT, message("unknown.type"), NOW));
        assertEquals(OutboxErrorCode.OUTBOX_CONSUMER_UNREGISTERED, unknown.code());
        assertEquals(List.of(), script.statements);
        ScriptedConnection clean = new ScriptedConnection();
        assertThrows(OutboxRejectedException.class, () -> new JdbcOutboxPublisher(null));
        assertThrows(
                OutboxRejectedException.class, () -> publisher.publish(null, TENANT, message("settings.changed"), NOW));
        assertThrows(OutboxRejectedException.class, () -> publisher.publish(clean.connection, TENANT, null, NOW));
        assertThrows(
                OutboxRejectedException.class,
                () -> publisher.publish(clean.connection, null, message("settings.changed"), NOW));
        assertThrows(
                OutboxRejectedException.class,
                () -> publisher.publish(clean.connection, TENANT, message("settings.changed"), null));
        assertEquals(List.of(), clean.statements);
    }

    @Test
    void publisherTranslatesDatabaseFailuresAndStopsPartialWrites() {
        ScriptedConnection failing = new ScriptedConnection();
        failing.failOnPrepare = true;
        OutboxRejectedException outage =
                assertThrows(OutboxRejectedException.class, () -> new JdbcOutboxPublisher(REGISTRY)
                        .publish(failing.connection, TENANT, message("settings.changed"), NOW));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, outage.code());
        assertInstanceOf(SQLException.class, outage.getCause());

        ScriptedConnection zeroUpdate = new ScriptedConnection();
        zeroUpdate.updateResults = new ArrayDeque<>(List.of(1, 0));
        OutboxRejectedException mismatch =
                assertThrows(OutboxRejectedException.class, () -> new JdbcOutboxPublisher(REGISTRY)
                        .publish(zeroUpdate.connection, TENANT, message("settings.changed"), NOW));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, mismatch.code());
        assertEquals(2, zeroUpdate.statements.size());

        ScriptedConnection zeroSchedule = new ScriptedConnection();
        zeroSchedule.updateResults = new ArrayDeque<>(List.of(1, 1, 1, 0));
        OutboxRejectedException scheduleMismatch =
                assertThrows(OutboxRejectedException.class, () -> new JdbcOutboxPublisher(REGISTRY)
                        .publish(zeroSchedule.connection, TENANT, message("settings.changed"), NOW));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, scheduleMismatch.code());
        assertEquals(4, zeroSchedule.statements.size());
    }

    @Test
    void inboxAppliesReceiptAndEffectsOnTheSameConnectionOnce() {
        ScriptedConnection script = new ScriptedConnection();
        List<Connection> effectConnections = new ArrayList<>();
        JdbcConsumerInbox inbox = new JdbcConsumerInbox();

        InboxOutcome first = inbox.consume(
                script.connection, TENANT, "projection", EVENT, NOW, connection -> effectConnections.add(connection));

        assertEquals(InboxOutcome.APPLIED, first);
        assertEquals(1, script.statements.size());
        String sql = normalized(script, 0);
        assertTrue(sql.contains("INSERT INTO runtime.inbox (tenant_id, consumer, event_id, processed_at)"));
        assertTrue(sql.contains("ON CONFLICT (tenant_id, consumer, event_id) DO NOTHING"));
        assertEquals(4, occurrences(sql, "?"));
        assertEquals(TENANT, script.param(0, 1));
        assertEquals("projection", script.param(0, 2));
        assertEquals(EVENT, script.param(0, 3));
        assertEquals(Timestamp.from(NOW), script.param(0, 4));
        assertEquals(1, effectConnections.size());
        assertSame(script.connection, effectConnections.get(0));
        assertFalse(script.committed);
        assertFalse(script.rolledBack);
        assertFalse(script.closed);

        ScriptedConnection duplicate = new ScriptedConnection();
        duplicate.updateResults = new ArrayDeque<>(List.of(0));
        List<Connection> skipped = new ArrayList<>();
        InboxOutcome second = inbox.consume(
                duplicate.connection, TENANT, "projection", EVENT, NOW, connection -> skipped.add(connection));
        assertEquals(InboxOutcome.DUPLICATE, second);
        assertTrue(skipped.isEmpty());
        assertEquals(1, duplicate.statements.size());
    }

    @Test
    void inboxRollsBackThroughCallerAndPropagatesContractFailuresWithoutCatchingRuntime() {
        JdbcConsumerInbox inbox = new JdbcConsumerInbox();
        ScriptedConnection sqlEffectFailure = new ScriptedConnection();
        OutboxRejectedException translated = assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(sqlEffectFailure.connection, TENANT, "projection", EVENT, NOW, connection -> {
                    throw new SQLException("effect failed");
                }));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, translated.code());
        assertInstanceOf(SQLException.class, translated.getCause());

        OutboxConsumerException deterministic = new OutboxConsumerException("CONTRACT_INVALID");
        ScriptedConnection deterministicConnection = new ScriptedConnection();
        OutboxConsumerException propagated = assertThrows(
                OutboxConsumerException.class,
                () -> inbox.consume(
                        deterministicConnection.connection, TENANT, "projection", EVENT, NOW, connection -> {
                            throw deterministic;
                        }));
        assertSame(deterministic, propagated);

        ScriptedConnection insertFailure = new ScriptedConnection();
        insertFailure.failOnPrepare = true;
        OutboxRejectedException outage = assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(insertFailure.connection, TENANT, "projection", EVENT, NOW, connection -> {}));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, outage.code());
    }

    @Test
    void inboxRefusesInvalidInputsBeforeAnyStatement() {
        ScriptedConnection script = new ScriptedConnection();
        JdbcConsumerInbox inbox = new JdbcConsumerInbox();
        InboxEffects noop = connection -> {};
        assertThrows(OutboxRejectedException.class, () -> inbox.consume(null, TENANT, "projection", EVENT, NOW, noop));
        assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(script.connection, TENANT, "projection", EVENT, NOW, null));
        assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(script.connection, null, "projection", EVENT, NOW, noop));
        assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(script.connection, TENANT, "Bad Consumer", EVENT, NOW, noop));
        assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(script.connection, TENANT, "projection", null, NOW, noop));
        assertThrows(
                OutboxRejectedException.class,
                () -> inbox.consume(script.connection, TENANT, "projection", EVENT, null, noop));
        assertEquals(List.of(), script.statements);
    }

    @Test
    void transactionsScopeFreshConnectionsAndRollbackOnFailures() {
        ScriptedDataSource source = new ScriptedDataSource();
        OutboxTransactions transactions = new OutboxTransactions(source.dataSource());
        assertThrows(OutboxRejectedException.class, () -> new OutboxTransactions(null));
        assertThrows(OutboxRejectedException.class, () -> transactions.inTenant(null, ACTOR, connection -> null));
        assertThrows(OutboxRejectedException.class, () -> transactions.inTenant(TENANT, null, connection -> null));
        assertThrows(OutboxRejectedException.class, () -> transactions.inTenant(TENANT, ACTOR, null));
        assertThrows(OutboxRejectedException.class, () -> transactions.schedulerMetadata(null));

        String result = transactions.inTenant(TENANT, ACTOR, connection -> {
            source.events.add("work");
            return "committed-result";
        });
        assertEquals("committed-result", result);
        assertEquals(
                List.of(
                        "getAutoCommit",
                        "setAutoCommit:false",
                        "prepare:SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)",
                        "setString:1:" + TENANT,
                        "setString:2:" + ACTOR,
                        "execute",
                        "closeStatement",
                        "work",
                        "commit",
                        "closeConnection"),
                source.events);
        assertTrue(source.committed);
        assertFalse(source.rolledBack);

        ScriptedDataSource metadataSource = new ScriptedDataSource();
        OutboxTransactions metadataTransactions = new OutboxTransactions(metadataSource.dataSource());
        Boolean metadata = metadataTransactions.schedulerMetadata(connection -> {
            metadataSource.events.add("metadata-work");
            return true;
        });
        assertTrue(metadata);
        assertEquals(
                List.of("getAutoCommit", "setAutoCommit:false", "metadata-work", "commit", "closeConnection"),
                metadataSource.events);
    }

    @Test
    void transactionsTranslateSqlFailuresRollbackRuntimeFailuresAndRefuseAmbientTransactions() {
        ScriptedDataSource sqlSource = new ScriptedDataSource();
        OutboxTransactions sqlTransactions = new OutboxTransactions(sqlSource.dataSource());
        OutboxRejectedException wrapped = assertThrows(
                OutboxRejectedException.class,
                () -> sqlTransactions.inTenant(TENANT, ACTOR, connection -> {
                    throw new SQLException("work failed");
                }));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, wrapped.code());
        assertInstanceOf(SQLException.class, wrapped.getCause());
        assertTrue(sqlSource.rolledBack);
        assertFalse(sqlSource.committed);
        assertEquals("closeConnection", sqlSource.events.get(sqlSource.events.size() - 1));
        assertEquals("rollback", sqlSource.events.get(sqlSource.events.size() - 2));

        ScriptedDataSource runtimeSource = new ScriptedDataSource();
        OutboxTransactions runtimeTransactions = new OutboxTransactions(runtimeSource.dataSource());
        OutboxConsumerException sentinel = new OutboxConsumerException("HANDLER_FAILED");
        OutboxConsumerException propagated = assertThrows(
                OutboxConsumerException.class,
                () -> runtimeTransactions.inTenant(TENANT, ACTOR, connection -> {
                    throw sentinel;
                }));
        assertSame(sentinel, propagated);
        assertTrue(runtimeSource.rolledBack);
        assertFalse(runtimeSource.committed);

        ScriptedDataSource ambientSource = new ScriptedDataSource();
        ambientSource.autoCommit = false;
        OutboxTransactions ambientTransactions = new OutboxTransactions(ambientSource.dataSource());
        OutboxRejectedException ambient = assertThrows(
                OutboxRejectedException.class,
                () -> ambientTransactions.inTenant(TENANT, ACTOR, connection -> "never"));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, ambient.code());
        assertTrue(ambientSource.events.contains("closeConnection"));
        assertFalse(ambientSource.rolledBack);
        assertFalse(ambientSource.committed);

        ScriptedDataSource connectFailure = new ScriptedDataSource();
        connectFailure.failConnect = true;
        OutboxRejectedException refused =
                assertThrows(OutboxRejectedException.class, () -> new OutboxTransactions(connectFailure.dataSource())
                        .schedulerMetadata(connection -> "never"));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, refused.code());

        ScriptedDataSource rollbackFailure = new ScriptedDataSource();
        rollbackFailure.failRollback = true;
        OutboxRejectedException suppressed =
                assertThrows(OutboxRejectedException.class, () -> new OutboxTransactions(rollbackFailure.dataSource())
                        .inTenant(TENANT, ACTOR, connection -> {
                            throw new SQLException("work failed");
                        }));
        assertInstanceOf(SQLException.class, suppressed.getCause());
        assertTrue(suppressed.getCause().getSuppressed().length >= 1);

        ScriptedDataSource closeFailure = new ScriptedDataSource();
        closeFailure.failClose = true;
        assertEquals("ok", new OutboxTransactions(closeFailure.dataSource()).schedulerMetadata(connection -> "ok"));
    }

    private static OutboxMessage message(String eventType) {
        return new OutboxMessage(
                "settings",
                eventType,
                1,
                "settings",
                "aggregate-1",
                1,
                "{\"value\":\"on\"}",
                NOW,
                CORRELATION,
                CAUSATION);
    }

    private static String normalized(ScriptedConnection connection, int index) {
        return connection.statements.get(index).replaceAll("\\s+", " ");
    }

    private static int occurrences(String text, String token) {
        int count = 0;
        for (int index = text.indexOf(token); index >= 0; index = text.indexOf(token, index + token.length())) {
            count++;
        }
        return count;
    }

    private static final class ScriptedConnection {
        private final List<String> statements = new ArrayList<>();
        private final List<Map<Integer, Object>> statementParams = new ArrayList<>();
        private final Connection connection;
        private Deque<Integer> updateResults = new ArrayDeque<>();
        private boolean failOnPrepare;
        private boolean committed;
        private boolean rolledBack;
        private boolean closed;

        ScriptedConnection() {
            this.connection = (Connection) Proxy.newProxyInstance(
                    OutboxJdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    new ConnectionHandler(this));
        }

        Object param(int statement, int index) {
            return statementParams.get(statement).get(index);
        }
    }

    private record ConnectionHandler(ScriptedConnection state) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            switch (method.getName()) {
                case "prepareStatement" -> {
                    if (state.failOnPrepare) throw new SQLException("unavailable");
                    String sql = (String) arguments[0];
                    state.statements.add(sql);
                    Map<Integer, Object> params = new LinkedHashMap<>();
                    state.statementParams.add(params);
                    return Proxy.newProxyInstance(
                            OutboxJdbcContractTest.class.getClassLoader(),
                            new Class<?>[] {PreparedStatement.class},
                            new StatementHandler(params, state));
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

    private record StatementHandler(Map<Integer, Object> params, ScriptedConnection state)
            implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            switch (method.getName()) {
                case "setObject", "setString", "setInt", "setLong", "setTimestamp" -> {
                    params.put((Integer) arguments[0], arguments[1]);
                    return null;
                }
                case "executeUpdate" -> {
                    Integer next = state.updateResults.pollFirst();
                    return next == null ? 1 : next;
                }
                case "execute" -> {
                    return true;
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
    }

    private static final class ScriptedDataSource {
        private final List<String> events = new ArrayList<>();
        private boolean autoCommit = true;
        private boolean failConnect;
        private boolean failRollback;
        private boolean failClose;
        private boolean committed;
        private boolean rolledBack;

        DataSource dataSource() {
            return (DataSource) Proxy.newProxyInstance(
                    OutboxJdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {DataSource.class},
                    (proxy, method, arguments) -> {
                        if ("getConnection".equals(method.getName())) {
                            if (failConnect) throw new SQLException("connect failed");
                            return connection();
                        }
                        if ("toString".equals(method.getName())) return "scripted-datasource";
                        if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                        if ("equals".equals(method.getName())) return proxy == arguments[0];
                        throw new UnsupportedOperationException(method.getName());
                    });
        }

        private Connection connection() {
            return (Connection) Proxy.newProxyInstance(
                    OutboxJdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    (proxy, method, arguments) -> {
                        switch (method.getName()) {
                            case "getAutoCommit" -> {
                                events.add("getAutoCommit");
                                return autoCommit;
                            }
                            case "setAutoCommit" -> {
                                events.add("setAutoCommit:" + arguments[0]);
                                return null;
                            }
                            case "prepareStatement" -> {
                                String sql = (String) arguments[0];
                                if (sql.equals(
                                        "SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)")) {
                                    events.add("prepare:" + sql);
                                    return statement();
                                }
                                events.add("prepare:" + sql);
                                return statement();
                            }
                            case "commit" -> {
                                events.add("commit");
                                committed = true;
                                return null;
                            }
                            case "rollback" -> {
                                events.add("rollback");
                                rolledBack = true;
                                if (failRollback) throw new SQLException("rollback failed");
                                return null;
                            }
                            case "close" -> {
                                events.add("closeConnection");
                                if (failClose) throw new SQLException("close failed");
                                return null;
                            }
                            case "toString" -> {
                                return "scripted-tx-connection";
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

        private PreparedStatement statement() {
            return (PreparedStatement) Proxy.newProxyInstance(
                    OutboxJdbcContractTest.class.getClassLoader(),
                    new Class<?>[] {PreparedStatement.class},
                    (proxy, method, arguments) -> {
                        switch (method.getName()) {
                            case "setString" -> {
                                events.add("setString:" + arguments[0] + ":" + arguments[1]);
                                return null;
                            }
                            case "execute" -> {
                                events.add("execute");
                                return true;
                            }
                            case "close" -> {
                                events.add("closeStatement");
                                return null;
                            }
                            case "toString" -> {
                                return "scripted-tx-statement";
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
    }
}
