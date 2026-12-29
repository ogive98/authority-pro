package com.authoritypro.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.CommandAuthorization;
import com.authoritypro.platform.runtime.application.CommandExecutionResult;
import com.authoritypro.platform.runtime.domain.ClaimedOutboxDelivery;
import com.authoritypro.platform.runtime.domain.CommandFingerprint;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyException;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyPolicy;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyRequest;
import com.authoritypro.platform.runtime.domain.CommandResult;
import com.authoritypro.platform.runtime.domain.CommandScope;
import com.authoritypro.platform.runtime.domain.IdempotencyErrorCode;
import com.authoritypro.platform.runtime.domain.InboxOutcome;
import com.authoritypro.platform.runtime.domain.OutboxConsumerException;
import com.authoritypro.platform.runtime.domain.OutboxConsumerRegistry;
import com.authoritypro.platform.runtime.domain.OutboxContext;
import com.authoritypro.platform.runtime.domain.OutboxDeliveryState;
import com.authoritypro.platform.runtime.domain.OutboxDeliveryStatus;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxMessage;
import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import com.authoritypro.platform.runtime.domain.OutboxRegistration;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.SchedulerPolicy;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcCommandIdempotency;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcConsumerInbox;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcOutboxDispatcher;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcOutboxPublisher;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcRuntimeScheduler;
import com.authoritypro.platform.runtime.infrastructure.persistence.OutboxTransactions;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Qualifies the production outbox/inbox runtime against the disposable authority_pro_ci
 * database. Not discovered by default test runs; the CI migrations job names it explicitly.
 */
class OutboxQualification {
    private static final String EXPECTED_URL = "jdbc:postgresql://127.0.0.1:5432/authority_pro_ci";
    private static final String EVENT_TYPE = "tenancy.settings.changed";
    private static final int EVENT_VERSION = 1;
    private static final String PRODUCER = "tenancy";
    private static final String AGGREGATE_TYPE = "tenant-setting";
    private static final String PROJECTION = "projection";
    private static final String AUDIT = "audit";
    private static final Instant BASE = Instant.parse("2026-12-24T12:00:00Z");

    private static HikariDataSource owner;
    private static HikariDataSource runtime;
    private static OutboxConsumerRegistry registry;
    private static JdbcOutboxPublisher publisher;
    private static OutboxPolicy policy;
    private static OutboxTransactions transactions;
    private static final List<Fixture> fixtures = new ArrayList<>();

    @BeforeEach
    void cleanBefore() throws SQLException {
        cleanupAll();
    }

    @AfterEach
    void cleanAfter() throws SQLException {
        cleanupAll();
        fixtures.clear();
    }

    @BeforeAll
    static void prepare() throws SQLException {
        String url = required("CI_MIGRATION_URL");
        if (!EXPECTED_URL.equals(url)) {
            throw new IllegalStateException("OUTBOX_QUALIFICATION_REFUSED non-disposable target");
        }
        String ownerUser = required("CI_MIGRATION_USER");
        if (!"authority_pro_owner".equals(ownerUser)) {
            throw new IllegalStateException("OUTBOX_QUALIFICATION_REFUSED unexpected owner role");
        }
        String ownerPassword = required("CI_MIGRATION_PASSWORD");
        String runtimePassword = required("CI_OUTBOX_RUNTIME_PASSWORD");
        owner = pool(url, ownerUser, ownerPassword, 2, "outbox-owner", null, null);
        runtime = pool(
                url,
                "authority_pro_runtime",
                runtimePassword,
                4,
                "outbox-runtime",
                "-c statement_timeout=5000 -c lock_timeout=3000 -c row_security=on -c search_path=pg_catalog,public",
                null);
        registry = OutboxConsumerRegistry.of(List.of(
                new OutboxRegistration(PROJECTION, EVENT_TYPE, EVENT_VERSION),
                new OutboxRegistration(AUDIT, EVENT_TYPE, EVENT_VERSION)));
        policy = OutboxPolicy.PRODUCTION;
        publisher = new JdbcOutboxPublisher(registry);
        transactions = new OutboxTransactions(runtime);
        migrateAndVerify();
        installFixtureSchema();
    }

    @AfterAll
    static void close() {
        if (owner != null) {
            try (Connection connection = owner.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("DROP SCHEMA IF EXISTS outbox_qualification CASCADE");
            } catch (SQLException ignored) {
                // The qualification database is disposable; cleanup failure does not change results.
            }
        }
        if (runtime != null) runtime.close();
        if (owner != null) owner.close();
    }

    private static void migrateAndVerify() throws SQLException {
        Flyway flyway = Flyway.configure()
                .dataSource(owner)
                .locations("classpath:db/migration")
                .schemas("public")
                .defaultSchema("public")
                .table("flyway_schema_history")
                .createSchemas(false)
                .cleanDisabled(true)
                .baselineOnMigrate(false)
                .outOfOrder(false)
                .validateMigrationNaming(true)
                .validateOnMigrate(true)
                .ignoreMigrationPatterns("*:pending")
                .load();
        flyway.validate();
        MigrateResult migrated = flyway.migrate();
        assertTrue(
                migrated.migrationsExecuted == 0 || migrated.migrationsExecuted == 14,
                "Qualification runs on an empty or V14 disposable database");
        flyway.validate();
        assertEquals(0, flyway.migrate().migrationsExecuted, "A repeat migrate must be a no-op");
        try (Connection connection = owner.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT version, script, success FROM public.flyway_schema_history ORDER BY installed_rank");
                ResultSet rows = statement.executeQuery()) {
            List<String> versions = new ArrayList<>();
            while (rows.next()) {
                assertTrue(rows.getBoolean(3), "Every migration must be recorded as successful");
                String version = rows.getString(1);
                assertTrue(rows.getString(2).startsWith("V" + version + "__"));
                versions.add(version);
            }
            assertEquals(
                    List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14"),
                    versions,
                    "Only the production V1-V14 migration chain may be installed");
        }
    }

    private static void installFixtureSchema() throws SQLException {
        try (Connection connection = owner.getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS outbox_qualification CASCADE");
            statement.execute("CREATE SCHEMA outbox_qualification AUTHORIZATION authority_pro_owner");
            statement.execute("REVOKE ALL ON SCHEMA outbox_qualification FROM PUBLIC");
            statement.execute("GRANT USAGE ON SCHEMA outbox_qualification TO authority_pro_runtime");
            statement.execute(
                    """
                    CREATE TABLE outbox_qualification.consumer_effects (
                        tenant_id uuid NOT NULL,
                        consumer text NOT NULL,
                        event_id uuid NOT NULL,
                        aggregate_id text NOT NULL,
                        aggregate_sequence bigint NOT NULL,
                        effect_value text NOT NULL,
                        applied_at timestamptz NOT NULL,
                        PRIMARY KEY (tenant_id, consumer, event_id)
                    )
                    """);
            statement.execute("ALTER TABLE outbox_qualification.consumer_effects OWNER TO authority_pro_owner");
            statement.execute("ALTER TABLE outbox_qualification.consumer_effects ENABLE ROW LEVEL SECURITY");
            statement.execute("ALTER TABLE outbox_qualification.consumer_effects FORCE ROW LEVEL SECURITY");
            statement.execute(
                    """
                    CREATE POLICY tenant_scope ON outbox_qualification.consumer_effects
                        FOR ALL TO authority_pro_owner, authority_pro_runtime
                        USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
                            AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
                        WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
                            AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
                    """);
            statement.execute("GRANT SELECT, INSERT ON outbox_qualification.consumer_effects TO authority_pro_runtime");
            statement.execute(
                    """
                    CREATE TABLE outbox_qualification.command_effects (
                        tenant_id uuid NOT NULL,
                        actor_id uuid NOT NULL,
                        command_contract text NOT NULL,
                        idempotency_key text NOT NULL,
                        effect_value text NOT NULL,
                        applied_at timestamptz NOT NULL,
                        PRIMARY KEY (tenant_id, actor_id, command_contract, idempotency_key)
                    )
                    """);
            statement.execute("ALTER TABLE outbox_qualification.command_effects OWNER TO authority_pro_owner");
            statement.execute("ALTER TABLE outbox_qualification.command_effects ENABLE ROW LEVEL SECURITY");
            statement.execute("ALTER TABLE outbox_qualification.command_effects FORCE ROW LEVEL SECURITY");
            statement.execute(
                    """
                    CREATE POLICY tenant_scope ON outbox_qualification.command_effects
                        FOR ALL TO authority_pro_owner, authority_pro_runtime
                        USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
                            AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
                        WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
                            AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
                    """);
            statement.execute(
                    "GRANT SELECT, INSERT, UPDATE ON outbox_qualification.command_effects TO authority_pro_runtime");
        }
    }

    private static HikariDataSource pool(
            String url,
            String username,
            String password,
            int maximumPoolSize,
            String poolName,
            String options,
            String initSql) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(maximumPoolSize);
        config.setMinimumIdle(0);
        config.setPoolName(poolName);
        config.setConnectionTimeout(10_000);
        config.setValidationTimeout(2_000);
        if (options != null) config.addDataSourceProperty("options", options);
        if (initSql != null) config.setConnectionInitSql(initSql);
        return new HikariDataSource(config);
    }

    @Test
    void schemaIsLeastPrivilegeAndRuntimeFailsClosed() throws Exception {
        try (Connection connection = owner.getConnection();
                Statement statement = connection.createStatement()) {
            assertEquals(
                    12,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_class c
                            JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                            WHERE n.nspname = 'runtime' AND c.relkind = 'r'
                              AND pg_catalog.pg_get_userbyid(c.relowner) = 'authority_pro_owner'
                              AND c.relrowsecurity AND c.relforcerowsecurity
                            """));
            assertEquals(
                    12,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_policies
                            WHERE schemaname = 'runtime' AND policyname = 'tenant_scope' AND cmd = 'ALL'
                              AND qual LIKE '%app.tenant_id%' AND qual LIKE '%app.user_id%'
                            """));
            assertEquals(
                    1,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_policies
                            WHERE schemaname = 'runtime' AND policyname = 'scheduler_metadata_read'
                              AND tablename = 'work_schedule' AND cmd = 'SELECT' AND qual = 'true'
                            """));
            assertEquals(
                    13, number(statement, "SELECT count(*) FROM pg_catalog.pg_policies WHERE schemaname = 'runtime'"));
            assertEquals(
                    0,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_policies
                            WHERE qual ILIKE '%platform_scope%' OR with_check ILIKE '%platform_scope%'
                            """));
            assertEquals(
                    0,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_proc p JOIN pg_catalog.pg_namespace n
                              ON n.oid = p.pronamespace
                            WHERE n.nspname IN ('runtime', 'audit', 'tenancy', 'identity', 'access')
                              AND (p.prosrc ILIKE '%platform_scope%' OR p.prosrc ILIKE '%outbox_event%')
                            """));
            assertEquals(
                    0,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_views
                            WHERE schemaname IN ('runtime', 'audit', 'tenancy', 'identity', 'access')
                              AND definition ILIKE '%platform_scope%'
                            """));
            assertEquals(
                    1,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_roles
                            WHERE rolname = 'authority_pro_runtime' AND rolcanlogin
                              AND NOT rolsuper AND NOT rolbypassrls AND NOT rolcreatedb
                              AND NOT rolcreaterole AND NOT rolreplication AND NOT rolinherit
                              AND rolconnlimit = 5
                            """));
            assertEquals(
                    0,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_auth_members m
                            JOIN pg_catalog.pg_roles r ON r.oid = m.member
                            WHERE r.rolname = 'authority_pro_runtime'
                            """));
            assertEquals(
                    0,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_class c JOIN pg_catalog.pg_namespace n
                              ON n.oid = c.relnamespace
                            CROSS JOIN LATERAL aclexplode(coalesce(c.relacl, acldefault('r', c.relowner))) a
                            WHERE n.nspname = 'runtime' AND (a.grantee = 0 OR a.is_grantable)
                            """));
            assertEquals(
                    1,
                    number(
                            statement,
                            """
                            SELECT (has_schema_privilege('authority_pro_runtime', 'runtime', 'USAGE')
                                AND NOT has_schema_privilege('authority_pro_runtime', 'runtime', 'CREATE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'DELETE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'UPDATE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.outbox_delivery', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.inbox', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.inbox', 'DELETE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.replay_audit', 'DELETE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.work_schedule', 'DELETE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'UPDATE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'DELETE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.command_idempotency', 'TRUNCATE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'DELETE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'TRUNCATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.outbox_event', 'TRUNCATE'))::int
                            """));
        }

        runtimeRaw(connection -> {
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.outbox_event"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.outbox_delivery"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.inbox"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.replay_audit"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.command_idempotency"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_definition"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_definition_step"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_instance"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_history"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_compensation"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_step_receipt"));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT has_database_privilege(current_user, current_database(), 'CREATE')::int"));
            return null;
        });

        runtimeRaw(connection -> {
            expectSqlState(connection, "42501", "CREATE TABLE runtime.escape_test (id int)");
            expectSqlState(connection, "42501", "CREATE TABLE public.escape_test (id int)");
            expectSqlState(connection, "42501", "CREATE SCHEMA escape_test");
            expectSqlState(connection, "42501", "ALTER TABLE runtime.outbox_event ADD COLUMN escape text");
            expectSqlState(connection, "42501", "TRUNCATE runtime.outbox_event");
            expectSqlState(connection, "42501", "UPDATE runtime.inbox SET processed_at = processed_at");
            expectSqlState(connection, "42501", "DELETE FROM runtime.replay_audit");
            expectSqlState(connection, "42501", "DELETE FROM runtime.work_schedule");
            expectSqlState(connection, "42501", "TRUNCATE runtime.command_idempotency");
            expectSqlState(connection, "42501", "UPDATE runtime.workflow_definition SET workflow_key = workflow_key");
            expectSqlState(connection, "42501", "DELETE FROM runtime.workflow_history");
            expectSqlState(connection, "42501", "UPDATE runtime.workflow_step_receipt SET attempt_count = 1");
            expectSqlState(connection, "42501", "TRUNCATE runtime.workflow_instance");
            expectSqlState(connection, "42501", "UPDATE audit.tenant_records SET outcome = 'committed'");
            expectSqlState(connection, "42501", "DELETE FROM audit.tenant_records");
            expectSqlState(connection, "42501", "SET ROLE authority_pro_owner");
            return null;
        });

        Fixture fixture = newFixture();
        UUID eventId = publish(fixture, "schema-event", 1, "{}", BASE).eventId();
        runtimeRaw(connection -> {
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.outbox_event"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.outbox_delivery"));
            return null;
        });
        runtimeRead(fixture, fixture.activeMember(), connection -> {
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", eventId));
            assertEquals(
                    2, number(connection, "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?", eventId));
            return null;
        });
    }

    @Test
    void producerCommitsStateAuditPublicationAndScheduleAtomically() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        UUID correlation = UUID.randomUUID();
        UUID auditRecord = UUID.randomUUID();
        Instant now = BASE;
        UUID eventId = transactions.inTenant(tenant, active, connection -> {
            insertAudit(connection, tenant, active, auditRecord, correlation, now);
            return publisher
                    .publish(connection, tenant, message("settings:one", 1, "{\"value\":1}", correlation, now), now)
                    .eventId();
        });
        assertNotNull(eventId);

        runtimeRead(fixture, active, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT event_type, event_version, aggregate_type, aggregate_id, aggregate_sequence, "
                            + "payload, occurred_at, correlation_id, causation_id, created_at "
                            + "FROM runtime.outbox_event WHERE tenant_id = ? AND event_id = ?"); ) {
                statement.setObject(1, tenant);
                statement.setObject(2, eventId);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(EVENT_TYPE, row.getString(1));
                    assertEquals(EVENT_VERSION, row.getInt(2));
                    assertEquals(AGGREGATE_TYPE, row.getString(3));
                    assertEquals("settings:one", row.getString(4));
                    assertEquals(1, row.getLong(5));
                    assertEquals("{\"value\":1}", row.getString(6));
                    assertEquals(now, row.getTimestamp(7).toInstant());
                    assertEquals(correlation, row.getObject(8, UUID.class));
                    assertNull(row.getObject(9, UUID.class));
                    assertEquals(now, row.getTimestamp(10).toInstant());
                    assertFalse(row.next());
                }
            }
            List<String> consumers = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT consumer, status, attempt_count, replay_count, next_attempt_at, lease_owner, "
                            + "lease_token, lease_expires_at, lease_claimed_at, parked_at, completed_at, "
                            + "last_error_code FROM runtime.outbox_delivery WHERE tenant_id = ? AND event_id = ? "
                            + "ORDER BY consumer")) {
                statement.setObject(1, tenant);
                statement.setObject(2, eventId);
                try (ResultSet row = statement.executeQuery()) {
                    while (row.next()) {
                        consumers.add(row.getString(1));
                        assertEquals("PENDING", row.getString(2));
                        assertEquals(0, row.getInt(3));
                        assertEquals(0, row.getInt(4));
                        assertEquals(now, row.getTimestamp(5).toInstant());
                        assertNull(row.getString(6));
                        assertNull(row.getObject(7, UUID.class));
                        assertNull(row.getTimestamp(8));
                        assertNull(row.getTimestamp(9));
                        assertNull(row.getTimestamp(10));
                        assertNull(row.getTimestamp(11));
                        assertNull(row.getString(12));
                    }
                }
            }
            assertEquals(List.of(AUDIT, PROJECTION), consumers);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT next_due_at FROM runtime.work_schedule WHERE tenant_id = ?"); ) {
                statement.setObject(1, tenant);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(now, row.getTimestamp(1).toInstant());
                    assertFalse(row.next());
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT correlation_id FROM audit.tenant_records WHERE record_id = ?"); ) {
                statement.setObject(1, auditRecord);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(correlation, row.getObject(1, UUID.class));
                    assertFalse(row.next());
                }
            }
            return null;
        });

        UUID failedCorrelation = UUID.randomUUID();
        UUID failedAudit = UUID.randomUUID();
        IllegalStateException crash = assertThrows(
                IllegalStateException.class,
                () -> transactions.inTenant(tenant, active, connection -> {
                    insertAudit(connection, tenant, active, failedAudit, failedCorrelation, now.plusSeconds(1));
                    publisher.publish(
                            connection,
                            tenant,
                            message("settings:one", 2, "{\"value\":2}", failedCorrelation, now.plusSeconds(1)),
                            now.plusSeconds(1));
                    throw new IllegalStateException("crash after publication intent");
                }));
        assertEquals("crash after publication intent", crash.getMessage());
        assertEquals(List.of("crashed"), runtimeRead(fixture, active, connection -> {
            List<String> observations = new ArrayList<>();
            if (number(connection, "SELECT count(*) FROM audit.tenant_records WHERE record_id = ?", failedAudit) == 0)
                observations.add("crashed");
            assertEquals(1, number(connection, "SELECT count(*) FROM runtime.outbox_event"));
            assertEquals(2, number(connection, "SELECT count(*) FROM runtime.outbox_delivery"));
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT aggregate_sequence, correlate FROM (SELECT aggregate_sequence, "
                            + "count(*) OVER () AS correlate FROM runtime.outbox_event WHERE tenant_id = ?) rows")) {
                statement.setObject(1, tenant);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(1, row.getLong(1));
                    assertEquals(1, row.getLong(2));
                    assertFalse(row.next());
                }
            }
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT next_due_at FROM runtime.work_schedule WHERE tenant_id = ?")) {
                statement.setObject(1, tenant);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(now, row.getTimestamp(1).toInstant());
                }
            }
            return observations;
        }));

        UUID duplicateAudit = UUID.randomUUID();
        UUID duplicateCorrelation = UUID.randomUUID();
        OutboxRejectedException duplicate = assertThrows(
                OutboxRejectedException.class,
                () -> transactions.inTenant(tenant, active, connection -> {
                    insertAudit(connection, tenant, active, duplicateAudit, duplicateCorrelation, now);
                    publisher.publish(
                            connection,
                            tenant,
                            message("settings:one", 1, "{\"value\":1}", duplicateCorrelation, now),
                            now);
                    return null;
                }));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, duplicate.code());
        SQLException duplicateSql = sqlCause(duplicate);
        assertNotNull(duplicateSql);
        assertEquals("23505", duplicateSql.getSQLState());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM audit.tenant_records WHERE record_id = ?",
                            duplicateAudit));
            assertEquals(1, number(connection, "SELECT count(*) FROM runtime.outbox_event"));
            assertEquals(2, number(connection, "SELECT count(*) FROM runtime.outbox_delivery"));
            return null;
        });

        OutboxRejectedException unknown = assertThrows(
                OutboxRejectedException.class,
                () -> transactions.inTenant(
                        tenant,
                        active,
                        connection -> publisher.publish(
                                connection,
                                tenant,
                                new OutboxMessage(
                                        PRODUCER,
                                        "unknown.event",
                                        1,
                                        AGGREGATE_TYPE,
                                        "settings:one",
                                        5,
                                        "{}",
                                        now,
                                        correlation,
                                        null),
                                now)));
        assertEquals(OutboxErrorCode.OUTBOX_CONSUMER_UNREGISTERED, unknown.code());
    }

    @Test
    void consumerInboxCommitsReceiptAndEffectsOnceAndRollsBackFailures() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcConsumerInbox inbox = new JdbcConsumerInbox();
        UUID eventId = publish(fixture, "inbox-event", 1, "{}", BASE).eventId();

        InboxOutcome first = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection -> inbox.consume(connection, tenant, PROJECTION, eventId, BASE, effectsConnection -> {
                    assertEquals(tenant.toString(), currentSetting(effectsConnection, "app.tenant_id"));
                    assertEquals(
                            OutboxContext.SCHEDULER_ACTOR_ID.toString(),
                            currentSetting(effectsConnection, "app.user_id"));
                    insertEffect(effectsConnection, tenant, PROJECTION, eventId, "inbox-event", 1, "first", BASE);
                }));
        assertEquals(InboxOutcome.APPLIED, first);
        assertInboxAndEffects(fixture, tenant, eventId, "first", 1);

        InboxOutcome duplicate = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection -> inbox.consume(connection, tenant, PROJECTION, eventId, BASE.plusSeconds(5), ignored -> {
                    throw new IllegalStateException("duplicate effects must not run");
                }));
        assertEquals(InboxOutcome.DUPLICATE, duplicate);
        assertInboxAndEffects(fixture, tenant, eventId, "first", 1);
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    BASE,
                    timestamp(
                            connection,
                            "SELECT processed_at FROM runtime.inbox WHERE tenant_id = ? AND consumer = ? AND event_id = ?",
                            tenant,
                            PROJECTION,
                            eventId));
            return null;
        });

        UUID sqlFailureEvent = publish(fixture, "inbox-sql-failure", 2, "{}", BASE.plusSeconds(1))
                .eventId();
        OutboxRejectedException sqlFailure = assertThrows(
                OutboxRejectedException.class,
                () -> transactions.inTenant(
                        tenant,
                        OutboxContext.SCHEDULER_ACTOR_ID,
                        connection -> inbox.consume(
                                connection,
                                tenant,
                                PROJECTION,
                                sqlFailureEvent,
                                BASE.plusSeconds(2),
                                effectsConnection -> {
                                    insertEffect(
                                            effectsConnection,
                                            tenant,
                                            PROJECTION,
                                            sqlFailureEvent,
                                            "inbox-sql-failure",
                                            2,
                                            "never",
                                            BASE.plusSeconds(2));
                                    throw new SQLException("injected effect failure");
                                })));
        assertEquals(OutboxErrorCode.OUTBOX_PERSISTENCE_FAILED, sqlFailure.code());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    0, number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", sqlFailureEvent));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            sqlFailureEvent));
            return null;
        });
        InboxOutcome retried = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection -> inbox.consume(
                        connection,
                        tenant,
                        PROJECTION,
                        sqlFailureEvent,
                        BASE.plusSeconds(3),
                        effectsConnection -> insertEffect(
                                effectsConnection,
                                tenant,
                                PROJECTION,
                                sqlFailureEvent,
                                "inbox-sql-failure",
                                2,
                                "recovered",
                                BASE.plusSeconds(3))));
        assertEquals(InboxOutcome.APPLIED, retried);
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", sqlFailureEvent));
            assertEquals(
                    "recovered",
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            sqlFailureEvent));
            return null;
        });

        UUID runtimeFailureEvent = publish(fixture, "inbox-runtime-failure", 3, "{}", BASE.plusSeconds(4))
                .eventId();
        IllegalStateException runtimeFailure = assertThrows(
                IllegalStateException.class,
                () -> transactions.inTenant(
                        tenant,
                        OutboxContext.SCHEDULER_ACTOR_ID,
                        connection -> inbox.consume(
                                connection,
                                tenant,
                                PROJECTION,
                                runtimeFailureEvent,
                                BASE.plusSeconds(5),
                                effectsConnection -> {
                                    insertEffect(
                                            effectsConnection,
                                            tenant,
                                            PROJECTION,
                                            runtimeFailureEvent,
                                            "inbox-runtime-failure",
                                            3,
                                            "never",
                                            BASE.plusSeconds(5));
                                    throw new IllegalStateException("injected runtime failure");
                                })));
        assertEquals("injected runtime failure", runtimeFailure.getMessage());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    0,
                    number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", runtimeFailureEvent));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            runtimeFailureEvent));
            return null;
        });
        InboxOutcome recovered = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection -> inbox.consume(
                        connection,
                        tenant,
                        PROJECTION,
                        runtimeFailureEvent,
                        BASE.plusSeconds(6),
                        effectsConnection -> insertEffect(
                                effectsConnection,
                                tenant,
                                PROJECTION,
                                runtimeFailureEvent,
                                "inbox-runtime-failure",
                                3,
                                "recovered",
                                BASE.plusSeconds(6))));
        assertEquals(InboxOutcome.APPLIED, recovered);
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    1,
                    number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", runtimeFailureEvent));
            assertEquals(
                    "recovered",
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            runtimeFailureEvent));
            return null;
        });
    }

    @Test
    void crashAfterConsumerCommitRedeliversAsDuplicateWithoutReapplying() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        JdbcConsumerInbox inbox = new JdbcConsumerInbox();
        UUID eventId = publish(fixture, "crash-event", 1, "{}", BASE).eventId();
        ClaimedOutboxDelivery first = dispatcher
                .claimNext("worker-1", PROJECTION, BASE, policy.defaultLease())
                .orElseThrow();
        assertEquals(eventId, first.eventId());
        assertEquals(1, first.attemptCount());
        InboxOutcome applied = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection -> inbox.consume(
                        connection,
                        tenant,
                        PROJECTION,
                        eventId,
                        BASE.plusSeconds(1),
                        effectsConnection -> insertEffect(
                                effectsConnection,
                                tenant,
                                PROJECTION,
                                eventId,
                                "crash-event",
                                1,
                                "committed-once",
                                BASE.plusSeconds(1))));
        assertEquals(InboxOutcome.APPLIED, applied);
        OutboxDeliveryState leased = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.LEASED, leased.status());
        assertEquals(1, leased.attemptCount());
        assertEquals("worker-1", leased.leaseOwner());
        assertNull(leased.completedAt());

        AtomicInteger handlerCalls = new AtomicInteger();
        JdbcOutboxDispatcher.DispatchResult redelivered = dispatcher
                .dispatchNext(
                        "worker-2",
                        PROJECTION,
                        BASE.plusSeconds(31),
                        (delivery, connection) -> handlerCalls.incrementAndGet(),
                        0.0)
                .orElseThrow();
        assertEquals(0, handlerCalls.get(), "Duplicate delivery must not run the consumer effects again");
        assertEquals(InboxOutcome.DUPLICATE, redelivered.inboxOutcome());
        assertTrue(redelivered.acknowledged());
        assertEquals(2, redelivered.delivery().attemptCount());
        OutboxDeliveryState completed = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.COMPLETED, completed.status());
        assertEquals(2, completed.attemptCount());
        assertEquals(0, completed.replayCount());
        assertNotNull(completed.completedAt());
        assertNull(completed.leaseToken());
        assertNull(completed.leaseOwner());

        runtimeRead(fixture, active, connection -> {
            assertEquals(1, number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", eventId));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            eventId));
            assertEquals(
                    "committed-once",
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            eventId));
            return null;
        });
        OutboxDeliveryState auditState = dispatcher.readState(tenant, active, AUDIT, eventId);
        assertEquals(OutboxDeliveryStatus.PENDING, auditState.status());
        assertEquals(0, auditState.attemptCount());
    }

    @Test
    void leaseRenewalFencesStaleWorkersAndExpiredLeaseIsReclaimed() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID eventId = publish(fixture, "lease-event", 1, "{}", BASE).eventId();
        ClaimedOutboxDelivery first = dispatcher
                .claimNext("worker-1", PROJECTION, BASE, policy.defaultLease())
                .orElseThrow();
        assertTrue(dispatcher.renew(first, BASE.plusSeconds(29), Duration.ofSeconds(30)));
        OutboxDeliveryState renewed = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(BASE.plusSeconds(59), renewed.leaseExpiresAt());
        assertTrue(dispatcher
                .claimNext("worker-2", PROJECTION, BASE.plusSeconds(35), policy.defaultLease())
                .isEmpty());
        assertFalse(dispatcher.renew(first, BASE.plusSeconds(60), Duration.ofSeconds(30)));

        ClaimedOutboxDelivery second = dispatcher
                .claimNext("worker-2", PROJECTION, BASE.plusSeconds(60), policy.defaultLease())
                .orElseThrow();
        assertEquals(2, second.attemptCount());
        assertFalse(first.leaseToken().equals(second.leaseToken()));
        assertFalse(dispatcher.complete(first, BASE.plusSeconds(61)));
        assertFalse(dispatcher.renew(first, BASE.plusSeconds(61), Duration.ofSeconds(30)));
        assertFalse(dispatcher.retry(first, "HANDLER_TRANSIENT", false, BASE.plusSeconds(61), 0.0));
        OutboxDeliveryState fenced = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.LEASED, fenced.status());
        assertEquals(2, fenced.attemptCount());
        assertEquals("worker-2", fenced.leaseOwner());
        assertEquals(second.leaseToken(), fenced.leaseToken());
        assertTrue(dispatcher.complete(second, BASE.plusSeconds(62)));
        OutboxDeliveryState done = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.COMPLETED, done.status());
        assertEquals(2, done.attemptCount());
        assertFalse(dispatcher.renew(second, BASE.plusSeconds(63), Duration.ofSeconds(30)));
    }

    @Test
    void finalAttemptCrashParksAtLeaseExpiryInsteadOfRetryingForever() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID eventId = publish(fixture, "exhausted-lease", 1, "{}", BASE).eventId();
        Instant now = BASE;
        for (int attempt = 1; attempt <= 7; attempt++) {
            ClaimedOutboxDelivery delivery = dispatcher
                    .claimNext("worker-1", PROJECTION, now, policy.defaultLease())
                    .orElseThrow();
            assertEquals(attempt, delivery.attemptCount());
            now = now.plus(policy.defaultLease()).plusSeconds(1);
        }
        ClaimedOutboxDelivery finalAttempt = dispatcher
                .claimNext("worker-1", PROJECTION, now, policy.defaultLease())
                .orElseThrow();
        assertEquals(8, finalAttempt.attemptCount());
        Instant leaseExpiry = now.plus(policy.defaultLease());
        OutboxDeliveryState leaseExpired = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.LEASED, leaseExpired.status());
        assertEquals(leaseExpiry, leaseExpired.leaseExpiresAt());
        assertTrue(dispatcher
                .claimNext("worker-2", PROJECTION, leaseExpiry.plusSeconds(1), policy.defaultLease())
                .isEmpty());
        OutboxDeliveryState parked = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PARKED, parked.status());
        assertEquals(8, parked.attemptCount());
        assertEquals(0, parked.replayCount());
        assertEquals("LEASE_EXHAUSTED", parked.lastErrorCode());
        assertEquals(leaseExpiry.plusSeconds(1), parked.parkedAt());
        assertNull(parked.leaseToken());
        assertNull(parked.leaseOwner());
        assertNull(parked.leaseExpiresAt());
        OutboxDeliveryState audit = dispatcher.readState(tenant, active, AUDIT, eventId);
        assertEquals(OutboxDeliveryStatus.PENDING, audit.status());
        assertEquals(0, audit.attemptCount());
        ClaimedOutboxDelivery auditDelivery = dispatcher
                .claimNext("worker-2", AUDIT, leaseExpiry.plusSeconds(2), policy.defaultLease())
                .orElseThrow();
        assertEquals(AUDIT, auditDelivery.consumer());
        assertTrue(dispatcher.complete(auditDelivery, leaseExpiry.plusSeconds(3)));
        assertEquals(
                OutboxDeliveryStatus.COMPLETED,
                dispatcher.readState(tenant, active, AUDIT, eventId).status());
    }

    @Test
    void retryBackoffIsBoundedDeterministicFailuresParkAndContractViolationsPark() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID eventId = publish(fixture, "backoff-event", 1, "{}", BASE).eventId();
        Instant now = BASE;
        long[] expectedDelays = {1000, 2000, 4000, 8000, 16000, 32000, 64000};
        for (int attempt = 1; attempt <= 7; attempt++) {
            ClaimedOutboxDelivery delivery = dispatcher
                    .claimNext("worker-1", PROJECTION, now, policy.defaultLease())
                    .orElseThrow();
            assertEquals(attempt, delivery.attemptCount());
            assertTrue(dispatcher.retry(delivery, "HANDLER_TRANSIENT", false, now, 0.0));
            OutboxDeliveryState state = dispatcher.readState(tenant, active, PROJECTION, eventId);
            assertEquals(OutboxDeliveryStatus.PENDING, state.status());
            assertEquals(attempt, state.attemptCount());
            assertEquals(now.plusMillis(expectedDelays[attempt - 1]), state.nextAttemptAt());
            assertEquals("HANDLER_TRANSIENT", state.lastErrorCode());
            assertNull(state.leaseToken());
            now = state.nextAttemptAt();
        }
        ClaimedOutboxDelivery last = dispatcher
                .claimNext("worker-1", PROJECTION, now, policy.defaultLease())
                .orElseThrow();
        assertEquals(8, last.attemptCount());
        assertTrue(dispatcher.retry(last, "HANDLER_TRANSIENT", false, now, 0.0));
        OutboxDeliveryState exhausted = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PARKED, exhausted.status());
        assertEquals(8, exhausted.attemptCount());
        assertEquals(now, exhausted.parkedAt());
        assertEquals("HANDLER_TRANSIENT", exhausted.lastErrorCode());
        assertEquals(300000, policy.backoffMillis(10, 0.0));
        assertEquals(128000, policy.backoffMillis(8, 0.0));
        assertEquals(256000, policy.backoffMillis(9, 0.0));
        cleanupFixture(fixture);

        Fixture second = newFixture();
        JdbcOutboxDispatcher deterministicDispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID deterministicEvent =
                publish(second, "deterministic-event", 1, "{}", BASE).eventId();
        JdbcOutboxDispatcher.DispatchResult deterministic = deterministicDispatcher
                .dispatchNext(
                        "worker-1",
                        AUDIT,
                        BASE,
                        (delivery, connection) -> {
                            insertEffect(
                                    connection,
                                    second.tenant(),
                                    AUDIT,
                                    deterministicEvent,
                                    "deterministic-event",
                                    1,
                                    "never",
                                    BASE);
                            throw new OutboxConsumerException("CONTRACT_MISMATCH");
                        },
                        0.0)
                .orElseThrow();
        assertNull(deterministic.inboxOutcome());
        assertTrue(deterministic.acknowledged());
        OutboxDeliveryState deterministicState =
                deterministicDispatcher.readState(second.tenant(), second.activeMember(), AUDIT, deterministicEvent);
        assertEquals(OutboxDeliveryStatus.PARKED, deterministicState.status());
        assertEquals(1, deterministicState.attemptCount());
        assertEquals("CONTRACT_MISMATCH", deterministicState.lastErrorCode());
        runtimeRead(second, second.activeMember(), connection -> {
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.inbox WHERE event_id = ? AND consumer = ?",
                            deterministicEvent,
                            AUDIT));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            deterministicEvent));
            return null;
        });
        cleanupFixture(second);

        Fixture third = newFixture();
        JdbcOutboxDispatcher transientDispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID transientEvent = publish(third, "transient-event", 1, "{}", BASE).eventId();
        JdbcOutboxDispatcher.DispatchResult failedDispatch = transientDispatcher
                .dispatchNext(
                        "worker-1",
                        PROJECTION,
                        BASE,
                        (delivery, connection) -> {
                            insertEffect(
                                    connection,
                                    third.tenant(),
                                    PROJECTION,
                                    transientEvent,
                                    "transient-event",
                                    1,
                                    "never",
                                    BASE);
                            throw new IllegalStateException("handler crash");
                        },
                        0.0)
                .orElseThrow();
        assertNull(failedDispatch.inboxOutcome());
        assertTrue(failedDispatch.acknowledged());
        OutboxDeliveryState transientState =
                transientDispatcher.readState(third.tenant(), third.activeMember(), PROJECTION, transientEvent);
        assertEquals(OutboxDeliveryStatus.PENDING, transientState.status());
        assertEquals(1, transientState.attemptCount());
        assertEquals("HANDLER_TRANSIENT", transientState.lastErrorCode());
        assertEquals(BASE.plusSeconds(1), transientState.nextAttemptAt());
        runtimeRead(third, third.activeMember(), connection -> {
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.inbox WHERE event_id = ? AND consumer = ?",
                            transientEvent,
                            PROJECTION));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            transientEvent));
            return null;
        });
        JdbcOutboxDispatcher.DispatchResult succeeded = transientDispatcher
                .dispatchNext(
                        "worker-1",
                        PROJECTION,
                        BASE.plusSeconds(1),
                        (delivery, connection) -> insertEffect(
                                connection,
                                third.tenant(),
                                PROJECTION,
                                transientEvent,
                                "transient-event",
                                1,
                                "applied-on-retry",
                                BASE.plusSeconds(1)),
                        0.0)
                .orElseThrow();
        assertEquals(InboxOutcome.APPLIED, succeeded.inboxOutcome());
        assertTrue(succeeded.acknowledged());
        OutboxDeliveryState succeededState =
                transientDispatcher.readState(third.tenant(), third.activeMember(), PROJECTION, transientEvent);
        assertEquals(OutboxDeliveryStatus.COMPLETED, succeededState.status());
        assertEquals(2, succeededState.attemptCount());
        runtimeRead(third, third.activeMember(), connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            transientEvent));
            assertEquals(
                    "applied-on-retry",
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.consumer_effects WHERE event_id = ?",
                            transientEvent));
            return null;
        });
        cleanupFixture(third);

        Fixture fourth = newFixture();
        UUID contractEvent = publish(fourth, "contract-event", 1, "{}", BASE).eventId();
        OutboxConsumerRegistry wrongContractRegistry =
                OutboxConsumerRegistry.of(List.of(new OutboxRegistration(PROJECTION, EVENT_TYPE, 2)));
        JdbcOutboxDispatcher wrongContractDispatcher = new JdbcOutboxDispatcher(runtime, wrongContractRegistry, policy);
        AtomicInteger contractHandlerCalls = new AtomicInteger();
        JdbcOutboxDispatcher.DispatchResult contractViolation = wrongContractDispatcher
                .dispatchNext(
                        "worker-1",
                        PROJECTION,
                        BASE,
                        (delivery, connection) -> contractHandlerCalls.incrementAndGet(),
                        0.0)
                .orElseThrow();
        assertEquals(0, contractHandlerCalls.get());
        assertNull(contractViolation.inboxOutcome());
        assertTrue(contractViolation.acknowledged());
        OutboxDeliveryState contractState =
                wrongContractDispatcher.readState(fourth.tenant(), fourth.activeMember(), PROJECTION, contractEvent);
        assertEquals(OutboxDeliveryStatus.PARKED, contractState.status());
        assertEquals(1, contractState.attemptCount());
        assertEquals("CONTRACT_VIOLATION", contractState.lastErrorCode());
        runtimeRead(fourth, fourth.activeMember(), connection -> {
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", contractEvent));
            return null;
        });
    }

    @Test
    void replayRequiresActiveMembershipAndRaisesBudgetWithoutResettingAttempts() throws Exception {
        Fixture fixture = newFixture();
        Fixture otherTenant = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID eventId = publish(fixture, "replay-event", 1, "{}", BASE).eventId();
        ClaimedOutboxDelivery delivery = dispatcher
                .claimNext("worker-1", PROJECTION, BASE, policy.defaultLease())
                .orElseThrow();
        assertTrue(dispatcher.retry(delivery, "CONTRACT_MISMATCH", true, BASE.plusSeconds(1), 0.0));
        OutboxDeliveryState parked = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PARKED, parked.status());
        assertEquals(1, parked.attemptCount());
        assertEquals(0, parked.replayCount());

        List<UUID> unauthorized = List.of(
                fixture.disabledMember(), fixture.inactiveMember(), fixture.nonMember(), otherTenant.activeMember());
        for (UUID actor : unauthorized) {
            OutboxRejectedException rejected = assertThrows(
                    OutboxRejectedException.class,
                    () -> dispatcher.replay(tenant, actor, PROJECTION, eventId, BASE.plusSeconds(10)));
            assertEquals(OutboxErrorCode.OUTBOX_REPLAY_UNAUTHORIZED, rejected.code());
        }
        OutboxDeliveryState unchanged = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PARKED, unchanged.status());
        assertEquals(0, unchanged.replayCount());
        runtimeRead(fixture, active, connection -> {
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.replay_audit"));
            return null;
        });
        assertFalse(dispatcher.replay(tenant, active, PROJECTION, UUID.randomUUID(), BASE.plusSeconds(10)));

        Instant replayTime = BASE.plusSeconds(20);
        assertTrue(dispatcher.replay(tenant, active, PROJECTION, eventId, replayTime));
        OutboxDeliveryState replayed = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PENDING, replayed.status());
        assertEquals(1, replayed.attemptCount());
        assertEquals(1, replayed.replayCount());
        assertEquals(replayTime, replayed.nextAttemptAt());
        assertNull(replayed.parkedAt());
        assertNull(replayed.lastErrorCode());
        assertFalse(dispatcher.replay(tenant, active, PROJECTION, eventId, replayTime.plusSeconds(1)));
        runtimeRead(fixture, active, connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT actor_id, prior_attempt_count, prior_replay_count, replayed_at "
                            + "FROM runtime.replay_audit WHERE tenant_id = ? AND consumer = ? AND event_id = ?")) {
                statement.setObject(1, tenant);
                statement.setString(2, PROJECTION);
                statement.setObject(3, eventId);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(active, row.getObject(1, UUID.class));
                    assertEquals(1, row.getInt(2));
                    assertEquals(0, row.getInt(3));
                    assertEquals(replayTime, row.getTimestamp(4).toInstant());
                    assertFalse(row.next());
                }
            }
            return null;
        });

        Instant due = replayTime;
        for (int attempt = 2; attempt <= 15; attempt++) {
            ClaimedOutboxDelivery claimed = dispatcher
                    .claimNext("worker-1", PROJECTION, due, policy.defaultLease())
                    .orElseThrow();
            assertEquals(attempt, claimed.attemptCount());
            assertEquals(1, claimed.replayCount());
            assertTrue(dispatcher.retry(claimed, "HANDLER_TRANSIENT", false, due, 0.0));
            OutboxDeliveryState state = dispatcher.readState(tenant, active, PROJECTION, eventId);
            assertEquals(OutboxDeliveryStatus.PENDING, state.status());
            assertEquals(attempt, state.attemptCount());
            assertEquals(1, state.replayCount());
            due = state.nextAttemptAt();
        }
        ClaimedOutboxDelivery finalClaim = dispatcher
                .claimNext("worker-1", PROJECTION, due, policy.defaultLease())
                .orElseThrow();
        assertEquals(16, finalClaim.attemptCount());
        assertTrue(dispatcher.retry(finalClaim, "HANDLER_TRANSIENT", false, due, 0.0));
        OutboxDeliveryState exhaustedAfterReplay = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PARKED, exhaustedAfterReplay.status());
        assertEquals(16, exhaustedAfterReplay.attemptCount());
        assertEquals(1, exhaustedAfterReplay.replayCount());
        assertEquals(due, exhaustedAfterReplay.parkedAt());

        Instant secondReplay = due.plusSeconds(10);
        assertTrue(dispatcher.replay(tenant, active, PROJECTION, eventId, secondReplay));
        OutboxDeliveryState secondBudget = dispatcher.readState(tenant, active, PROJECTION, eventId);
        assertEquals(OutboxDeliveryStatus.PENDING, secondBudget.status());
        assertEquals(16, secondBudget.attemptCount());
        assertEquals(2, secondBudget.replayCount());
        assertEquals(secondReplay, secondBudget.nextAttemptAt());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    2, number(connection, "SELECT count(*) FROM runtime.replay_audit WHERE event_id = ?", eventId));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.replay_audit WHERE event_id = ? "
                                    + "AND prior_attempt_count = 16 AND prior_replay_count = 1",
                            eventId));
            return null;
        });
    }

    @Test
    void concurrentClaimsHaveSingleWinnerAndConsumersCompleteIndependently() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID eventId = publish(fixture, "concurrent-event", 1, "{}", BASE).eventId();
        int workers = 4;
        CyclicBarrier barrier = new CyclicBarrier(workers);
        ExecutorService executor = Executors.newFixedThreadPool(workers);
        try {
            List<Future<ClaimedOutboxDelivery>> futures = new ArrayList<>();
            for (int index = 0; index < workers; index++) {
                int worker = index;
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return dispatcher
                            .claimNext("worker-" + worker, PROJECTION, BASE, policy.defaultLease())
                            .orElse(null);
                }));
            }
            List<ClaimedOutboxDelivery> winners = new ArrayList<>();
            for (Future<ClaimedOutboxDelivery> future : futures) {
                ClaimedOutboxDelivery result = future.get(20, TimeUnit.SECONDS);
                if (result != null) winners.add(result);
            }
            assertEquals(1, winners.size(), "Exactly one worker may claim a delivery");
            ClaimedOutboxDelivery winner = winners.getFirst();
            assertEquals(eventId, winner.eventId());
            assertEquals(1, winner.attemptCount());
            OutboxDeliveryState projection = dispatcher.readState(tenant, active, PROJECTION, eventId);
            assertEquals(OutboxDeliveryStatus.LEASED, projection.status());
            assertEquals(1, projection.attemptCount());
            assertNotNull(projection.leaseOwner());
            assertTrue(projection.leaseOwner().startsWith("worker-"));
            assertEquals(winner.leaseToken(), projection.leaseToken());
            assertTrue(dispatcher.complete(winner, BASE.plusSeconds(1)));
            OutboxDeliveryState audit = dispatcher.readState(tenant, active, AUDIT, eventId);
            assertEquals(OutboxDeliveryStatus.PENDING, audit.status());
            assertEquals(0, audit.attemptCount());
            ClaimedOutboxDelivery auditDelivery = dispatcher
                    .claimNext("audit-worker", AUDIT, BASE.plusSeconds(2), policy.defaultLease())
                    .orElseThrow();
            assertEquals(AUDIT, auditDelivery.consumer());
            assertEquals(1, auditDelivery.attemptCount());
            assertTrue(dispatcher.complete(auditDelivery, BASE.plusSeconds(3)));
            assertEquals(
                    OutboxDeliveryStatus.COMPLETED,
                    dispatcher.readState(tenant, active, AUDIT, eventId).status());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    void perStreamOrderingParksOnlyItsOwnStreamAndReplayRestoresOrder() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        UUID first = publish(fixture, "stream-a", 1, "{}", BASE).eventId();
        UUID second = publish(fixture, "stream-a", 2, "{}", BASE.plusSeconds(1)).eventId();
        UUID other = publish(fixture, "stream-b", 1, "{}", BASE.plusSeconds(2)).eventId();

        ClaimedOutboxDelivery head = dispatcher
                .claimNext("worker-1", PROJECTION, BASE, policy.defaultLease())
                .orElseThrow();
        assertEquals(first, head.eventId());
        assertTrue(dispatcher.retry(head, "CONTRACT_MISMATCH", true, BASE.plusSeconds(1), 0.0));

        ClaimedOutboxDelivery otherDelivery = dispatcher
                .claimNext("worker-1", PROJECTION, BASE.plusSeconds(2), policy.defaultLease())
                .orElseThrow();
        assertEquals(other, otherDelivery.eventId(), "A parked stream head must not block another stream");
        assertTrue(dispatcher.complete(otherDelivery, BASE.plusSeconds(3)));
        assertTrue(
                dispatcher
                        .claimNext("worker-1", PROJECTION, BASE.plusSeconds(4), policy.defaultLease())
                        .isEmpty(),
                "Later sequence of the parked stream must not overtake its blocked head");

        List<UUID> auditOrder = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            ClaimedOutboxDelivery auditDelivery = dispatcher
                    .claimNext("audit-worker", AUDIT, BASE.plusSeconds(5 + index), policy.defaultLease())
                    .orElseThrow();
            auditOrder.add(auditDelivery.eventId());
            assertTrue(dispatcher.complete(auditDelivery, BASE.plusSeconds(5 + index)));
        }
        assertEquals(List.of(first, second, other), auditOrder, "The independent consumer keeps its own order");
        assertTrue(dispatcher
                .claimNext("worker-1", PROJECTION, BASE.plusSeconds(10), policy.defaultLease())
                .isEmpty());

        Instant replayTime = BASE.plusSeconds(20);
        assertTrue(dispatcher.replay(tenant, active, PROJECTION, first, replayTime));
        OutboxDeliveryState replayed = dispatcher.readState(tenant, active, PROJECTION, first);
        assertEquals(OutboxDeliveryStatus.PENDING, replayed.status());
        assertEquals(1, replayed.attemptCount());
        assertEquals(1, replayed.replayCount());
        assertNull(replayed.lastErrorCode());

        ClaimedOutboxDelivery replayedHead = dispatcher
                .claimNext("worker-1", PROJECTION, replayTime, policy.defaultLease())
                .orElseThrow();
        assertEquals(first, replayedHead.eventId());
        assertEquals(2, replayedHead.attemptCount());
        assertEquals(1, replayedHead.replayCount());
        assertTrue(dispatcher.complete(replayedHead, BASE.plusSeconds(21)));
        ClaimedOutboxDelivery follower = dispatcher
                .claimNext("worker-1", PROJECTION, BASE.plusSeconds(22), policy.defaultLease())
                .orElseThrow();
        assertEquals(second, follower.eventId());
        assertEquals(2, follower.aggregateSequence());
        assertTrue(dispatcher.complete(follower, BASE.plusSeconds(23)));
        assertEquals(
                OutboxDeliveryStatus.COMPLETED,
                dispatcher.readState(tenant, active, PROJECTION, second).status());
        assertTrue(dispatcher
                .claimNext("worker-1", PROJECTION, BASE.plusSeconds(24), policy.defaultLease())
                .isEmpty());
    }

    @Test
    void tenantIsolationAndLeastPrivilegeDmlDenialsHold() throws Exception {
        Fixture first = newFixture();
        Fixture second = newFixture();
        UUID tenantOne = first.tenant();
        UUID tenantTwo = second.tenant();
        UUID firstEvent = publish(first, "isolation-one", 1, "{}", BASE).eventId();
        UUID secondEvent = publish(second, "isolation-two", 1, "{}", BASE).eventId();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        assertNull(dispatcher.readState(tenantOne, first.activeMember(), PROJECTION, secondEvent));
        assertNotNull(dispatcher.readState(tenantTwo, second.activeMember(), PROJECTION, secondEvent));

        runtimeRead(first, first.activeMember(), connection -> {
            assertEquals(
                    0, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", secondEvent));
            assertEquals(
                    0,
                    number(connection, "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?", secondEvent));
            assertEquals(
                    0,
                    number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", firstEvent) - 1);
            return null;
        });
        runtimeRaw(connection -> {
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.outbox_event"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.outbox_delivery"));
            return null;
        });
        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, tenantOne, first.activeMember());
            assertTrue(number(connection, "SELECT count(*) FROM runtime.work_schedule WHERE tenant_id = ?", tenantOne)
                    > 0);
            expectSqlStateIsolated(
                    connection,
                    "42501",
                    "INSERT INTO runtime.outbox_event (tenant_id, event_id, producer, event_type, event_version, "
                            + "aggregate_type, aggregate_id, aggregate_sequence, payload, occurred_at, correlation_id, "
                            + "created_at) VALUES ('" + tenantTwo + "', '" + UUID.randomUUID()
                            + "', 'tenancy', '" + EVENT_TYPE + "', 1, 'tenant-setting', 'mismatch', 99, '{}', now(), '"
                            + UUID.randomUUID() + "', now())");
            assertEquals(
                    0,
                    update(
                            connection,
                            "UPDATE runtime.outbox_delivery SET last_error_code = 'HACK' "
                                    + "WHERE tenant_id = ? AND event_id = ?",
                            tenantTwo,
                            secondEvent));
            assertEquals(
                    0,
                    update(
                            connection,
                            "DELETE FROM runtime.outbox_delivery WHERE tenant_id = ? AND event_id = ?",
                            tenantTwo,
                            secondEvent));
            expectSqlStateIsolated(
                    connection,
                    "42501",
                    "INSERT INTO runtime.inbox (tenant_id, consumer, event_id, processed_at) VALUES ('" + tenantTwo
                            + "', 'projection', '" + UUID.randomUUID() + "', now())");
            connection.rollback();
        }
        runtimeRead(second, second.activeMember(), connection -> {
            assertEquals(
                    2,
                    number(connection, "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?", secondEvent));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ? "
                                    + "AND last_error_code IS NOT NULL",
                            secondEvent));
            return null;
        });
        runtimeRead(first, first.activeMember(), connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ? AND consumer = ?",
                            firstEvent,
                            PROJECTION));
            return null;
        });
    }

    @Test
    void retentionSweepDeletesOnlyCompletedOldDeliveriesAndOrphanEvents() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcOutboxDispatcher dispatcher = new JdbcOutboxDispatcher(runtime, registry, policy);
        Instant twoHoursAgo = BASE.minus(Duration.ofHours(2));
        Instant tenMinutesAgo = BASE.minus(Duration.ofMinutes(10));
        Instant fiveMinutesAgo = BASE.minus(Duration.ofMinutes(5));
        Instant cutoff = BASE.minus(Duration.ofHours(1));

        Instant oldFirst = twoHoursAgo.plusSeconds(10);
        Instant oldSecond = twoHoursAgo.plusSeconds(20);
        UUID oldCompleted = publish(fixture, "retention-old-completed", 1, "{}", twoHoursAgo)
                .eventId();
        UUID oldMixed =
                publish(fixture, "retention-old-mixed", 1, "{}", oldFirst).eventId();
        completeBoth(dispatcher, tenant, oldCompleted, oldSecond);
        ClaimedOutboxDelivery projection = dispatcher
                .claimNext("worker", PROJECTION, oldSecond, policy.defaultLease())
                .orElseThrow();
        assertEquals(oldMixed, projection.eventId());
        assertTrue(dispatcher.complete(projection, oldSecond));
        ClaimedOutboxDelivery audit = dispatcher
                .claimNext("worker", AUDIT, oldSecond, policy.defaultLease())
                .orElseThrow();
        assertEquals(oldMixed, audit.eventId());
        assertTrue(dispatcher.retry(audit, "CONTRACT_MISMATCH", true, oldSecond, 0.0));
        UUID boundaryCompleted = publish(fixture, "retention-boundary-completed", 1, "{}", twoHoursAgo.plusSeconds(30))
                .eventId();
        completeBoth(dispatcher, tenant, boundaryCompleted, cutoff);
        UUID recentCompleted = publish(fixture, "retention-recent-completed", 1, "{}", tenMinutesAgo)
                .eventId();
        completeBoth(dispatcher, tenant, recentCompleted, fiveMinutesAgo);
        UUID oldPending =
                publish(fixture, "retention-old-pending", 1, "{}", twoHoursAgo).eventId();
        assertNotNull(oldPending);
        UUID oldOrphan = UUID.randomUUID();
        UUID boundaryOrphan = UUID.randomUUID();
        ownerInTenant(tenant, active, connection -> {
            insertOrphanEvent(connection, tenant, oldOrphan, twoHoursAgo);
            insertOrphanEvent(connection, tenant, boundaryOrphan, cutoff);
            return null;
        });
        UUID inboxEvent = UUID.randomUUID();
        UUID replayEvent = UUID.randomUUID();
        transactions.inTenant(tenant, active, connection -> {
            assertEquals(
                    1,
                    update(
                            connection,
                            "INSERT INTO runtime.inbox (tenant_id, consumer, event_id, processed_at) "
                                    + "VALUES (?, 'projection', ?, ?)",
                            tenant,
                            inboxEvent,
                            Timestamp.from(BASE.minus(Duration.ofDays(2)))));
            assertEquals(
                    1,
                    update(
                            connection,
                            "INSERT INTO runtime.replay_audit (tenant_id, consumer, event_id, actor_id, "
                                    + "prior_attempt_count, prior_replay_count, replayed_at) "
                                    + "VALUES (?, 'audit', ?, ?, 1, 7, ?)",
                            tenant,
                            replayEvent,
                            active,
                            Timestamp.from(twoHoursAgo)));
            return null;
        });

        assertEquals(3, dispatcher.sweepRetention(tenant, active, BASE));

        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    0,
                    number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", oldCompleted));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?",
                            oldCompleted));
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", oldMixed));
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?", oldMixed));
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT consumer, status, attempt_count FROM runtime.outbox_delivery WHERE event_id = ?")) {
                statement.setObject(1, oldMixed);
                try (ResultSet row = statement.executeQuery()) {
                    assertTrue(row.next());
                    assertEquals(AUDIT, row.getString(1));
                    assertEquals("PARKED", row.getString(2));
                    assertEquals(1, row.getInt(3));
                    assertFalse(row.next());
                }
            }
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?",
                            recentCompleted));
            assertEquals(
                    2,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?",
                            recentCompleted));
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", oldPending));
            assertEquals(
                    2,
                    number(connection, "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?", oldPending));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?",
                            boundaryCompleted));
            assertEquals(
                    2,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_delivery WHERE event_id = ?",
                            boundaryCompleted));
            assertEquals(
                    0, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", oldOrphan));
            assertEquals(
                    1,
                    number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE event_id = ?", boundaryOrphan));
            assertEquals(1, number(connection, "SELECT count(*) FROM runtime.inbox WHERE event_id = ?", inboxEvent));
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.replay_audit WHERE event_id = ?", replayEvent));
            return null;
        });
    }

    @Test
    void commandIdempotencyBindsScopeReplaysAndRejectsConflictsAndRevocation() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        RuntimeMetrics metrics = new RuntimeMetrics(meterRegistry);
        JdbcCommandIdempotency idempotency =
                new JdbcCommandIdempotency(runtime, CommandIdempotencyPolicy.PRODUCTION, metrics);
        String contract = "tenancy.task.create";
        String key = "cmd-key-" + UUID.randomUUID();
        CommandScope scope = new CommandScope(tenant, UUID.randomUUID(), UUID.randomUUID());
        String fingerprint = CommandFingerprint.compute(scope, contract, 1, "{\"name\":\"task\"}");
        CommandIdempotencyRequest request =
                new CommandIdempotencyRequest(scope, active, contract, 1, key, fingerprint, BASE);
        UUID correlation = UUID.randomUUID();
        UUID auditRecord = UUID.randomUUID();
        CommandExecutionResult first = idempotency.execute(request, membershipAuthorization(fixture), connection -> {
            assertEquals(tenant.toString(), currentSetting(connection, "app.tenant_id"));
            assertEquals(active.toString(), currentSetting(connection, "app.user_id"));
            insertCommandEffect(connection, tenant, active, contract, key, "created", BASE);
            insertAudit(connection, tenant, active, auditRecord, correlation, BASE);
            publisher.publish(connection, tenant, message("cmd-agg", 1, "{}", correlation, BASE), BASE);
            return new CommandResult("command:" + key, 7);
        });
        assertEquals("command:" + key, first.resultReference());
        assertEquals(7, first.resultRevision());
        assertFalse(first.replayed());

        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    "COMPLETED",
                    text(
                            connection,
                            "SELECT status FROM runtime.command_idempotency WHERE tenant_id = ? AND actor_id = ? "
                                    + "AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    "command:" + key,
                    text(
                            connection,
                            "SELECT result_reference FROM runtime.command_idempotency WHERE tenant_id = ? "
                                    + "AND actor_id = ? AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    7,
                    number(
                            connection,
                            "SELECT result_revision FROM runtime.command_idempotency WHERE tenant_id = ? "
                                    + "AND actor_id = ? AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    BASE.plus(Duration.ofHours(24)),
                    timestamp(
                            connection,
                            "SELECT expires_at FROM runtime.command_idempotency WHERE tenant_id = ? AND actor_id = ? "
                                    + "AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.command_effects WHERE tenant_id = ? "
                                    + "AND actor_id = ? AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    1,
                    number(connection, "SELECT count(*) FROM audit.tenant_records WHERE record_id = ?", auditRecord));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ? AND aggregate_id = ?",
                            tenant,
                            "cmd-agg"));
            assertEquals(
                    2,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_delivery d JOIN runtime.outbox_event e "
                                    + "ON e.tenant_id = d.tenant_id AND e.event_id = d.event_id "
                                    + "WHERE d.tenant_id = ? AND e.aggregate_id = ?",
                            tenant,
                            "cmd-agg"));
            assertEquals(
                    BASE,
                    timestamp(connection, "SELECT next_due_at FROM runtime.work_schedule WHERE tenant_id = ?", tenant));
            return null;
        });
        try (Connection connection = owner.getConnection();
                Statement statement = connection.createStatement()) {
            assertEquals(
                    0,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM information_schema.columns
                            WHERE table_schema = 'runtime' AND table_name = 'command_idempotency'
                              AND column_name IN ('payload', 'request_body', 'response_body', 'request', 'response')
                            """));
        }

        CommandIdempotencyRequest replayRequest =
                new CommandIdempotencyRequest(scope, active, contract, 1, key, fingerprint, BASE.plusSeconds(30));
        CommandExecutionResult replay =
                idempotency.execute(replayRequest, membershipAuthorization(fixture), connection -> {
                    throw new AssertionError("replay must not run effects");
                });
        assertEquals("command:" + key, replay.resultReference());
        assertEquals(7, replay.resultRevision());
        assertTrue(replay.replayed());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.command_effects WHERE tenant_id = ?",
                            tenant));
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ?", tenant));
            return null;
        });

        CommandIdempotencyRequest differentInput = new CommandIdempotencyRequest(
                scope,
                active,
                contract,
                1,
                key,
                CommandFingerprint.compute(scope, contract, 1, "{\"name\":\"other\"}"),
                BASE.plusSeconds(31));
        assertIdempotencyFailure(
                IdempotencyErrorCode.IDEMPOTENCY_CONFLICT,
                () -> idempotency.execute(differentInput, membershipAuthorization(fixture), connection -> {
                    throw new AssertionError("conflict must not run effects");
                }));
        CommandIdempotencyRequest differentVersion =
                new CommandIdempotencyRequest(scope, active, contract, 2, key, fingerprint, BASE.plusSeconds(32));
        assertIdempotencyFailure(
                IdempotencyErrorCode.IDEMPOTENCY_CONFLICT,
                () -> idempotency.execute(differentVersion, membershipAuthorization(fixture), connection -> {
                    throw new AssertionError("conflict must not run effects");
                }));
        CommandIdempotencyRequest differentScope = new CommandIdempotencyRequest(
                CommandScope.ofTenant(tenant),
                active,
                contract,
                1,
                key,
                CommandFingerprint.compute(CommandScope.ofTenant(tenant), contract, 1, "{\"name\":\"task\"}"),
                BASE.plusSeconds(33));
        assertIdempotencyFailure(
                IdempotencyErrorCode.IDEMPOTENCY_CONFLICT,
                () -> idempotency.execute(differentScope, membershipAuthorization(fixture), connection -> {
                    throw new AssertionError("conflict must not run effects");
                }));
        assertEquals(
                3.0,
                meterRegistry
                        .find("authority.runtime.idempotency.conflicts")
                        .tag("contract", contract)
                        .counter()
                        .count());

        ownerInTenant(
                tenant,
                active,
                connection -> update(
                        connection,
                        "UPDATE tenancy.memberships SET disabled_at = ? WHERE tenant_id = ? AND user_id = ?",
                        Timestamp.from(BASE.plusSeconds(60)),
                        tenant,
                        active));
        assertIdempotencyFailure(
                IdempotencyErrorCode.IDEMPOTENCY_AUTHORIZATION_DENIED,
                () -> idempotency.execute(replayRequest, membershipAuthorization(fixture), connection -> {
                    throw new AssertionError("revoked replay must not run effects");
                }));
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.command_effects WHERE tenant_id = ?",
                            tenant));
            assertEquals(
                    1, number(connection, "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ?", tenant));
            return null;
        });
    }

    @Test
    void commandIdempotencySerializesConcurrentEqualRequestsAndReleasesRolledBackAttempts() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        UUID active = fixture.activeMember();
        JdbcCommandIdempotency idempotency = new JdbcCommandIdempotency(runtime, CommandIdempotencyPolicy.PRODUCTION);
        String contract = "tenancy.task.create";
        String key = "cmd-key-" + UUID.randomUUID();
        CommandScope scope = CommandScope.ofTenant(tenant);
        String fingerprint = CommandFingerprint.compute(scope, contract, 1, "{\"name\":\"concurrent\"}");
        CommandIdempotencyRequest request =
                new CommandIdempotencyRequest(scope, active, contract, 1, key, fingerprint, BASE);
        AtomicInteger effects = new AtomicInteger();
        int workers = 2;
        CyclicBarrier barrier = new CyclicBarrier(workers);
        ExecutorService executor = Executors.newFixedThreadPool(workers);
        try {
            List<Future<CommandExecutionResult>> futures = new ArrayList<>();
            for (int index = 0; index < workers; index++) {
                futures.add(executor.submit(() -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return idempotency.execute(request, membershipAuthorization(fixture), connection -> {
                        int attempt = effects.incrementAndGet();
                        insertCommandEffect(connection, tenant, active, contract, key, "run-" + attempt, BASE);
                        LockSupport.parkNanos(150_000_000L);
                        return new CommandResult("command:concurrent", 1);
                    });
                }));
            }
            int replays = 0;
            for (Future<CommandExecutionResult> future : futures) {
                CommandExecutionResult result = future.get(10, TimeUnit.SECONDS);
                assertEquals("command:concurrent", result.resultReference());
                assertEquals(1, result.resultRevision());
                if (result.replayed()) replays++;
            }
            assertEquals(1, replays, "Exactly one concurrent equal request must be a replay");
            assertEquals(1, effects.get(), "Effects must execute only once for a concurrent command key");
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.command_effects WHERE tenant_id = ? "
                                    + "AND idempotency_key = ?",
                            tenant,
                            key));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? "
                                    + "AND idempotency_key = ?",
                            tenant,
                            key));
            return null;
        });

        String rollbackKey = "cmd-key-" + UUID.randomUUID();
        CommandIdempotencyRequest rollbackRequest = new CommandIdempotencyRequest(
                scope,
                active,
                contract,
                1,
                rollbackKey,
                CommandFingerprint.compute(scope, contract, 1, "{\"name\":\"rollback\"}"),
                BASE.plusSeconds(5));
        UUID auditRecord = UUID.randomUUID();
        CommandIdempotencyException sqlFailure = assertThrows(
                CommandIdempotencyException.class,
                () -> idempotency.execute(rollbackRequest, membershipAuthorization(fixture), connection -> {
                    insertCommandEffect(connection, tenant, active, contract, rollbackKey, "never", BASE);
                    insertAudit(connection, tenant, active, auditRecord, UUID.randomUUID(), BASE);
                    publisher.publish(
                            connection, tenant, message("cmd-rollback", 1, "{}", UUID.randomUUID(), BASE), BASE);
                    throw new SQLException("injected command effect failure");
                }));
        assertEquals(IdempotencyErrorCode.IDEMPOTENCY_PERSISTENCE_FAILED, sqlFailure.code());
        String runtimeKey = "cmd-key-" + UUID.randomUUID();
        CommandIdempotencyRequest runtimeRequest = new CommandIdempotencyRequest(
                scope,
                active,
                contract,
                1,
                runtimeKey,
                CommandFingerprint.compute(scope, contract, 1, "{\"name\":\"runtime\"}"),
                BASE.plusSeconds(6));
        IllegalStateException runtimeFailure = assertThrows(
                IllegalStateException.class,
                () -> idempotency.execute(runtimeRequest, membershipAuthorization(fixture), connection -> {
                    insertCommandEffect(connection, tenant, active, contract, runtimeKey, "never", BASE);
                    throw new IllegalStateException("injected runtime failure");
                }));
        assertEquals("injected runtime failure", runtimeFailure.getMessage());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? "
                                    + "AND idempotency_key IN (?, ?)",
                            tenant,
                            rollbackKey,
                            runtimeKey));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.command_effects WHERE tenant_id = ? "
                                    + "AND idempotency_key IN (?, ?)",
                            tenant,
                            rollbackKey,
                            runtimeKey));
            assertEquals(
                    0,
                    number(connection, "SELECT count(*) FROM audit.tenant_records WHERE record_id = ?", auditRecord));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ? AND aggregate_id = ?",
                            tenant,
                            "cmd-rollback"));
            return null;
        });
        CommandExecutionResult recovered =
                idempotency.execute(rollbackRequest, membershipAuthorization(fixture), connection -> {
                    insertCommandEffect(connection, tenant, active, contract, rollbackKey, "recovered", BASE);
                    return new CommandResult("command:recovered", 1);
                });
        assertEquals("command:recovered", recovered.resultReference());
        assertFalse(recovered.replayed());
        runtimeRead(fixture, active, connection -> {
            assertEquals(
                    "recovered",
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.command_effects WHERE tenant_id = ? "
                                    + "AND idempotency_key = ?",
                            tenant,
                            rollbackKey));
            return null;
        });
    }

    @Test
    void commandIdempotencyExpiresKeysAndIsolatesTenantsAndActors() throws Exception {
        Fixture first = newFixture();
        Fixture second = newFixture();
        UUID tenant = first.tenant();
        UUID active = first.activeMember();
        JdbcCommandIdempotency idempotency = new JdbcCommandIdempotency(runtime, CommandIdempotencyPolicy.PRODUCTION);
        String contract = "tenancy.task.create";
        String key = "cmd-key-" + UUID.randomUUID();
        CommandScope scope = CommandScope.ofTenant(tenant);
        String fingerprint = CommandFingerprint.compute(scope, contract, 1, "{\"name\":\"expiry\"}");
        CommandAuthorization allow = connection -> true;
        AtomicInteger effects = new AtomicInteger();
        CommandExecutionResult firstRun = idempotency.execute(
                new CommandIdempotencyRequest(scope, active, contract, 1, key, fingerprint, BASE),
                membershipAuthorization(first),
                connection -> {
                    effects.incrementAndGet();
                    insertCommandEffect(connection, tenant, active, contract, key, "first", BASE);
                    return new CommandResult("command:first", 1);
                });
        assertFalse(firstRun.replayed());
        Instant afterExpiry = BASE.plus(Duration.ofHours(24)).plusSeconds(1);
        CommandExecutionResult expiredRun = idempotency.execute(
                new CommandIdempotencyRequest(scope, active, contract, 1, key, fingerprint, afterExpiry),
                membershipAuthorization(first),
                connection -> {
                    effects.incrementAndGet();
                    upsertCommandEffect(connection, tenant, active, contract, key, "second", afterExpiry);
                    return new CommandResult("command:second", 2);
                });
        assertFalse(expiredRun.replayed(), "An expired key must no longer be replayable");
        assertEquals("command:second", expiredRun.resultReference());
        assertEquals(2, effects.get());
        runtimeRead(first, active, connection -> {
            assertEquals(
                    "second",
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.command_effects WHERE tenant_id = ? "
                                    + "AND actor_id = ? AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    afterExpiry.plus(Duration.ofHours(24)),
                    timestamp(
                            connection,
                            "SELECT expires_at FROM runtime.command_idempotency WHERE tenant_id = ? AND actor_id = ? "
                                    + "AND command_contract = ? AND idempotency_key = ?",
                            tenant,
                            active,
                            contract,
                            key));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? "
                                    + "AND idempotency_key = ?",
                            tenant,
                            key));
            return null;
        });

        CommandExecutionResult otherActor = idempotency.execute(
                new CommandIdempotencyRequest(scope, first.disabledMember(), contract, 1, key, fingerprint, BASE),
                allow,
                connection -> {
                    insertCommandEffect(connection, tenant, first.disabledMember(), contract, key, "other-actor", BASE);
                    return new CommandResult("command:other-actor", 3);
                });
        assertFalse(otherActor.replayed());
        Fixture otherTenant = second;
        CommandScope otherScope = CommandScope.ofTenant(otherTenant.tenant());
        CommandExecutionResult otherTenantResult = idempotency.execute(
                new CommandIdempotencyRequest(
                        otherScope,
                        otherTenant.activeMember(),
                        contract,
                        1,
                        key,
                        CommandFingerprint.compute(otherScope, contract, 1, "{\"name\":\"expiry\"}"),
                        BASE),
                membershipAuthorization(otherTenant),
                connection -> {
                    insertCommandEffect(
                            connection,
                            otherTenant.tenant(),
                            otherTenant.activeMember(),
                            contract,
                            key,
                            "other-tenant",
                            BASE);
                    return new CommandResult("command:other-tenant", 4);
                });
        assertFalse(otherTenantResult.replayed());
        runtimeRead(first, active, connection -> {
            assertEquals(
                    2,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? AND idempotency_key = ?",
                            tenant,
                            key));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? AND idempotency_key = ?",
                            otherTenant.tenant(),
                            key));
            return null;
        });
        runtimeRead(second, second.activeMember(), connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? AND idempotency_key = ?",
                            second.tenant(),
                            key));
            return null;
        });
        runtimeRaw(connection -> {
            assertEquals(
                    0,
                    number(connection, "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ?", tenant));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ?",
                            second.tenant()));
            return null;
        });
        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, tenant, active);
            expectSqlStateIsolated(
                    connection,
                    "23514",
                    "INSERT INTO runtime.command_idempotency (tenant_id, actor_id, command_contract, command_version, "
                            + "idempotency_key, company_id, site_id, request_fingerprint, status, created_at, expires_at) "
                            + "VALUES ('" + tenant + "', '" + active
                            + "', 'tenancy.task.create', 1, 'bad-site-key', NULL, '"
                            + UUID.randomUUID() + "', '" + "a".repeat(64)
                            + "', 'IN_PROGRESS', now(), now() + interval '1 hour')");
            expectSqlStateIsolated(
                    connection,
                    "23514",
                    "INSERT INTO runtime.command_idempotency (tenant_id, actor_id, command_contract, command_version, "
                            + "idempotency_key, company_id, site_id, request_fingerprint, status, created_at, expires_at) "
                            + "VALUES ('" + tenant + "', '" + active
                            + "', 'tenancy.task.create', 0, 'bad-version-key', NULL, NULL, '"
                            + "a".repeat(64) + "', 'IN_PROGRESS', now(), now() + interval '1 hour')");
            expectSqlStateIsolated(
                    connection,
                    "42501",
                    "INSERT INTO runtime.command_idempotency (tenant_id, actor_id, command_contract, command_version, "
                            + "idempotency_key, company_id, site_id, request_fingerprint, status, created_at, expires_at) "
                            + "VALUES ('" + second.tenant() + "', '" + active
                            + "', 'tenancy.task.create', 1, 'other-tenant-key', NULL, NULL, '"
                            + "a".repeat(64) + "', 'IN_PROGRESS', now(), now() + interval '1 hour')");
            connection.rollback();
        }
    }

    @Test
    void runtimeMetricsAndSchedulerTrackMisfiresReclaimsStaleCompletionsAndDuplicates() throws Exception {
        Fixture fixture = newFixture();
        UUID tenant = fixture.tenant();
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        RuntimeMetrics metrics = new RuntimeMetrics(meterRegistry);
        JdbcOutboxDispatcher dispatcher =
                new JdbcOutboxDispatcher(runtime, registry, policy, metrics, SchedulerPolicy.PRODUCTION);
        JdbcRuntimeScheduler scheduler = new JdbcRuntimeScheduler();
        UUID eventId = publish(fixture, "metrics-agg", 1, "{}", BASE).eventId();

        List<UUID> due = transactions.schedulerMetadata(connection -> scheduler.dueTenants(connection, BASE, 10));
        assertTrue(due.contains(tenant));
        Instant delayed = BASE.plusSeconds(5);
        ClaimedOutboxDelivery first = dispatcher
                .claimNext("metrics-worker-a", PROJECTION, delayed, policy.defaultLease())
                .orElseThrow();
        assertEquals(eventId, first.eventId());
        assertEquals(1, first.attemptCount());
        assertEquals(
                1.0,
                meterRegistry
                        .find("authority.runtime.scheduler.misfires")
                        .counter()
                        .count());
        assertEquals(
                1.0,
                meterRegistry
                        .find("authority.runtime.outbox.attempts")
                        .tag("consumer", PROJECTION)
                        .counter()
                        .count());
        assertEquals(1.0, gauge(meterRegistry, "authority.runtime.outbox.pending.deliveries", PROJECTION));
        assertEquals(1.0, gauge(meterRegistry, "authority.runtime.outbox.pending.deliveries", AUDIT));
        assertEquals(5.0, gauge(meterRegistry, "authority.runtime.outbox.oldest.pending.age.seconds", AUDIT));
        assertEquals(5.0, gauge(meterRegistry, "authority.runtime.outbox.consumer.lag.seconds", PROJECTION));
        assertEquals(0.0, gauge(meterRegistry, "authority.runtime.outbox.parked.deliveries", PROJECTION));
        assertEquals(0.0, gauge(meterRegistry, "authority.runtime.outbox.blocked.streams", PROJECTION));

        Instant reclaimAt = BASE.plusSeconds(40);
        ClaimedOutboxDelivery reclaimed = dispatcher
                .claimNext("metrics-worker-b", PROJECTION, reclaimAt, policy.defaultLease())
                .orElseThrow();
        assertEquals(eventId, reclaimed.eventId());
        assertEquals(2, reclaimed.attemptCount());
        assertFalse(first.leaseToken().equals(reclaimed.leaseToken()));
        assertEquals(
                1.0,
                meterRegistry
                        .find("authority.runtime.outbox.lease.reclaims")
                        .tag("consumer", PROJECTION)
                        .counter()
                        .count());
        assertEquals(
                2.0,
                meterRegistry
                        .find("authority.runtime.outbox.attempts")
                        .tag("consumer", PROJECTION)
                        .counter()
                        .count());
        assertFalse(dispatcher.complete(first, BASE.plusSeconds(41)));
        assertEquals(
                1.0,
                meterRegistry
                        .find("authority.runtime.outbox.stale.completions")
                        .tag("consumer", PROJECTION)
                        .counter()
                        .count());

        JdbcConsumerInbox inbox = new JdbcConsumerInbox(metrics);
        InboxOutcome applied = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection ->
                        inbox.consume(connection, tenant, PROJECTION, eventId, BASE.plusSeconds(42), effect -> {}));
        assertEquals(InboxOutcome.APPLIED, applied);
        InboxOutcome duplicate = transactions.inTenant(
                tenant,
                OutboxContext.SCHEDULER_ACTOR_ID,
                connection ->
                        inbox.consume(connection, tenant, PROJECTION, eventId, BASE.plusSeconds(43), effect -> {}));
        assertEquals(InboxOutcome.DUPLICATE, duplicate);
        assertEquals(
                1.0,
                meterRegistry
                        .find("authority.runtime.inbox.duplicates")
                        .tag("consumer", PROJECTION)
                        .counter()
                        .count());

        assertTrue(dispatcher.complete(reclaimed, BASE.plusSeconds(44)));
        assertEquals(0.0, gauge(meterRegistry, "authority.runtime.outbox.pending.deliveries", PROJECTION));
        assertEquals(1.0, gauge(meterRegistry, "authority.runtime.outbox.pending.deliveries", AUDIT));
        assertTrue(meterRegistry.getMeters().stream()
                .flatMap(meter -> meter.getId().getTags().stream())
                .noneMatch(tag -> tag.getKey().contains("tenant")));
    }

    private static CommandAuthorization membershipAuthorization(Fixture fixture) {
        return connection -> number(
                        connection,
                        "SELECT count(*) FROM tenancy.memberships WHERE tenant_id = ? AND user_id = ? "
                                + "AND active AND disabled_at IS NULL",
                        fixture.tenant(),
                        fixture.activeMember())
                == 1;
    }

    private static void assertIdempotencyFailure(
            IdempotencyErrorCode expected, org.junit.jupiter.api.function.Executable executable) {
        CommandIdempotencyException failure = assertThrows(CommandIdempotencyException.class, executable);
        assertEquals(expected, failure.code());
    }

    private static void insertCommandEffect(
            Connection connection,
            UUID tenant,
            UUID actor,
            String contract,
            String key,
            String value,
            Instant appliedAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO outbox_qualification.command_effects (tenant_id, actor_id, command_contract, "
                        + "idempotency_key, effect_value, applied_at) VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setObject(1, tenant);
            statement.setObject(2, actor);
            statement.setString(3, contract);
            statement.setString(4, key);
            statement.setString(5, value);
            statement.setTimestamp(6, Timestamp.from(appliedAt));
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static void upsertCommandEffect(
            Connection connection,
            UUID tenant,
            UUID actor,
            String contract,
            String key,
            String value,
            Instant appliedAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO outbox_qualification.command_effects (tenant_id, actor_id, command_contract, "
                        + "idempotency_key, effect_value, applied_at) VALUES (?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (tenant_id, actor_id, command_contract, idempotency_key) "
                        + "DO UPDATE SET effect_value = EXCLUDED.effect_value, applied_at = EXCLUDED.applied_at")) {
            statement.setObject(1, tenant);
            statement.setObject(2, actor);
            statement.setString(3, contract);
            statement.setString(4, key);
            statement.setString(5, value);
            statement.setTimestamp(6, Timestamp.from(appliedAt));
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static double gauge(SimpleMeterRegistry registry, String name, String consumer) {
        Gauge gauge = registry.find(name).tag("consumer", consumer).gauge();
        assertNotNull(gauge, name + "/" + consumer);
        return gauge.value();
    }

    private static void completeBoth(JdbcOutboxDispatcher dispatcher, UUID tenant, UUID eventId, Instant now) {
        ClaimedOutboxDelivery projection = dispatcher
                .claimNext("worker", PROJECTION, now, policy.defaultLease())
                .orElseThrow();
        assertEquals(eventId, projection.eventId());
        assertTrue(dispatcher.complete(projection, now));
        ClaimedOutboxDelivery audit = dispatcher
                .claimNext("worker", AUDIT, now, policy.defaultLease())
                .orElseThrow();
        assertEquals(eventId, audit.eventId());
        assertTrue(dispatcher.complete(audit, now));
    }

    private static Fixture newFixture() throws SQLException {
        UUID tenant = UUID.randomUUID();
        UUID active = UUID.randomUUID();
        UUID disabled = UUID.randomUUID();
        UUID inactive = UUID.randomUUID();
        UUID nonMember = UUID.randomUUID();
        String prefix = "oq." + UUID.randomUUID() + ".";
        try (Connection connection = owner.getConnection()) {
            connection.setAutoCommit(false);
            try {
                for (UUID user : List.of(active, disabled, inactive, nonMember)) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO identity.users (user_id, login_normalized, display_name) VALUES (?, ?, ?)")) {
                        statement.setObject(1, user);
                        statement.setString(2, prefix + user.toString().substring(0, 5));
                        statement.setString(3, "OQ fixture user");
                        assertEquals(1, statement.executeUpdate());
                    }
                }
                setContext(connection, tenant, active);
                try (PreparedStatement statement =
                        connection.prepareStatement("INSERT INTO tenancy.tenants (tenant_id, name) VALUES (?, ?)")) {
                    statement.setObject(1, tenant);
                    statement.setString(2, "oq-tenant");
                    assertEquals(1, statement.executeUpdate());
                }
                insertMembership(connection, tenant, active, true, null);
                insertMembership(connection, tenant, disabled, true, Timestamp.from(BASE));
                insertMembership(connection, tenant, inactive, false, null);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
        Fixture fixture = new Fixture(tenant, active, disabled, inactive, nonMember);
        fixtures.add(fixture);
        return fixture;
    }

    private static void cleanupAll() throws SQLException {
        for (Fixture fixture : new ArrayList<>(fixtures)) {
            cleanupFixture(fixture);
        }
    }

    private static void cleanupFixture(Fixture fixture) throws SQLException {
        ownerInTenant(fixture.tenant(), fixture.activeMember(), connection -> {
            update(connection, "DELETE FROM runtime.outbox_delivery WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.outbox_event WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.inbox WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.replay_audit WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.work_schedule WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.command_idempotency WHERE tenant_id = ?", fixture.tenant());
            update(
                    connection,
                    "DELETE FROM outbox_qualification.consumer_effects WHERE tenant_id = ?",
                    fixture.tenant());
            update(
                    connection,
                    "DELETE FROM outbox_qualification.command_effects WHERE tenant_id = ?",
                    fixture.tenant());
            update(connection, "DELETE FROM audit.tenant_records WHERE tenant_id = ?", fixture.tenant());
            return null;
        });
    }

    private static void insertMembership(
            Connection connection, UUID tenant, UUID user, boolean active, Timestamp disabledAt) throws SQLException {
        setContext(connection, tenant, user);
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO tenancy.memberships (user_id, tenant_id, active, disabled_at) VALUES (?, ?, ?, ?)")) {
            statement.setObject(1, user);
            statement.setObject(2, tenant);
            statement.setBoolean(3, active);
            statement.setTimestamp(4, disabledAt);
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static com.authoritypro.platform.runtime.application.PublicationReceipt publish(
            Fixture fixture, String aggregateId, long sequence, String payload, Instant now) {
        return transactions.inTenant(
                fixture.tenant(),
                fixture.activeMember(),
                connection -> publisher.publish(
                        connection,
                        fixture.tenant(),
                        message(aggregateId, sequence, payload, UUID.randomUUID(), now),
                        now));
    }

    private static OutboxMessage message(
            String aggregateId, long sequence, String payload, UUID correlation, Instant now) {
        return new OutboxMessage(
                PRODUCER,
                EVENT_TYPE,
                EVENT_VERSION,
                AGGREGATE_TYPE,
                aggregateId,
                sequence,
                payload,
                now,
                correlation,
                null);
    }

    private static void insertAudit(
            Connection connection, UUID tenant, UUID actor, UUID record, UUID correlation, Instant occurredAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO audit.tenant_records (record_id, occurred_at, action_code, action_version, actor_id, "
                        + "actor_kind, target_type, target_id, schema_version, metadata, tenant_id, correlation_id) "
                        + "VALUES (?, ?, 'tenancy.settings.updated', 1, ?, 'user', 'settings', 'aggregate', 1, "
                        + "'{}'::jsonb, ?, ?)")) {
            statement.setObject(1, record);
            statement.setTimestamp(2, Timestamp.from(occurredAt));
            statement.setObject(3, actor);
            statement.setObject(4, tenant);
            statement.setObject(5, correlation);
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static void insertEffect(
            Connection connection,
            UUID tenant,
            String consumer,
            UUID eventId,
            String aggregateId,
            long sequence,
            String value,
            Instant appliedAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO outbox_qualification.consumer_effects (tenant_id, consumer, event_id, aggregate_id, "
                        + "aggregate_sequence, effect_value, applied_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            statement.setObject(1, tenant);
            statement.setString(2, consumer);
            statement.setObject(3, eventId);
            statement.setString(4, aggregateId);
            statement.setLong(5, sequence);
            statement.setString(6, value);
            statement.setTimestamp(7, Timestamp.from(appliedAt));
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static void insertOrphanEvent(Connection connection, UUID tenant, UUID eventId, Instant createdAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO runtime.outbox_event (tenant_id, event_id, producer, event_type, event_version, "
                        + "aggregate_type, aggregate_id, aggregate_sequence, payload, occurred_at, correlation_id, "
                        + "created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 1, '{}', ?, ?, ?)")) {
            statement.setObject(1, tenant);
            statement.setObject(2, eventId);
            statement.setString(3, PRODUCER);
            statement.setString(4, EVENT_TYPE);
            statement.setInt(5, EVENT_VERSION);
            statement.setString(6, AGGREGATE_TYPE);
            statement.setString(7, "orphan-" + eventId);
            statement.setTimestamp(8, Timestamp.from(createdAt));
            statement.setObject(9, UUID.randomUUID());
            statement.setTimestamp(10, Timestamp.from(createdAt));
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static void assertInboxAndEffects(
            Fixture fixture, UUID tenant, UUID eventId, String expectedValue, int expectedEffects) throws SQLException {
        runtimeRead(fixture, fixture.activeMember(), connection -> {
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.inbox WHERE tenant_id = ? AND consumer = ? AND event_id = ?",
                            tenant,
                            PROJECTION,
                            eventId));
            assertEquals(
                    expectedEffects,
                    number(
                            connection,
                            "SELECT count(*) FROM outbox_qualification.consumer_effects "
                                    + "WHERE tenant_id = ? AND consumer = ? AND event_id = ?",
                            tenant,
                            PROJECTION,
                            eventId));
            assertEquals(
                    expectedValue,
                    text(
                            connection,
                            "SELECT effect_value FROM outbox_qualification.consumer_effects "
                                    + "WHERE tenant_id = ? AND consumer = ? AND event_id = ?",
                            tenant,
                            PROJECTION,
                            eventId));
            return null;
        });
    }

    private static <T> T runtimeRead(Fixture fixture, UUID actorId, Work<T> work) throws SQLException {
        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, fixture.tenant(), actorId);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static <T> T ownerInTenant(UUID tenant, UUID actorId, Work<T> work) throws SQLException {
        try (Connection connection = owner.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, tenant, actorId);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static <T> T runtimeRaw(Work<T> work) throws SQLException {
        try (Connection connection = runtime.getConnection()) {
            return work.run(connection);
        }
    }

    private static void setContext(Connection connection, UUID tenant, UUID user) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)")) {
            statement.setString(1, tenant.toString());
            statement.setString(2, user.toString());
            statement.execute();
        }
    }

    private static String currentSetting(Connection connection, String setting) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT current_setting(?, true)"); ) {
            statement.setString(1, setting);
            try (ResultSet row = statement.executeQuery()) {
                assertTrue(row.next());
                return row.getString(1);
            }
        }
    }

    private static void expectSqlState(Connection connection, String state, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException failure) {
            assertEquals(state, failure.getSQLState(), failure.getMessage());
            return;
        }
        throw new AssertionError("Expected SQLState " + state + " but statement succeeded: " + sql);
    }

    private static void expectSqlStateIsolated(Connection connection, String state, String sql) throws SQLException {
        Savepoint savepoint = connection.setSavepoint();
        expectSqlState(connection, state, sql);
        connection.rollback(savepoint);
    }

    private static long number(Statement statement, String sql) throws SQLException {
        try (ResultSet row = statement.executeQuery(sql)) {
            assertTrue(row.next());
            long value = row.getLong(1);
            assertFalse(row.wasNull());
            assertFalse(row.next());
            return value;
        }
    }

    private static long number(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepared(connection, sql, values);
                ResultSet row = statement.executeQuery()) {
            assertTrue(row.next());
            long value = row.getLong(1);
            assertFalse(row.wasNull());
            assertFalse(row.next());
            return value;
        }
    }

    private static String text(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepared(connection, sql, values);
                ResultSet row = statement.executeQuery()) {
            assertTrue(row.next());
            String value = row.getString(1);
            assertFalse(row.next());
            return value;
        }
    }

    private static Instant timestamp(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepared(connection, sql, values);
                ResultSet row = statement.executeQuery()) {
            assertTrue(row.next());
            Timestamp value = row.getTimestamp(1);
            assertNotNull(value);
            assertFalse(row.next());
            return value.toInstant();
        }
    }

    private static int update(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepared(connection, sql, values)) {
            return statement.executeUpdate();
        }
    }

    private static PreparedStatement prepared(Connection connection, String sql, Object... values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            return statement;
        } catch (SQLException | RuntimeException failure) {
            statement.close();
            throw failure;
        }
    }

    private static SQLException sqlCause(Throwable failure) {
        for (Throwable next = failure; next != null; next = next.getCause()) {
            if (next instanceof SQLException sql) return sql;
        }
        return null;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("OUTBOX_QUALIFICATION_ENV_MISSING " + name);
        }
        return value;
    }

    private record Fixture(UUID tenant, UUID activeMember, UUID disabledMember, UUID inactiveMember, UUID nonMember) {}

    @FunctionalInterface
    private interface Work<T> {
        T run(Connection connection) throws SQLException;
    }
}
