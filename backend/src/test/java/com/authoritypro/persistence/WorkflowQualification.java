package com.authoritypro.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.application.ClaimedWorkflowWork;
import com.authoritypro.platform.runtime.application.CommandExecutionResult;
import com.authoritypro.platform.runtime.application.PublishWorkflowDefinitionRequest;
import com.authoritypro.platform.runtime.application.SimulateWorkflowRequest;
import com.authoritypro.platform.runtime.application.StartWorkflowRequest;
import com.authoritypro.platform.runtime.application.WorkflowAction;
import com.authoritypro.platform.runtime.application.WorkflowAuthorization;
import com.authoritypro.platform.runtime.application.WorkflowDispatchOutcome;
import com.authoritypro.platform.runtime.application.WorkflowDispatchResult;
import com.authoritypro.platform.runtime.application.WorkflowHistoryView;
import com.authoritypro.platform.runtime.application.WorkflowInstanceCommandRequest;
import com.authoritypro.platform.runtime.application.WorkflowInstanceView;
import com.authoritypro.platform.runtime.application.WorkflowSimulationResult;
import com.authoritypro.platform.runtime.application.WorkflowStepContext;
import com.authoritypro.platform.runtime.application.WorkflowStepRegistration;
import com.authoritypro.platform.runtime.application.WorkflowStepRegistry;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyException;
import com.authoritypro.platform.runtime.domain.CommandIdempotencyPolicy;
import com.authoritypro.platform.runtime.domain.IdempotencyErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxConsumerRegistry;
import com.authoritypro.platform.runtime.domain.OutboxContext;
import com.authoritypro.platform.runtime.domain.WorkflowDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowErrorCode;
import com.authoritypro.platform.runtime.domain.WorkflowEvents;
import com.authoritypro.platform.runtime.domain.WorkflowHistoryEvent;
import com.authoritypro.platform.runtime.domain.WorkflowInstanceState;
import com.authoritypro.platform.runtime.domain.WorkflowPhase;
import com.authoritypro.platform.runtime.domain.WorkflowPolicy;
import com.authoritypro.platform.runtime.domain.WorkflowRejectedException;
import com.authoritypro.platform.runtime.domain.WorkflowStepDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowStepException;
import com.authoritypro.platform.runtime.domain.WorkflowStepMode;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcCommandIdempotency;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcOutboxPublisher;
import com.authoritypro.platform.runtime.infrastructure.persistence.JdbcWorkflowRuntime;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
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
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Qualifies the ADR-0031 workflow runtime against the disposable authority_pro_ci database.
 * Not discovered by default test runs; the CI migrations job names it explicitly.
 */
class WorkflowQualification {
    private static final String EXPECTED_URL = "jdbc:postgresql://127.0.0.1:5432/authority_pro_ci";
    private static final String WORKFLOW_KEY = "test.workflow";
    private static final String OBSERVER = "workflow-observer";
    private static final Instant BASE = Instant.parse("2026-12-24T12:00:00Z");

    private static HikariDataSource owner;
    private static HikariDataSource runtime;
    private static final List<Fixture> fixtures = new ArrayList<>();

    @BeforeAll
    static void prepare() throws SQLException {
        String url = required("CI_MIGRATION_URL");
        if (!EXPECTED_URL.equals(url)) {
            throw new IllegalStateException("WORKFLOW_QUALIFICATION_REFUSED non-disposable target");
        }
        String ownerUser = required("CI_MIGRATION_USER");
        if (!"authority_pro_owner".equals(ownerUser)) {
            throw new IllegalStateException("WORKFLOW_QUALIFICATION_REFUSED unexpected owner role");
        }
        String ownerPassword = required("CI_MIGRATION_PASSWORD");
        String runtimePassword = required("CI_OUTBOX_RUNTIME_PASSWORD");
        owner = pool(url, ownerUser, ownerPassword, 2, "workflow-owner", null, null);
        runtime = pool(
                url,
                "authority_pro_runtime",
                runtimePassword,
                4,
                "workflow-runtime",
                "-c statement_timeout=5000 -c lock_timeout=3000 -c row_security=on -c search_path=pg_catalog,public",
                null);
        migrateAndVerify();
        installFixtureSchema();
    }

    @AfterAll
    static void close() {
        if (owner != null) {
            try (Connection connection = owner.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("DROP SCHEMA IF EXISTS workflow_qualification CASCADE");
            } catch (SQLException ignored) {
                // The qualification database is disposable; cleanup failure does not change results.
            }
        }
        if (runtime != null) runtime.close();
        if (owner != null) owner.close();
    }

    @BeforeEach
    void cleanBefore() throws SQLException {
        cleanupAll();
    }

    @AfterEach
    void cleanAfter() throws SQLException {
        cleanupAll();
        fixtures.clear();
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
            statement.execute("DROP SCHEMA IF EXISTS workflow_qualification CASCADE");
            statement.execute("CREATE SCHEMA workflow_qualification AUTHORIZATION authority_pro_owner");
            statement.execute("REVOKE ALL ON SCHEMA workflow_qualification FROM PUBLIC");
            statement.execute("GRANT USAGE ON SCHEMA workflow_qualification TO authority_pro_runtime");
            statement.execute(
                    """
                    CREATE TABLE workflow_qualification.step_effects (
                        tenant_id uuid NOT NULL,
                        instance_id uuid NOT NULL,
                        phase text NOT NULL CHECK (phase IN ('STEP', 'COMPENSATION')),
                        step_order integer NOT NULL CHECK (step_order BETWEEN 1 AND 64),
                        attempt_count integer NOT NULL CHECK (attempt_count BETWEEN 1 AND 8),
                        effect_value text NOT NULL,
                        applied_at timestamptz NOT NULL,
                        PRIMARY KEY (tenant_id, instance_id, phase, step_order)
                    )
                    """);
            statement.execute("ALTER TABLE workflow_qualification.step_effects OWNER TO authority_pro_owner");
            statement.execute("ALTER TABLE workflow_qualification.step_effects ENABLE ROW LEVEL SECURITY");
            statement.execute("ALTER TABLE workflow_qualification.step_effects FORCE ROW LEVEL SECURITY");
            statement.execute(
                    """
                    CREATE POLICY tenant_scope ON workflow_qualification.step_effects
                        FOR ALL TO authority_pro_owner, authority_pro_runtime
                        USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
                            AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
                        WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid
                            AND nullif(current_setting('app.user_id', true), '')::uuid IS NOT NULL)
                    """);
            statement.execute("GRANT SELECT, INSERT ON workflow_qualification.step_effects TO authority_pro_runtime");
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
    void schemaEnforcesLeastPrivilegeForcedRlsAndTenantIsolation() throws Exception {
        try (Connection connection = owner.getConnection();
                Statement statement = connection.createStatement()) {
            assertEquals(
                    6,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_class c
                            JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                            WHERE n.nspname = 'runtime' AND c.relkind = 'r'
                              AND c.relname IN ('workflow_definition', 'workflow_definition_step',
                                'workflow_instance', 'workflow_history', 'workflow_compensation',
                                'workflow_step_receipt')
                              AND pg_catalog.pg_get_userbyid(c.relowner) = 'authority_pro_owner'
                              AND c.relrowsecurity AND c.relforcerowsecurity
                            """));
            assertEquals(
                    6,
                    number(
                            statement,
                            """
                            SELECT count(*) FROM pg_catalog.pg_policies
                            WHERE schemaname = 'runtime' AND policyname = 'tenant_scope' AND cmd = 'ALL'
                              AND tablename IN ('workflow_definition', 'workflow_definition_step',
                                'workflow_instance', 'workflow_history', 'workflow_compensation',
                                'workflow_step_receipt')
                              AND qual LIKE '%app.tenant_id%' AND qual LIKE '%app.user_id%'
                              AND with_check LIKE '%app.tenant_id%'
                            """));
            assertEquals(
                    1,
                    number(
                            statement,
                            """
                            SELECT (has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'SELECT')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'INSERT')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition', 'DELETE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition_step', 'INSERT')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition_step', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_definition_step', 'DELETE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'DELETE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_instance', 'TRUNCATE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'INSERT')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_history', 'DELETE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_compensation', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_compensation', 'DELETE')
                                AND has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'INSERT')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'UPDATE')
                                AND NOT has_table_privilege('authority_pro_runtime', 'runtime.workflow_step_receipt', 'DELETE'))::int
                            """));
        }

        runtimeRaw(connection -> {
            expectSqlState(connection, "42501", "UPDATE runtime.workflow_definition SET workflow_key = workflow_key");
            expectSqlState(connection, "42501", "DELETE FROM runtime.workflow_definition_step");
            expectSqlState(connection, "42501", "DELETE FROM runtime.workflow_instance");
            expectSqlState(connection, "42501", "TRUNCATE runtime.workflow_instance");
            expectSqlState(connection, "42501", "UPDATE runtime.workflow_history SET detail_code = detail_code");
            expectSqlState(connection, "42501", "DELETE FROM runtime.workflow_history");
            expectSqlState(connection, "42501", "DELETE FROM runtime.workflow_compensation");
            expectSqlState(connection, "42501", "DELETE FROM runtime.workflow_step_receipt");
            expectSqlState(connection, "42501", "UPDATE runtime.workflow_step_receipt SET attempt_count = 1");
            return null;
        });

        Fixture one = newFixture();
        Fixture two = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness = new Harness(List.of(effectHandler("test.a", one, calls)));
        WorkflowDefinition definition = definition(WORKFLOW_KEY, 1, normal(1, "step.one", "test.a", 1, 30, null, null));
        publishDefinition(harness, one, "schema-publish", definition, BASE, allow(one));

        runtimeRaw(connection -> {
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_definition"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_definition_step"));
            return null;
        });
        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, two.tenant(), two.activeMember());
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_definition WHERE workflow_key = ?",
                            WORKFLOW_KEY));
            assertEquals(
                    0,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_definition_step WHERE workflow_key = ?",
                            WORKFLOW_KEY));
            expectSqlStateIsolated(
                    connection,
                    "42501",
                    "INSERT INTO runtime.workflow_definition (tenant_id, workflow_key, definition_version, "
                            + "published_by, published_at, created_at) VALUES ('" + one.tenant()
                            + "', 'other.workflow', 1, '" + one.activeMember() + "', now(), now())");
            connection.rollback();
        }
        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, one.tenant(), one.activeMember());
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_definition WHERE workflow_key = ?",
                            WORKFLOW_KEY));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_definition_step WHERE workflow_key = ?",
                            WORKFLOW_KEY));
            connection.rollback();
        }
    }

    @Test
    void definitionPublicationIsCoveredImmutableVersionedAndIdempotent() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness = new Harness(List.of(
                effectHandler("test.a", fixture, calls),
                effectHandler("test.b", fixture, calls),
                effectHandler("test.comp.a", fixture, calls)));

        WorkflowDefinition missingHandler =
                definition("missing.handler", 1, normal(1, "step.one", "test.missing", 1, 30, null, null));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STEP_UNREGISTERED,
                () -> publishDefinition(harness, fixture, "missing-handler", missingHandler, BASE, allow(fixture)));
        WorkflowDefinition missingCompensation =
                definition("missing.compensation", 1, normal(1, "step.one", "test.a", 1, 30, "test.missing.comp", 1));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STEP_UNREGISTERED,
                () -> publishDefinition(
                        harness, fixture, "missing-compensation", missingCompensation, BASE, allow(fixture)));
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition WHERE tenant_id = ?",
                        fixture.tenant()));

        WorkflowDefinition first = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "test.a", 2, 30, "test.comp.a", 1),
                normal(2, "step.two", "test.b", 1, 30, null, null));
        CommandExecutionResult published =
                publishDefinition(harness, fixture, "publish-v1", first, BASE, allow(fixture));
        assertFalse(published.replayed());
        assertEquals("workflow-definition:" + WORKFLOW_KEY + ":1", published.resultReference());
        assertEquals(1, published.resultRevision());
        CommandExecutionResult replay = publishDefinition(harness, fixture, "publish-v1", first, BASE, allow(fixture));
        assertTrue(replay.replayed());
        assertEquals(published.resultReference(), replay.resultReference());
        assertEquals(published.resultRevision(), replay.resultRevision());
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition WHERE tenant_id = ? AND workflow_key = ?",
                        fixture.tenant(),
                        WORKFLOW_KEY));
        assertEquals(
                2,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition_step WHERE tenant_id = ? AND workflow_key = ?",
                        fixture.tenant(),
                        WORKFLOW_KEY));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ? AND command_contract = ?",
                        fixture.tenant(),
                        JdbcWorkflowRuntime.DEFINITION_PUBLISH_CONTRACT));

        assertCode(
                WorkflowErrorCode.WORKFLOW_DEFINITION_EXISTS,
                () -> publishDefinition(harness, fixture, "publish-v1-dup", first, BASE, allow(fixture)));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition WHERE tenant_id = ? AND workflow_key = ?",
                        fixture.tenant(),
                        WORKFLOW_KEY));

        WorkflowDefinition second = definition(WORKFLOW_KEY, 2, normal(1, "step.only", "test.b", 1, 30, null, null));
        CommandExecutionResult publishedTwo =
                publishDefinition(harness, fixture, "publish-v2", second, BASE, allow(fixture));
        assertFalse(publishedTwo.replayed());
        assertEquals(2, publishedTwo.resultRevision());
        assertEquals(
                2,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition WHERE tenant_id = ? AND workflow_key = ?",
                        fixture.tenant(),
                        WORKFLOW_KEY));
        assertEquals(
                3,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition_step WHERE tenant_id = ? AND workflow_key = ?",
                        fixture.tenant(),
                        WORKFLOW_KEY));

        CommandExecutionResult startedV1 = startWorkflow(
                harness,
                fixture,
                "start-v1",
                WORKFLOW_KEY,
                1,
                "{\"version\":1}",
                UUID.randomUUID(),
                BASE,
                allow(fixture));
        CommandExecutionResult startedV2 = startWorkflow(
                harness,
                fixture,
                "start-v2",
                WORKFLOW_KEY,
                2,
                "{\"version\":2}",
                UUID.randomUUID(),
                BASE,
                allow(fixture));
        UUID firstInstance = UUID.fromString(startedV1.resultReference());
        UUID secondInstance = UUID.fromString(startedV2.resultReference());
        assertEquals(1, view(harness, fixture, firstInstance).definitionVersion());
        assertEquals(2, view(harness, fixture, secondInstance).definitionVersion());

        assertEquals(3, harness.workflows.dispatchDue("worker-1", BASE, allow(fixture), 0.0, 10));
        assertEquals(
                WorkflowInstanceState.COMPLETED,
                view(harness, fixture, firstInstance).status());
        assertEquals(
                WorkflowInstanceState.COMPLETED,
                view(harness, fixture, secondInstance).status());
        assertEquals(
                List.of("STEP:1:test.a", "STEP:2:test.b"),
                effects(fixture, firstInstance).stream().map(EffectRow::value).toList());
        assertEquals(
                List.of("STEP:1:test.b"),
                effects(fixture, secondInstance).stream().map(EffectRow::value).toList());
        assertTrue(calls.containsAll(List.of("STEP:1:test.a", "STEP:2:test.b", "STEP:1:test.b")));
    }

    @Test
    void startIsIdempotentPublishesSafeLifecycleEventsAndExecutesStepsInOrder() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness =
                new Harness(List.of(effectHandler("test.a", fixture, calls), effectHandler("test.b", fixture, calls)));
        WorkflowDefinition definition = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "test.a", 1, 30, null, null),
                normal(2, "step.two", "test.b", 1, 30, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));

        UUID correlation = UUID.randomUUID();
        String secretPayload = "{\"secret\":\"TOP-SECRET-INPUT-42\"}";
        StartWorkflowRequest startRequest = new StartWorkflowRequest(
                fixture.tenant(),
                fixture.activeMember(),
                "start-key",
                WORKFLOW_KEY,
                1,
                secretPayload,
                correlation,
                BASE);
        CommandExecutionResult started = harness.workflows.start(startRequest, allow(fixture));
        assertFalse(started.replayed());
        UUID instanceId = UUID.fromString(started.resultReference());
        WorkflowInstanceView startedView = view(harness, fixture, instanceId);
        assertEquals(started.resultRevision(), startedView.version());
        assertEquals(WorkflowInstanceState.RUNNING, startedView.status());
        assertEquals(1, startedView.currentStepOrder());
        assertEquals(0, startedView.attemptCount());
        assertEquals(correlation, startedView.correlationId());
        assertEquals(fixture.activeMember(), startedView.initiatorActorId());
        assertEquals(BASE, startedView.nextActionAt());
        assertNull(startedView.completedAt());
        assertNull(startedView.leaseOwner());
        assertEquals(1, startedView.historyCount());

        CommandExecutionResult replay = harness.workflows.start(startRequest, allow(fixture));
        assertTrue(replay.replayed());
        assertEquals(started.resultReference(), replay.resultReference());
        assertEquals(started.resultRevision(), replay.resultRevision());
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_instance WHERE tenant_id = ?",
                        fixture.tenant()));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ? AND event_type = ?",
                        fixture.tenant(),
                        WorkflowEvents.INSTANCE_STARTED));
        assertIdempotency(
                IdempotencyErrorCode.IDEMPOTENCY_CONFLICT,
                () -> harness.workflows.start(
                        new StartWorkflowRequest(
                                fixture.tenant(),
                                fixture.activeMember(),
                                "start-key",
                                WORKFLOW_KEY,
                                1,
                                "{\"secret\":\"DIFFERENT\"}",
                                correlation,
                                BASE),
                        allow(fixture)));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_instance WHERE tenant_id = ?",
                        fixture.tenant()));

        List<OutboxEventRow> initialEvents = events(fixture, instanceId);
        assertEquals(1, initialEvents.size());
        OutboxEventRow startedEvent = initialEvents.get(0);
        assertEquals(WorkflowEvents.INSTANCE_STARTED, startedEvent.eventType());
        assertEquals("runtime", startedEvent.producer());
        assertEquals(1, startedEvent.eventVersion());
        assertEquals(WorkflowEvents.AGGREGATE_TYPE, startedEvent.aggregateType());
        assertEquals(instanceId.toString(), startedEvent.aggregateId());
        assertEquals(1, startedEvent.aggregateSequence());
        assertEquals(BASE, startedEvent.occurredAt());
        assertEquals(correlation, startedEvent.correlationId());
        assertTrue(startedEvent.payload().contains("\"workflowKey\":\"" + WORKFLOW_KEY + "\""));
        assertTrue(startedEvent.payload().contains("\"definitionVersion\":1"));
        assertTrue(startedEvent.payload().contains("\"instanceId\":\"" + instanceId + "\""));
        assertTrue(startedEvent.payload().contains("\"state\":\"RUNNING\""));
        assertTrue(startedEvent.payload().contains("\"detail\":\"STARTED\""));
        assertFalse(startedEvent.payload().contains("TOP-SECRET"));
        assertFalse(startedEvent.payload().contains("inputPayload"));
        assertFalse(startedEvent.payload().contains("secret"));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.outbox_delivery WHERE tenant_id = ? AND event_id = ? "
                                + "AND consumer = ? AND status = 'PENDING'",
                        fixture.tenant(),
                        startedEvent.eventId(),
                        OBSERVER));
        assertEquals(
                BASE,
                timestamp(
                        fixture,
                        "SELECT next_due_at FROM runtime.work_schedule WHERE tenant_id = ?",
                        fixture.tenant()));

        Optional<WorkflowDispatchResult> first = harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(first.isPresent());
        assertEquals(WorkflowDispatchOutcome.COMPLETED, first.get().outcome());
        assertTrue(first.get().acknowledged());
        assertEquals(WorkflowPhase.STEP, first.get().work().phase());
        assertEquals(1, first.get().work().stepOrder());
        assertEquals("test.a", first.get().work().contract());
        assertEquals(1, first.get().work().attemptCount());
        assertEquals("worker-1", first.get().work().leaseOwner());
        assertEquals(BASE.plusSeconds(30), first.get().work().deadline());
        Optional<WorkflowDispatchResult> second = harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(second.isPresent());
        assertEquals(WorkflowDispatchOutcome.COMPLETED, second.get().outcome());
        assertEquals(2, second.get().work().stepOrder());
        assertTrue(harness.workflows
                .executeNext("worker-1", BASE, allow(fixture), 0.0)
                .isEmpty());

        assertEquals(List.of("STEP:1:test.a", "STEP:2:test.b"), calls);
        assertEquals(
                List.of("STEP:1:test.a", "STEP:2:test.b"),
                effects(fixture, instanceId).stream().map(EffectRow::value).toList());
        WorkflowInstanceView completed = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.COMPLETED, completed.status());
        assertNull(completed.currentStepOrder());
        assertNull(completed.failureCode());
        assertNull(completed.compensationTarget());
        assertNull(completed.leaseOwner());
        assertNull(completed.nextActionAt());
        assertEquals(BASE, completed.completedAt());
        assertEquals(6, completed.historyCount());
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.INSTANCE_COMPLETED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals(
                Arrays.asList("STARTED", "ATTEMPT-1", null, "ATTEMPT-1", null, null),
                history.stream().map(WorkflowHistoryView::detailCode).toList());
        assertEquals(fixture.activeMember(), history.get(0).actorId());
        assertEquals(OutboxContext.SCHEDULER_ACTOR_ID, history.get(1).actorId());
        List<OutboxEventRow> finalEvents = events(fixture, instanceId);
        assertEquals(
                List.of(WorkflowEvents.INSTANCE_STARTED, WorkflowEvents.INSTANCE_COMPLETED),
                finalEvents.stream().map(OutboxEventRow::eventType).toList());
        assertEquals(1, finalEvents.get(0).aggregateSequence());
        assertEquals(6, finalEvents.get(1).aggregateSequence());
        assertTrue(finalEvents.get(1).payload().contains("\"state\":\"COMPLETED\""));
        for (OutboxEventRow event : finalEvents) {
            assertFalse(event.payload().contains("TOP-SECRET"));
            assertFalse(event.payload().contains("inputPayload"));
            assertFalse(event.payload().contains("secret"));
        }

        CommandExecutionResult replayAfterCompletion = harness.workflows.start(startRequest, allow(fixture));
        assertTrue(replayAfterCompletion.replayed());
        assertEquals(started.resultRevision(), replayAfterCompletion.resultRevision());
        assertEquals(completed.version(), view(harness, fixture, instanceId).version());
        assertEquals(2, events(fixture, instanceId).size());
    }

    @Test
    void transientStepRetriesWithBackoffThenExhaustsAndCompensatesCompletedSteps() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        AtomicInteger transientCalls = new AtomicInteger();
        Harness harness = new Harness(List.of(
                effectHandler("test.ok", fixture, calls),
                effectHandler("test.comp", fixture, calls),
                new WorkflowStepRegistration("test.transient", 1, (context, connection) -> {
                    transientCalls.incrementAndGet();
                    throw new WorkflowStepException("TEST_TRANSIENT", false);
                })));
        WorkflowDefinition definition = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "test.ok", 1, 30, "test.comp", 1),
                normal(2, "step.two", "test.transient", 2, 30, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());

        Optional<WorkflowDispatchResult> first = harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(first.isPresent());
        assertEquals(WorkflowDispatchOutcome.COMPLETED, first.get().outcome());
        assertEquals(1, first.get().work().stepOrder());

        Optional<WorkflowDispatchResult> attemptOne =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(attemptOne.isPresent());
        assertEquals(WorkflowDispatchOutcome.RETRY_SCHEDULED, attemptOne.get().outcome());
        assertTrue(attemptOne.get().acknowledged());
        assertEquals(2, attemptOne.get().work().stepOrder());
        assertEquals(1, attemptOne.get().work().attemptCount());
        assertEquals(1, transientCalls.get());
        WorkflowInstanceView retryScheduled = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.RUNNING, retryScheduled.status());
        assertEquals(2, retryScheduled.currentStepOrder());
        assertEquals(1, retryScheduled.attemptCount());
        assertEquals(BASE.plusMillis(1000), retryScheduled.nextActionAt());
        assertNull(retryScheduled.failureCode());
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ? "
                                + "AND phase = 'STEP' AND step_order = 2",
                        fixture.tenant(),
                        instanceId));
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE, Duration.ofSeconds(30))
                .isEmpty());

        Optional<WorkflowDispatchResult> attemptTwo =
                harness.workflows.executeNext("worker-1", BASE.plusMillis(1000), allow(fixture), 0.0);
        assertTrue(attemptTwo.isPresent());
        assertEquals(WorkflowDispatchOutcome.FAILED, attemptTwo.get().outcome());
        assertTrue(attemptTwo.get().acknowledged());
        assertEquals(2, attemptTwo.get().work().attemptCount());
        assertEquals(2, transientCalls.get());
        WorkflowInstanceView compensating = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.COMPENSATING, compensating.status());
        assertEquals(WorkflowInstanceState.FAILED, compensating.compensationTarget());
        assertEquals("TEST_TRANSIENT", compensating.failureCode());
        assertEquals(BASE.plusMillis(1000), compensating.nextActionAt());
        assertNull(compensating.completedAt());
        assertEquals(0, compensating.attemptCount());
        List<CompensationRow> compensation = compensations(fixture, instanceId);
        assertEquals(1, compensation.size());
        assertEquals(1, compensation.get(0).stepOrder());
        assertEquals("test.comp", compensation.get(0).contract());
        assertEquals("PENDING", compensation.get(0).status());
        assertEquals(0, compensation.get(0).attemptCount());
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.failures"));

        Optional<WorkflowDispatchResult> compensated =
                harness.workflows.executeNext("worker-1", BASE.plusMillis(1000), allow(fixture), 0.0);
        assertTrue(compensated.isPresent());
        assertEquals(WorkflowDispatchOutcome.COMPLETED, compensated.get().outcome());
        assertTrue(compensated.get().acknowledged());
        assertEquals(WorkflowPhase.COMPENSATION, compensated.get().work().phase());
        assertEquals(1, compensated.get().work().stepOrder());
        WorkflowInstanceView failed = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.FAILED, failed.status());
        assertEquals("TEST_TRANSIENT", failed.failureCode());
        assertNull(failed.compensationTarget());
        assertNull(failed.currentStepOrder());
        assertNull(failed.nextActionAt());
        assertEquals(BASE.plusMillis(1000), failed.completedAt());
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));

        assertEquals(
                List.of("STEP:1:test.ok"),
                effects(fixture, instanceId).stream()
                        .filter(row -> row.phase().equals("STEP"))
                        .map(EffectRow::value)
                        .toList());
        assertEquals(
                List.of("COMPENSATION:1:test.comp"),
                effects(fixture, instanceId).stream()
                        .filter(row -> row.phase().equals("COMPENSATION"))
                        .map(EffectRow::value)
                        .toList());
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_RETRY_SCHEDULED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_FAILED,
                        WorkflowHistoryEvent.COMPENSATION_STARTED,
                        WorkflowHistoryEvent.COMPENSATION_STEP_STARTED,
                        WorkflowHistoryEvent.COMPENSATION_STEP_COMPLETED,
                        WorkflowHistoryEvent.INSTANCE_FAILED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals(
                List.of(
                        WorkflowEvents.INSTANCE_STARTED,
                        WorkflowEvents.INSTANCE_COMPENSATING,
                        WorkflowEvents.INSTANCE_FAILED),
                events(fixture, instanceId).stream()
                        .map(OutboxEventRow::eventType)
                        .toList());
        assertEquals("COMPLETED", compensations(fixture, instanceId).get(0).status());
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.resumes"));
    }

    @Test
    void deterministicFailureSkipsRetriesAndCompensatesCompletedStepsInReverseOrder() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        AtomicInteger deterministicCalls = new AtomicInteger();
        Harness harness = new Harness(List.of(
                effectHandler("test.ok", fixture, calls),
                effectHandler("test.comp", fixture, calls),
                new WorkflowStepRegistration("test.det", 1, (context, connection) -> {
                    deterministicCalls.incrementAndGet();
                    throw new WorkflowStepException("TEST_DETERMINISTIC");
                })));
        WorkflowDefinition definition = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "test.ok", 1, 30, "test.comp", 1),
                normal(2, "step.two", "test.ok", 1, 30, "test.comp", 1),
                normal(3, "step.three", "test.det", 3, 30, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());

        assertEquals(
                WorkflowDispatchOutcome.COMPLETED,
                harness.workflows
                        .executeNext("worker-1", BASE, allow(fixture), 0.0)
                        .orElseThrow()
                        .outcome());
        assertEquals(
                WorkflowDispatchOutcome.COMPLETED,
                harness.workflows
                        .executeNext("worker-1", BASE, allow(fixture), 0.0)
                        .orElseThrow()
                        .outcome());
        Optional<WorkflowDispatchResult> deterministic =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(deterministic.isPresent());
        assertEquals(WorkflowDispatchOutcome.FAILED, deterministic.get().outcome());
        assertTrue(deterministic.get().acknowledged());
        assertEquals(3, deterministic.get().work().stepOrder());
        assertEquals(1, deterministicCalls.get());
        WorkflowInstanceView compensating = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.COMPENSATING, compensating.status());
        assertEquals(WorkflowInstanceState.FAILED, compensating.compensationTarget());
        assertEquals("TEST_DETERMINISTIC", compensating.failureCode());
        assertEquals(BASE, compensating.nextActionAt());

        List<CompensationRow> rows = compensations(fixture, instanceId);
        assertEquals(2, rows.size());
        assertEquals(
                List.of(1, 2), rows.stream().map(CompensationRow::stepOrder).toList());
        assertTrue(rows.stream().allMatch(row -> row.status().equals("PENDING")));

        Optional<WorkflowDispatchResult> reverseTwo =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(reverseTwo.isPresent());
        assertEquals(WorkflowPhase.COMPENSATION, reverseTwo.get().work().phase());
        assertEquals(2, reverseTwo.get().work().stepOrder());
        assertEquals(
                WorkflowInstanceState.COMPENSATING,
                view(harness, fixture, instanceId).status());
        Optional<WorkflowDispatchResult> reverseOne =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(reverseOne.isPresent());
        assertEquals(1, reverseOne.get().work().stepOrder());
        WorkflowInstanceView failed = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.FAILED, failed.status());
        assertEquals("TEST_DETERMINISTIC", failed.failureCode());
        assertEquals(BASE, failed.completedAt());
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));

        assertEquals(
                List.of("STEP:1:test.ok", "STEP:2:test.ok", "COMPENSATION:2:test.comp", "COMPENSATION:1:test.comp"),
                calls);
        assertEquals(
                List.of("STEP:1:test.ok", "STEP:2:test.ok", "COMPENSATION:1:test.comp", "COMPENSATION:2:test.comp"),
                effects(fixture, instanceId).stream().map(EffectRow::value).toList());
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        long deterministicStartCount = history.stream()
                .filter(row -> row.eventType() == WorkflowHistoryEvent.STEP_STARTED && row.stepOrder() == 3)
                .count();
        assertEquals(1, deterministicStartCount);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_FAILED,
                        WorkflowHistoryEvent.COMPENSATION_STARTED,
                        WorkflowHistoryEvent.COMPENSATION_STEP_STARTED,
                        WorkflowHistoryEvent.COMPENSATION_STEP_COMPLETED,
                        WorkflowHistoryEvent.COMPENSATION_STEP_STARTED,
                        WorkflowHistoryEvent.COMPENSATION_STEP_COMPLETED,
                        WorkflowHistoryEvent.INSTANCE_FAILED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals(
                4,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ?",
                        fixture.tenant(),
                        instanceId));
        assertEquals(
                List.of(
                        WorkflowEvents.INSTANCE_STARTED,
                        WorkflowEvents.INSTANCE_COMPENSATING,
                        WorkflowEvents.INSTANCE_FAILED),
                events(fixture, instanceId).stream()
                        .map(OutboxEventRow::eventType)
                        .toList());
    }

    @Test
    void approvalGatesSupportApproveRejectAndCancelSemantics() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness = new Harness(List.of(
                effectHandler("test.ok", fixture, calls),
                effectHandler("test.comp", fixture, calls),
                effectHandler("test.after", fixture, calls)));
        WorkflowDefinition definition = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "test.ok", 1, 30, "test.comp", 1),
                new WorkflowStepDefinition(
                        2, "step.approval", "approval.gate", 1, WorkflowStepMode.APPROVAL, 1, 30, null, null),
                normal(3, "step.three", "test.after", 1, 30, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));

        UUID approvedId = UUID.fromString(startWorkflow(
                        harness,
                        fixture,
                        "approve-start",
                        WORKFLOW_KEY,
                        1,
                        "{}",
                        UUID.randomUUID(),
                        BASE,
                        allow(fixture))
                .resultReference());
        assertEquals(
                WorkflowDispatchOutcome.COMPLETED,
                harness.workflows
                        .executeNext("worker-1", BASE, allow(fixture), 0.0)
                        .orElseThrow()
                        .outcome());
        WorkflowInstanceView waiting = view(harness, fixture, approvedId);
        assertEquals(WorkflowInstanceState.WAITING_APPROVAL, waiting.status());
        assertEquals(2, waiting.currentStepOrder());
        assertNull(waiting.nextActionAt());
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE, Duration.ofSeconds(30))
                .isEmpty());
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.suspend(
                        instanceRequest(fixture, "bad-suspend", approvedId, null, BASE), allow(fixture)));

        CommandExecutionResult approved = harness.workflows.approve(
                instanceRequest(fixture, "approve-key", approvedId, "MANAGER_OK", BASE), allow(fixture));
        assertFalse(approved.replayed());
        WorkflowInstanceView approvedView = view(harness, fixture, approvedId);
        assertEquals(WorkflowInstanceState.RUNNING, approvedView.status());
        assertEquals(3, approvedView.currentStepOrder());
        assertEquals(BASE, approvedView.nextActionAt());
        assertEquals(BASE, approvedView.updatedAt());
        List<WorkflowHistoryView> approvedHistory = history(harness, fixture, approvedId);
        assertTrue(approvedHistory.stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.APPROVAL_REQUESTED && row.stepOrder() == 2));
        assertTrue(approvedHistory.stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.APPROVAL_GRANTED
                        && row.stepOrder() == 2
                        && "MANAGER_OK".equals(row.detailCode())
                        && fixture.activeMember().equals(row.actorId())));
        List<OutboxEventRow> approvedEvents = events(fixture, approvedId);
        assertEquals(
                List.of(
                        WorkflowEvents.INSTANCE_STARTED,
                        WorkflowEvents.APPROVAL_REQUESTED,
                        WorkflowEvents.APPROVAL_DECIDED),
                approvedEvents.stream().map(OutboxEventRow::eventType).toList());
        OutboxEventRow decision = approvedEvents.get(2);
        assertTrue(decision.payload().contains("\"state\":\"RUNNING\""));
        assertTrue(decision.payload().contains("\"stepOrder\":2"));
        assertTrue(decision.payload().contains("\"detail\":\"APPROVED\""));

        long approvedHistoryCount = approvedHistory.size();
        CommandExecutionResult approveReplay = harness.workflows.approve(
                instanceRequest(fixture, "approve-key", approvedId, "MANAGER_OK", BASE), allow(fixture));
        assertTrue(approveReplay.replayed());
        assertEquals(approved.resultReference(), approveReplay.resultReference());
        assertEquals(approvedHistoryCount, history(harness, fixture, approvedId).size());
        assertEquals(3, events(fixture, approvedId).size());
        assertIdempotency(
                IdempotencyErrorCode.IDEMPOTENCY_CONFLICT,
                () -> harness.workflows.approve(
                        instanceRequest(fixture, "approve-key", approvedId, "OTHER_DETAIL", BASE), allow(fixture)));

        Optional<WorkflowDispatchResult> approvedStep =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(approvedStep.isPresent());
        assertEquals(3, approvedStep.get().work().stepOrder());
        assertEquals(
                WorkflowInstanceState.COMPLETED,
                view(harness, fixture, approvedId).status());
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.approve(
                        instanceRequest(fixture, "approve-late", approvedId, null, BASE), allow(fixture)));

        UUID rejectedId = UUID.fromString(startWorkflow(
                        harness,
                        fixture,
                        "reject-start",
                        WORKFLOW_KEY,
                        1,
                        "{}",
                        UUID.randomUUID(),
                        BASE,
                        allow(fixture))
                .resultReference());
        harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0).orElseThrow();
        assertEquals(
                WorkflowInstanceState.WAITING_APPROVAL,
                view(harness, fixture, rejectedId).status());
        CommandExecutionResult rejected = harness.workflows.reject(
                instanceRequest(fixture, "reject-key", rejectedId, "NOT_APPROVED", BASE), allow(fixture));
        assertFalse(rejected.replayed());
        WorkflowInstanceView rejecting = view(harness, fixture, rejectedId);
        assertEquals(WorkflowInstanceState.COMPENSATING, rejecting.status());
        assertEquals(WorkflowInstanceState.FAILED, rejecting.compensationTarget());
        assertEquals("APPROVAL_REJECTED", rejecting.failureCode());
        assertEquals(BASE, rejecting.nextActionAt());
        assertNull(rejecting.completedAt());
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.failures"));
        List<OutboxEventRow> rejectingEvents = events(fixture, rejectedId);
        assertEquals(
                List.of(
                        WorkflowEvents.INSTANCE_STARTED,
                        WorkflowEvents.APPROVAL_REQUESTED,
                        WorkflowEvents.APPROVAL_DECIDED,
                        WorkflowEvents.INSTANCE_COMPENSATING),
                rejectingEvents.stream().map(OutboxEventRow::eventType).toList());
        OutboxEventRow rejection = rejectingEvents.get(2);
        assertTrue(rejection.payload().contains("\"state\":\"COMPENSATING\""));
        assertTrue(rejection.payload().contains("\"stepOrder\":2"));
        assertTrue(rejection.payload().contains("\"detail\":\"REJECTED\""));
        assertTrue(rejectingEvents.get(3).payload().contains("\"detail\":\"APPROVAL_REJECTED\""));
        List<WorkflowHistoryView> rejectedHistory = history(harness, fixture, rejectedId);
        assertTrue(rejectedHistory.stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.APPROVAL_REJECTED
                        && row.stepOrder() == 2
                        && "NOT_APPROVED".equals(row.detailCode())));
        assertEquals(1, compensations(fixture, rejectedId).size());
        assertEquals(1, compensations(fixture, rejectedId).get(0).stepOrder());
        Optional<WorkflowDispatchResult> rejectedCompensation =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(rejectedCompensation.isPresent());
        assertEquals(
                WorkflowPhase.COMPENSATION, rejectedCompensation.get().work().phase());
        WorkflowInstanceView rejectedFinal = view(harness, fixture, rejectedId);
        assertEquals(WorkflowInstanceState.FAILED, rejectedFinal.status());
        assertEquals("APPROVAL_REJECTED", rejectedFinal.failureCode());
        assertNull(rejectedFinal.compensationTarget());
        assertEquals(BASE, rejectedFinal.completedAt());
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.approve(
                        instanceRequest(fixture, "approve-rejected", rejectedId, null, BASE), allow(fixture)));

        UUID cancelledId = UUID.fromString(startWorkflow(
                        harness,
                        fixture,
                        "cancel-start",
                        WORKFLOW_KEY,
                        1,
                        "{}",
                        UUID.randomUUID(),
                        BASE,
                        allow(fixture))
                .resultReference());
        harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0).orElseThrow();
        CommandExecutionResult cancelled = harness.workflows.cancel(
                instanceRequest(fixture, "cancel-key", cancelledId, "STOPPED", BASE), allow(fixture));
        assertFalse(cancelled.replayed());
        WorkflowInstanceView cancelling = view(harness, fixture, cancelledId);
        assertEquals(WorkflowInstanceState.COMPENSATING, cancelling.status());
        assertEquals(WorkflowInstanceState.CANCELLED, cancelling.compensationTarget());
        assertNull(cancelling.failureCode());
        assertEquals(BASE, cancelling.nextActionAt());
        Optional<WorkflowDispatchResult> cancelledCompensation =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(cancelledCompensation.isPresent());
        assertEquals(
                WorkflowPhase.COMPENSATION, cancelledCompensation.get().work().phase());
        WorkflowInstanceView cancelledFinal = view(harness, fixture, cancelledId);
        assertEquals(WorkflowInstanceState.CANCELLED, cancelledFinal.status());
        assertNull(cancelledFinal.failureCode());
        assertNull(cancelledFinal.compensationTarget());
        assertNull(cancelledFinal.currentStepOrder());
        assertEquals(BASE, cancelledFinal.completedAt());
        assertTrue(history(harness, fixture, cancelledId).stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.INSTANCE_CANCELLED));
        assertTrue(events(fixture, cancelledId).stream()
                .anyMatch(row -> row.eventType().equals(WorkflowEvents.INSTANCE_CANCELLED)
                        && row.payload().contains("\"state\":\"CANCELLED\"")));
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.cancel(
                        instanceRequest(fixture, "cancel-again", cancelledId, null, BASE), allow(fixture)));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.cancel(
                        instanceRequest(fixture, "cancel-completed", approvedId, null, BASE), allow(fixture)));

        UUID directCancelId = UUID.fromString(startWorkflow(
                        harness,
                        fixture,
                        "cancel-direct-start",
                        WORKFLOW_KEY,
                        1,
                        "{}",
                        UUID.randomUUID(),
                        BASE,
                        allow(fixture))
                .resultReference());
        CommandExecutionResult directCancel = harness.workflows.cancel(
                instanceRequest(fixture, "cancel-direct-key", directCancelId, "STOP", BASE), allow(fixture));
        assertFalse(directCancel.replayed());
        WorkflowInstanceView direct = view(harness, fixture, directCancelId);
        assertEquals(WorkflowInstanceState.CANCELLED, direct.status());
        assertNull(direct.failureCode());
        assertNull(direct.compensationTarget());
        assertNull(direct.currentStepOrder());
        assertEquals(BASE, direct.completedAt());
        assertTrue(compensations(fixture, directCancelId).isEmpty());
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE, Duration.ofSeconds(30))
                .isEmpty());
        assertTrue(history(harness, fixture, directCancelId).stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.INSTANCE_CANCELLED));
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));
    }

    @Test
    void suspendResumeOnlyTransitionsFromMatchingStateAndResetsAttemptCount() throws Exception {
        Fixture fixture = newFixture();
        AtomicInteger invocations = new AtomicInteger();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness = new Harness(List.of(new WorkflowStepRegistration("test.flaky", 1, (context, connection) -> {
            int invocation = invocations.incrementAndGet();
            if (invocation == 1) {
                throw new WorkflowStepException("TEST_TRANSIENT", false);
            }
            insertEffect(connection, context, "STEP:" + context.stepOrder() + ":" + context.contract());
            calls.add("STEP:" + context.stepOrder() + ":" + context.contract());
        })));
        WorkflowDefinition definition =
                definition(WORKFLOW_KEY, 1, normal(1, "step.one", "test.flaky", 3, 30, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());

        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.resume(
                        instanceRequest(fixture, "resume-running", instanceId, null, BASE), allow(fixture)));
        Optional<WorkflowDispatchResult> retry = harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(retry.isPresent());
        assertEquals(WorkflowDispatchOutcome.RETRY_SCHEDULED, retry.get().outcome());
        WorkflowInstanceView running = view(harness, fixture, instanceId);
        assertEquals(1, running.attemptCount());
        assertEquals(BASE.plusMillis(1000), running.nextActionAt());

        CommandExecutionResult suspended = harness.workflows.suspend(
                instanceRequest(fixture, "suspend-key", instanceId, "PAUSE", BASE.plusMillis(100)), allow(fixture));
        assertFalse(suspended.replayed());
        WorkflowInstanceView suspendedView = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.SUSPENDED, suspendedView.status());
        assertEquals(1, suspendedView.attemptCount());
        assertNull(suspendedView.nextActionAt());
        assertNull(suspendedView.leaseOwner());
        assertNull(suspendedView.leaseExpiresAt());
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE.plusSeconds(10), Duration.ofSeconds(30))
                .isEmpty());
        assertTrue(history(harness, fixture, instanceId).stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.INSTANCE_SUSPENDED
                        && "PAUSE".equals(row.detailCode())));
        OutboxEventRow suspendedEvent = events(fixture, instanceId).stream()
                .filter(row -> row.eventType().equals(WorkflowEvents.INSTANCE_SUSPENDED))
                .findFirst()
                .orElseThrow();
        assertTrue(suspendedEvent.payload().contains("\"state\":\"SUSPENDED\""));
        assertTrue(suspendedEvent.payload().contains("\"detail\":\"PAUSE\""));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.suspend(
                        instanceRequest(fixture, "suspend-again", instanceId, null, BASE.plusMillis(200)),
                        allow(fixture)));
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.resumes"));

        CommandExecutionResult resumed = harness.workflows.resume(
                instanceRequest(fixture, "resume-key", instanceId, "RESUME", BASE.plusSeconds(10)), allow(fixture));
        assertFalse(resumed.replayed());
        WorkflowInstanceView resumedView = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.RUNNING, resumedView.status());
        assertEquals(0, resumedView.attemptCount());
        assertEquals(BASE.plusSeconds(10), resumedView.nextActionAt());
        assertNull(resumedView.completedAt());
        assertTrue(history(harness, fixture, instanceId).stream()
                .anyMatch(row ->
                        row.eventType() == WorkflowHistoryEvent.INSTANCE_RESUMED && "RESUME".equals(row.detailCode())));
        OutboxEventRow resumedEvent = events(fixture, instanceId).stream()
                .filter(row -> row.eventType().equals(WorkflowEvents.INSTANCE_RESUMED))
                .findFirst()
                .orElseThrow();
        assertTrue(resumedEvent.payload().contains("\"state\":\"RUNNING\""));
        assertTrue(resumedEvent.payload().contains("\"detail\":\"RESUME\""));
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.resumes"));

        CommandExecutionResult resumeReplay = harness.workflows.resume(
                instanceRequest(fixture, "resume-key", instanceId, "RESUME", BASE.plusSeconds(10)), allow(fixture));
        assertTrue(resumeReplay.replayed());
        assertEquals(resumed.resultReference(), resumeReplay.resultReference());
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.resumes"));
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.resume(
                        instanceRequest(fixture, "resume-running-again", instanceId, null, BASE.plusSeconds(11)),
                        allow(fixture)));

        Optional<WorkflowDispatchResult> completed =
                harness.workflows.executeNext("worker-1", BASE.plusSeconds(10), allow(fixture), 0.0);
        assertTrue(completed.isPresent());
        assertEquals(WorkflowDispatchOutcome.COMPLETED, completed.get().outcome());
        assertEquals(1, completed.get().work().attemptCount());
        assertEquals(2, invocations.get());
        WorkflowInstanceView completedView = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.COMPLETED, completedView.status());
        assertEquals(BASE.plusSeconds(10), completedView.completedAt());
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_RETRY_SCHEDULED,
                        WorkflowHistoryEvent.INSTANCE_SUSPENDED,
                        WorkflowHistoryEvent.INSTANCE_RESUMED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.INSTANCE_COMPLETED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals(
                List.of("ATTEMPT-1", "ATTEMPT-1"),
                history.stream()
                        .filter(row -> row.eventType() == WorkflowHistoryEvent.STEP_STARTED)
                        .map(WorkflowHistoryView::detailCode)
                        .toList());
        assertEquals(List.of("STEP:1:test.flaky"), calls);
        assertCode(
                WorkflowErrorCode.WORKFLOW_STATE_CONFLICT,
                () -> harness.workflows.suspend(
                        instanceRequest(fixture, "suspend-completed", instanceId, null, BASE.plusSeconds(20)),
                        allow(fixture)));
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.failures"));
    }

    @Test
    void expiredLeaseWithoutReceiptExhaustsAttemptsAndFailsTerminal() throws Exception {
        Fixture fixture = newFixture();
        AtomicInteger handlerCalls = new AtomicInteger();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness = new Harness(List.of(new WorkflowStepRegistration("test.never", 1, (context, connection) -> {
            handlerCalls.incrementAndGet();
            insertEffect(connection, context, "STEP:" + context.stepOrder() + ":" + context.contract());
            calls.add("invoked");
        })));
        WorkflowDefinition definition =
                definition(WORKFLOW_KEY, 1, normal(1, "step.one", "test.never", 1, 1, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());

        Optional<ClaimedWorkflowWork> claimed = harness.workflows.claimNext("worker-a", BASE, Duration.ofSeconds(30));
        assertTrue(claimed.isPresent());
        assertEquals(1, claimed.get().attemptCount());
        assertEquals("worker-a", claimed.get().leaseOwner());
        assertEquals(BASE.plusSeconds(1), claimed.get().deadline());
        WorkflowInstanceView leased = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.RUNNING, leased.status());
        assertEquals("worker-a", leased.leaseOwner());
        assertEquals(BASE.plusSeconds(1), leased.leaseExpiresAt());
        assertEquals(BASE.plusSeconds(1), leased.nextActionAt());
        assertTrue(harness.workflows
                .claimNext("worker-b", BASE, Duration.ofSeconds(30))
                .isEmpty());
        assertEquals(0, handlerCalls.get());

        Optional<WorkflowDispatchResult> result =
                harness.workflows.executeNext("worker-b", BASE.plusSeconds(1), allow(fixture), 0.0);
        assertTrue(result.isEmpty());
        WorkflowInstanceView failed = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.FAILED, failed.status());
        assertEquals("LEASE_EXHAUSTED", failed.failureCode());
        assertNull(failed.compensationTarget());
        assertNull(failed.currentStepOrder());
        assertNull(failed.nextActionAt());
        assertNull(failed.leaseOwner());
        assertEquals(0, failed.attemptCount());
        assertEquals(BASE.plusSeconds(1), failed.completedAt());
        assertEquals(0, handlerCalls.get());
        assertTrue(effects(fixture, instanceId).isEmpty());
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ?",
                        fixture.tenant(),
                        instanceId));
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_FAILED,
                        WorkflowHistoryEvent.INSTANCE_FAILED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals("LEASE_EXHAUSTED", history.get(2).detailCode());
        assertEquals("LEASE_EXHAUSTED", history.get(3).detailCode());
        assertEquals(
                List.of(WorkflowEvents.INSTANCE_STARTED, WorkflowEvents.INSTANCE_FAILED),
                events(fixture, instanceId).stream()
                        .map(OutboxEventRow::eventType)
                        .toList());
        assertTrue(events(fixture, instanceId).get(1).payload().contains("\"detail\":\"LEASE_EXHAUSTED\""));
    }

    @Test
    void staleWorkerIsFencedAndCommittedReceiptSkipsDuplicateHandlerEffects() throws Exception {
        Fixture fixture = newFixture();
        AtomicInteger handlerCalls = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Harness harness = new Harness(List.of(new WorkflowStepRegistration("test.slow", 1, (context, connection) -> {
            int invocation = handlerCalls.incrementAndGet();
            if (invocation > 1) {
                throw new IllegalStateException("handler must run once");
            }
            insertEffect(connection, context, "STEP:" + context.stepOrder() + ":" + context.contract());
            entered.countDown();
            try {
                if (!release.await(15, TimeUnit.SECONDS)) {
                    throw new SQLException("release timeout");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new SQLException("interrupted", interrupted);
            }
        })));
        WorkflowDefinition definition =
                definition(WORKFLOW_KEY, 1, normal(1, "step.one", "test.slow", 3, 1, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Optional<WorkflowDispatchResult>> workerA =
                    executor.submit(() -> harness.workflows.executeNext("worker-a", BASE, allow(fixture), 0.0));
            assertTrue(entered.await(10, TimeUnit.SECONDS), "worker A handler must enter");
            Future<Optional<WorkflowDispatchResult>> workerB = executor.submit(
                    () -> harness.workflows.executeNext("worker-b", BASE.plusSeconds(2), allow(fixture), 0.0));
            boolean reclaimedByB = false;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (System.nanoTime() < deadline) {
                String state = ownerInTenant(
                        fixture.tenant(),
                        fixture.activeMember(),
                        connection -> text(
                                connection,
                                "SELECT coalesce(lease_owner, '') || ':' || attempt_count "
                                        + "FROM runtime.workflow_instance WHERE tenant_id = ? AND instance_id = ?",
                                fixture.tenant(),
                                instanceId));
                if ("worker-b:2".equals(state)) {
                    reclaimedByB = true;
                    break;
                }
                if (workerB.isDone()) {
                    workerB.get(1, TimeUnit.SECONDS);
                }
                Thread.sleep(20);
            }
            assertTrue(reclaimedByB, "worker B must reclaim the expired lease");
            release.countDown();
            Optional<WorkflowDispatchResult> resultA = workerA.get(15, TimeUnit.SECONDS);
            Optional<WorkflowDispatchResult> resultB = workerB.get(15, TimeUnit.SECONDS);
            assertTrue(resultA.isPresent());
            assertEquals(WorkflowDispatchOutcome.STALE, resultA.get().outcome());
            assertFalse(resultA.get().acknowledged());
            assertEquals(1, resultA.get().work().attemptCount());
            assertTrue(resultB.isPresent());
            assertEquals(WorkflowDispatchOutcome.DUPLICATE_EFFECT, resultB.get().outcome());
            assertTrue(resultB.get().acknowledged());
            assertEquals(2, resultB.get().work().attemptCount());
        } finally {
            release.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }

        assertEquals(1, handlerCalls.get());
        assertEquals(
                List.of("STEP:1:test.slow"),
                effects(fixture, instanceId).stream().map(EffectRow::value).toList());
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ?",
                        fixture.tenant(),
                        instanceId));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ? "
                                + "AND attempt_count = 1",
                        fixture.tenant(),
                        instanceId));
        WorkflowInstanceView completed = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.COMPLETED, completed.status());
        assertNull(completed.failureCode());
        assertEquals(BASE.plusSeconds(2), completed.completedAt());
        assertEquals(5, completed.historyCount());
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_COMPLETED,
                        WorkflowHistoryEvent.INSTANCE_COMPLETED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals(
                List.of("ATTEMPT-1", "ATTEMPT-2"),
                history.stream()
                        .filter(row -> row.eventType() == WorkflowHistoryEvent.STEP_STARTED)
                        .map(WorkflowHistoryView::detailCode)
                        .toList());
        assertEquals(
                1,
                history.stream()
                        .filter(row -> row.eventType() == WorkflowHistoryEvent.STEP_COMPLETED)
                        .count());
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.failures"));
    }

    @Test
    void compensationRetriesUseBackoffAndExhaustToCompensationFailed() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        AtomicInteger compensationCalls = new AtomicInteger();
        Harness harness = new Harness(List.of(
                effectHandler("test.ok", fixture, calls),
                new WorkflowStepRegistration("test.comp.flaky", 1, (context, connection) -> {
                    compensationCalls.incrementAndGet();
                    throw new WorkflowStepException("COMP_TRANSIENT", false);
                }),
                new WorkflowStepRegistration("test.det", 1, (context, connection) -> {
                    throw new WorkflowStepException("TEST_DETERMINISTIC");
                })));
        WorkflowDefinition definition = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "test.ok", 3, 30, "test.comp.flaky", 1),
                normal(2, "step.two", "test.det", 1, 30, null, null));
        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());
        assertEquals(
                WorkflowDispatchOutcome.COMPLETED,
                harness.workflows
                        .executeNext("worker-1", BASE, allow(fixture), 0.0)
                        .orElseThrow()
                        .outcome());
        assertEquals(
                WorkflowDispatchOutcome.FAILED,
                harness.workflows
                        .executeNext("worker-1", BASE, allow(fixture), 0.0)
                        .orElseThrow()
                        .outcome());
        assertEquals(
                WorkflowInstanceState.COMPENSATING,
                view(harness, fixture, instanceId).status());
        CompensationRow initial = compensations(fixture, instanceId).get(0);
        assertEquals(3, initial.maxAttempts());
        assertEquals(0, initial.attemptCount());

        Optional<WorkflowDispatchResult> attemptOne =
                harness.workflows.executeNext("worker-1", BASE, allow(fixture), 0.0);
        assertTrue(attemptOne.isPresent());
        assertEquals(WorkflowPhase.COMPENSATION, attemptOne.get().work().phase());
        assertEquals(WorkflowDispatchOutcome.RETRY_SCHEDULED, attemptOne.get().outcome());
        assertEquals(1, compensationCalls.get());
        WorkflowInstanceView retryOne = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.COMPENSATING, retryOne.status());
        assertEquals("TEST_DETERMINISTIC", retryOne.failureCode());
        assertEquals(BASE.plusMillis(1000), retryOne.nextActionAt());
        CompensationRow afterOne = compensations(fixture, instanceId).get(0);
        assertEquals("PENDING", afterOne.status());
        assertEquals(1, afterOne.attemptCount());
        assertEquals("COMP_TRANSIENT", afterOne.lastErrorCode());
        assertNull(afterOne.completedAt());
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.failures"));
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE, Duration.ofSeconds(30))
                .isEmpty());

        Optional<WorkflowDispatchResult> attemptTwo =
                harness.workflows.executeNext("worker-1", BASE.plusMillis(1000), allow(fixture), 0.0);
        assertTrue(attemptTwo.isPresent());
        assertEquals(WorkflowDispatchOutcome.RETRY_SCHEDULED, attemptTwo.get().outcome());
        assertEquals(2, attemptTwo.get().work().attemptCount());
        assertEquals(2, compensationCalls.get());
        WorkflowInstanceView retryTwo = view(harness, fixture, instanceId);
        assertEquals(BASE.plusMillis(3000), retryTwo.nextActionAt());
        CompensationRow afterTwo = compensations(fixture, instanceId).get(0);
        assertEquals("PENDING", afterTwo.status());
        assertEquals(2, afterTwo.attemptCount());
        assertEquals(0.0, counter(harness, "authority.runtime.workflow.failures"));
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE.plusMillis(1000), Duration.ofSeconds(30))
                .isEmpty());

        Optional<WorkflowDispatchResult> attemptThree =
                harness.workflows.executeNext("worker-1", BASE.plusMillis(3000), allow(fixture), 0.0);
        assertTrue(attemptThree.isPresent());
        assertEquals(WorkflowDispatchOutcome.FAILED, attemptThree.get().outcome());
        assertEquals(3, attemptThree.get().work().attemptCount());
        assertEquals(3, compensationCalls.get());
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));
        WorkflowInstanceView terminal = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.FAILED, terminal.status());
        assertEquals("COMPENSATION_FAILED", terminal.failureCode());
        assertNull(terminal.compensationTarget());
        assertNull(terminal.currentStepOrder());
        assertNull(terminal.nextActionAt());
        assertEquals(BASE.plusMillis(3000), terminal.completedAt());
        CompensationRow terminalCompensation =
                compensations(fixture, instanceId).get(0);
        assertEquals("FAILED", terminalCompensation.status());
        assertEquals(3, terminalCompensation.attemptCount());
        assertEquals("COMP_TRANSIENT", terminalCompensation.lastErrorCode());
        assertEquals(BASE.plusMillis(3000), terminalCompensation.completedAt());
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertTrue(history.stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.COMPENSATION_STEP_FAILED
                        && "COMP_TRANSIENT".equals(row.detailCode())));
        assertTrue(history.stream()
                .anyMatch(row -> row.eventType() == WorkflowHistoryEvent.INSTANCE_FAILED
                        && "COMPENSATION_FAILED".equals(row.detailCode())));
        List<OutboxEventRow> outboxEvents = events(fixture, instanceId);
        assertEquals(
                WorkflowEvents.INSTANCE_FAILED,
                outboxEvents.get(outboxEvents.size() - 1).eventType());
        assertTrue(outboxEvents.get(outboxEvents.size() - 1).payload().contains("\"detail\":\"COMPENSATION_FAILED\""));
        assertEquals(
                List.of("STEP:1:test.ok"),
                effects(fixture, instanceId).stream().map(EffectRow::value).toList());
        assertTrue(harness.workflows
                .claimNext("worker-1", BASE.plusMillis(5000), Duration.ofSeconds(30))
                .isEmpty());
    }

    @Test
    void simulationIsSideEffectFreeCoverageAwareAuthorizedAndTenantIsolated() throws Exception {
        Fixture fixture = newFixture();
        Fixture other = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        List<WorkflowStepRegistration> fullRegistrations = List.of(
                effectHandler("sim.a", fixture, calls),
                effectHandler("sim.comp.a", fixture, calls),
                effectHandler("sim.b", fixture, calls));
        Harness full = new Harness(fullRegistrations);
        WorkflowDefinition definition = definition(
                WORKFLOW_KEY,
                1,
                normal(1, "step.one", "sim.a", 2, 30, "sim.comp.a", 1),
                new WorkflowStepDefinition(
                        2, "step.approval", "approval.gate", 1, WorkflowStepMode.APPROVAL, 1, 30, null, null),
                normal(3, "step.three", "sim.b", 1, 10, null, null));
        publishDefinition(full, fixture, "sim-publish", definition, BASE, allow(fixture));
        UUID instanceId = UUID.fromString(startWorkflow(
                        full,
                        fixture,
                        "sim-start",
                        WORKFLOW_KEY,
                        1,
                        "SECRET-SIM-START",
                        UUID.randomUUID(),
                        BASE,
                        allow(fixture))
                .resultReference());

        long instancesBefore = countRows(
                fixture, "SELECT count(*) FROM runtime.workflow_instance WHERE tenant_id = ?", fixture.tenant());
        long historyBefore = countRows(
                fixture, "SELECT count(*) FROM runtime.workflow_history WHERE tenant_id = ?", fixture.tenant());
        long outboxBefore =
                countRows(fixture, "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ?", fixture.tenant());
        long deliveriesBefore = countRows(
                fixture, "SELECT count(*) FROM runtime.outbox_delivery WHERE tenant_id = ?", fixture.tenant());
        long commandsBefore = countRows(
                fixture, "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ?", fixture.tenant());
        long effectsBefore = countRows(
                fixture,
                "SELECT count(*) FROM workflow_qualification.step_effects WHERE tenant_id = ?",
                fixture.tenant());

        SimulateWorkflowRequest simulateRequest = new SimulateWorkflowRequest(
                fixture.tenant(), fixture.activeMember(), WORKFLOW_KEY, 1, "SECRET-SIM-INPUT", BASE);
        WorkflowSimulationResult result = full.workflows.simulate(simulateRequest, allow(fixture));
        assertEquals(WORKFLOW_KEY, result.workflowKey());
        assertEquals(1, result.definitionVersion());
        assertEquals(3, result.steps().size());
        assertEquals(1, result.approvalGateCount());
        assertEquals(1, result.compensationCount());
        assertTrue(result.handlerCoverageComplete());
        assertEquals(1, result.steps().get(0).stepOrder());
        assertEquals("sim.a", result.steps().get(0).contract());
        assertEquals(2, result.steps().get(0).maxAttempts());
        assertEquals("sim.comp.a", result.steps().get(0).compensationContract());
        assertEquals(1, result.steps().get(0).compensationVersion());
        assertEquals(WorkflowStepMode.APPROVAL, result.steps().get(1).mode());
        assertEquals("sim.b", result.steps().get(2).contract());
        assertEquals(10, result.steps().get(2).timeoutSeconds());
        assertTrue(calls.isEmpty());
        assertEquals(
                instancesBefore,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_instance WHERE tenant_id = ?",
                        fixture.tenant()));
        assertEquals(
                historyBefore,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_history WHERE tenant_id = ?",
                        fixture.tenant()));
        assertEquals(
                outboxBefore,
                countRows(fixture, "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ?", fixture.tenant()));
        assertEquals(
                deliveriesBefore,
                countRows(
                        fixture, "SELECT count(*) FROM runtime.outbox_delivery WHERE tenant_id = ?", fixture.tenant()));
        assertEquals(
                commandsBefore,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ?",
                        fixture.tenant()));
        assertEquals(
                effectsBefore,
                countRows(
                        fixture,
                        "SELECT count(*) FROM workflow_qualification.step_effects WHERE tenant_id = ?",
                        fixture.tenant()));

        Harness reduced = new Harness(List.of(effectHandler("sim.a", fixture, calls)));
        WorkflowSimulationResult partial = reduced.workflows.simulate(simulateRequest, allow(fixture));
        assertFalse(partial.handlerCoverageComplete());
        assertEquals(3, partial.steps().size());
        assertEquals(1, partial.approvalGateCount());
        assertEquals(1, partial.compensationCount());
        assertTrue(calls.isEmpty());
        assertCode(
                WorkflowErrorCode.WORKFLOW_DEFINITION_NOT_FOUND,
                () -> full.workflows.simulate(
                        new SimulateWorkflowRequest(
                                fixture.tenant(), fixture.activeMember(), WORKFLOW_KEY, 99, "{}", BASE),
                        allow(fixture)));
        WorkflowAuthorization denyAll = (connection, request) -> false;
        assertCode(
                WorkflowErrorCode.WORKFLOW_AUTHORIZATION_DENIED,
                () -> full.workflows.simulate(simulateRequest, denyAll));
        assertCode(
                WorkflowErrorCode.WORKFLOW_DEFINITION_NOT_FOUND,
                () -> full.workflows.simulate(
                        new SimulateWorkflowRequest(other.tenant(), other.activeMember(), WORKFLOW_KEY, 1, "{}", BASE),
                        allow(other)));
        assertTrue(full.workflows
                .instance(other.tenant(), other.activeMember(), instanceId)
                .isEmpty());
        assertTrue(full.workflows
                .history(other.tenant(), other.activeMember(), instanceId)
                .isEmpty());

        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, other.tenant(), other.activeMember());
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_definition"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_definition_step"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_instance"));
            assertEquals(0, number(connection, "SELECT count(*) FROM runtime.workflow_history"));
            connection.rollback();
        }
        try (Connection connection = runtime.getConnection()) {
            connection.setAutoCommit(false);
            setContext(connection, fixture.tenant(), fixture.activeMember());
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_definition WHERE workflow_key = ?",
                            WORKFLOW_KEY));
            assertEquals(
                    3,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_definition_step WHERE workflow_key = ?",
                            WORKFLOW_KEY));
            assertEquals(
                    1,
                    number(
                            connection,
                            "SELECT count(*) FROM runtime.workflow_instance WHERE instance_id = ?",
                            instanceId));
            assertEquals(1, number(connection, "SELECT count(*) FROM runtime.workflow_history"));
            connection.rollback();
        }
    }

    @Test
    void authorizationDenialFailsClosedForCommandsAndExecution() throws Exception {
        Fixture fixture = newFixture();
        List<String> calls = new CopyOnWriteArrayList<>();
        Harness harness = new Harness(List.of(effectHandler("test.a", fixture, calls)));
        WorkflowDefinition definition = definition(WORKFLOW_KEY, 1, normal(1, "step.one", "test.a", 1, 30, null, null));
        WorkflowAuthorization denyAll = (connection, request) -> false;

        assertCode(
                WorkflowErrorCode.WORKFLOW_AUTHORIZATION_DENIED,
                () -> publishDefinition(harness, fixture, "denied-publish", definition, BASE, denyAll));
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_definition WHERE tenant_id = ?",
                        fixture.tenant()));
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ?",
                        fixture.tenant()));

        publishDefinition(harness, fixture, "publish-key", definition, BASE, allow(fixture));
        assertCode(
                WorkflowErrorCode.WORKFLOW_AUTHORIZATION_DENIED,
                () -> harness.workflows.start(
                        new StartWorkflowRequest(
                                fixture.tenant(),
                                fixture.activeMember(),
                                "denied-start",
                                WORKFLOW_KEY,
                                1,
                                "{}",
                                UUID.randomUUID(),
                                BASE),
                        denyAll));
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_instance WHERE tenant_id = ?",
                        fixture.tenant()));
        assertEquals(
                0,
                countRows(fixture, "SELECT count(*) FROM runtime.outbox_event WHERE tenant_id = ?", fixture.tenant()));
        assertEquals(
                1,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.command_idempotency WHERE tenant_id = ?",
                        fixture.tenant()));

        UUID instanceId = UUID.fromString(startWorkflow(
                        harness, fixture, "start-key", WORKFLOW_KEY, 1, "{}", UUID.randomUUID(), BASE, allow(fixture))
                .resultReference());
        WorkflowAuthorization base = allow(fixture);
        WorkflowAuthorization denySteps = (connection, request) -> {
            if (request.action() == WorkflowAction.EXECUTE_STEP
                    || request.action() == WorkflowAction.EXECUTE_COMPENSATION) {
                return false;
            }
            return base.authorize(connection, request);
        };
        Optional<WorkflowDispatchResult> result = harness.workflows.executeNext("worker-1", BASE, denySteps, 0.0);
        assertTrue(result.isPresent());
        assertEquals(WorkflowDispatchOutcome.FAILED, result.get().outcome());
        assertTrue(result.get().acknowledged());
        WorkflowInstanceView failed = view(harness, fixture, instanceId);
        assertEquals(WorkflowInstanceState.FAILED, failed.status());
        assertEquals("WORKFLOW_AUTHORIZATION_DENIED", failed.failureCode());
        assertEquals(BASE, failed.completedAt());
        assertTrue(calls.isEmpty());
        assertTrue(effects(fixture, instanceId).isEmpty());
        assertEquals(
                0,
                countRows(
                        fixture,
                        "SELECT count(*) FROM runtime.workflow_step_receipt WHERE tenant_id = ? AND instance_id = ?",
                        fixture.tenant(),
                        instanceId));
        List<WorkflowHistoryView> history = history(harness, fixture, instanceId);
        assertEquals(
                List.of(
                        WorkflowHistoryEvent.INSTANCE_STARTED,
                        WorkflowHistoryEvent.STEP_STARTED,
                        WorkflowHistoryEvent.STEP_FAILED,
                        WorkflowHistoryEvent.INSTANCE_FAILED),
                history.stream().map(WorkflowHistoryView::eventType).toList());
        assertEquals("WORKFLOW_AUTHORIZATION_DENIED", history.get(2).detailCode());
        assertEquals("WORKFLOW_AUTHORIZATION_DENIED", history.get(3).detailCode());
        assertEquals(1.0, counter(harness, "authority.runtime.workflow.failures"));
    }

    private static final class Harness {
        final SimpleMeterRegistry meter = new SimpleMeterRegistry();
        final RuntimeMetrics metrics = new RuntimeMetrics(meter);
        final WorkflowStepRegistry stepRegistry;
        final JdbcWorkflowRuntime workflows;

        Harness(List<WorkflowStepRegistration> registrations) {
            stepRegistry = WorkflowStepRegistry.of(registrations);
            OutboxConsumerRegistry consumers = OutboxConsumerRegistry.of(WorkflowEvents.registrationsFor(OBSERVER));
            JdbcOutboxPublisher publisher = new JdbcOutboxPublisher(consumers);
            JdbcCommandIdempotency idempotency =
                    new JdbcCommandIdempotency(runtime, CommandIdempotencyPolicy.PRODUCTION, metrics);
            workflows = new JdbcWorkflowRuntime(
                    runtime, idempotency, publisher, stepRegistry, WorkflowPolicy.PRODUCTION, metrics);
        }
    }

    private static WorkflowStepRegistration effectHandler(String contract, Fixture fixture, List<String> calls) {
        return new WorkflowStepRegistration(contract, 1, (context, connection) -> {
            String value = context.phase().name() + ":" + context.stepOrder() + ":" + context.contract();
            calls.add(value);
            insertEffect(connection, context, value);
        });
    }

    private static void insertEffect(Connection connection, WorkflowStepContext context, String value)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO workflow_qualification.step_effects (tenant_id, instance_id, phase, step_order, "
                        + "attempt_count, effect_value, applied_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            statement.setObject(1, context.tenantId());
            statement.setObject(2, context.instanceId());
            statement.setString(3, context.phase().name());
            statement.setInt(4, context.stepOrder());
            statement.setInt(5, context.attemptCount());
            statement.setString(6, value);
            statement.setTimestamp(7, Timestamp.from(context.now()));
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static WorkflowStepDefinition definitionStep(
            int order,
            String key,
            String contract,
            int maxAttempts,
            int timeoutSeconds,
            String compensationContract,
            Integer compensationVersion) {
        return new WorkflowStepDefinition(
                order,
                key,
                contract,
                1,
                WorkflowStepMode.NORMAL,
                maxAttempts,
                timeoutSeconds,
                compensationContract,
                compensationVersion);
    }

    private static WorkflowStepDefinition normal(
            int order,
            String key,
            String contract,
            int maxAttempts,
            int timeoutSeconds,
            String compensationContract,
            Integer compensationVersion) {
        return definitionStep(
                order, key, contract, maxAttempts, timeoutSeconds, compensationContract, compensationVersion);
    }

    private static WorkflowDefinition definition(String key, int version, WorkflowStepDefinition... steps) {
        return new WorkflowDefinition(key, version, List.of(steps));
    }

    private static CommandExecutionResult publishDefinition(
            Harness harness,
            Fixture fixture,
            String key,
            WorkflowDefinition definition,
            Instant now,
            WorkflowAuthorization authorization) {
        return harness.workflows.publishDefinition(
                new PublishWorkflowDefinitionRequest(fixture.tenant(), fixture.activeMember(), key, definition, now),
                authorization);
    }

    private static CommandExecutionResult startWorkflow(
            Harness harness,
            Fixture fixture,
            String key,
            String workflowKey,
            int version,
            String inputPayload,
            UUID correlation,
            Instant now,
            WorkflowAuthorization authorization) {
        return harness.workflows.start(
                new StartWorkflowRequest(
                        fixture.tenant(),
                        fixture.activeMember(),
                        key,
                        workflowKey,
                        version,
                        inputPayload,
                        correlation,
                        now),
                authorization);
    }

    private static WorkflowInstanceCommandRequest instanceRequest(
            Fixture fixture, String key, UUID instanceId, String detailCode, Instant now) {
        return new WorkflowInstanceCommandRequest(
                fixture.tenant(), fixture.activeMember(), key, instanceId, detailCode, now);
    }

    private static WorkflowAuthorization allow(Fixture fixture) {
        return (connection, request) -> {
            if (!fixture.tenant().equals(request.tenantId())) {
                return false;
            }
            UUID subject = isExecution(request.action()) ? request.initiatorActorId() : request.actorId();
            if (isExecution(request.action())) {
                return fixture.activeMember().equals(subject);
            }
            return number(
                            connection,
                            "SELECT count(*) FROM tenancy.memberships WHERE tenant_id = ? AND user_id = ? "
                                    + "AND active AND disabled_at IS NULL",
                            fixture.tenant(),
                            subject)
                    == 1;
        };
    }

    private static boolean isExecution(WorkflowAction action) {
        return action == WorkflowAction.EXECUTE_STEP || action == WorkflowAction.EXECUTE_COMPENSATION;
    }

    private static WorkflowInstanceView view(Harness harness, Fixture fixture, UUID instanceId) {
        return harness.workflows
                .instance(fixture.tenant(), fixture.activeMember(), instanceId)
                .orElseThrow();
    }

    private static List<WorkflowHistoryView> history(Harness harness, Fixture fixture, UUID instanceId) {
        return harness.workflows.history(fixture.tenant(), fixture.activeMember(), instanceId);
    }

    private static List<OutboxEventRow> events(Fixture fixture, UUID instanceId) throws SQLException {
        return ownerInTenant(fixture.tenant(), fixture.activeMember(), connection -> {
            List<OutboxEventRow> rows = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT event_id, event_type, producer, event_version, aggregate_type, aggregate_id, "
                            + "aggregate_sequence, payload, occurred_at, correlation_id "
                            + "FROM runtime.outbox_event WHERE tenant_id = ? AND aggregate_id = ? "
                            + "ORDER BY aggregate_sequence, event_type")) {
                statement.setObject(1, fixture.tenant());
                statement.setString(2, instanceId.toString());
                try (ResultSet row = statement.executeQuery()) {
                    while (row.next()) {
                        rows.add(new OutboxEventRow(
                                row.getObject(1, UUID.class),
                                row.getString(2),
                                row.getString(3),
                                row.getInt(4),
                                row.getString(5),
                                row.getString(6),
                                row.getLong(7),
                                row.getString(8),
                                row.getTimestamp(9).toInstant(),
                                row.getObject(10, UUID.class)));
                    }
                }
            }
            return List.copyOf(rows);
        });
    }

    private static List<EffectRow> effects(Fixture fixture, UUID instanceId) throws SQLException {
        return ownerInTenant(fixture.tenant(), fixture.activeMember(), connection -> {
            List<EffectRow> rows = new ArrayList<>();
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT phase, step_order, attempt_count, effect_value "
                            + "FROM workflow_qualification.step_effects WHERE tenant_id = ? AND instance_id = ? "
                            + "ORDER BY CASE phase WHEN 'STEP' THEN 0 ELSE 1 END, step_order, attempt_count")) {
                statement.setObject(1, fixture.tenant());
                statement.setObject(2, instanceId);
                try (ResultSet row = statement.executeQuery()) {
                    while (row.next()) {
                        rows.add(new EffectRow(row.getString(1), row.getInt(2), row.getInt(3), row.getString(4)));
                    }
                }
            }
            return List.copyOf(rows);
        });
    }

    private static List<CompensationRow> compensations(Fixture fixture, UUID instanceId) throws SQLException {
        return ownerInTenant(fixture.tenant(), fixture.activeMember(), connection -> {
            List<CompensationRow> rows = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT step_order, contract, status, attempt_count, max_attempts, last_error_code, completed_at "
                            + "FROM runtime.workflow_compensation WHERE tenant_id = ? AND instance_id = ? "
                            + "ORDER BY step_order")) {
                statement.setObject(1, fixture.tenant());
                statement.setObject(2, instanceId);
                try (ResultSet row = statement.executeQuery()) {
                    while (row.next()) {
                        Timestamp completed = row.getTimestamp(7);
                        rows.add(new CompensationRow(
                                row.getInt(1),
                                row.getString(2),
                                row.getString(3),
                                row.getInt(4),
                                row.getInt(5),
                                row.getString(6),
                                completed == null ? null : completed.toInstant()));
                    }
                }
            }
            return List.copyOf(rows);
        });
    }

    private static long countRows(Fixture fixture, String sql, Object... values) throws SQLException {
        return ownerInTenant(fixture.tenant(), fixture.activeMember(), connection -> number(connection, sql, values));
    }

    private static Instant timestamp(Fixture fixture, String sql, Object... values) throws SQLException {
        return ownerInTenant(
                fixture.tenant(), fixture.activeMember(), connection -> timestamp(connection, sql, values));
    }

    private static double counter(Harness harness, String name) {
        return harness.meter.get(name).counter().count();
    }

    private static Fixture newFixture() throws SQLException {
        UUID tenant = UUID.randomUUID();
        UUID active = UUID.randomUUID();
        UUID nonMember = UUID.randomUUID();
        String prefix = "wq." + UUID.randomUUID() + ".";
        try (Connection connection = owner.getConnection()) {
            connection.setAutoCommit(false);
            try {
                for (UUID user : List.of(active, nonMember)) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO identity.users (user_id, login_normalized, display_name) VALUES (?, ?, ?)")) {
                        statement.setObject(1, user);
                        statement.setString(2, prefix + user.toString().substring(0, 5));
                        statement.setString(3, "WQ fixture user");
                        assertEquals(1, statement.executeUpdate());
                    }
                }
                setContext(connection, tenant, active);
                try (PreparedStatement statement =
                        connection.prepareStatement("INSERT INTO tenancy.tenants (tenant_id, name) VALUES (?, ?)")) {
                    statement.setObject(1, tenant);
                    statement.setString(2, "wq-tenant");
                    assertEquals(1, statement.executeUpdate());
                }
                setContext(connection, tenant, active);
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO tenancy.memberships (user_id, tenant_id, active, disabled_at) VALUES (?, ?, ?, ?)")) {
                    statement.setObject(1, active);
                    statement.setObject(2, tenant);
                    statement.setBoolean(3, true);
                    statement.setTimestamp(4, null);
                    assertEquals(1, statement.executeUpdate());
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
        Fixture fixture = new Fixture(tenant, active, nonMember);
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
            update(connection, "DELETE FROM runtime.workflow_step_receipt WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.workflow_compensation WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.workflow_history WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.workflow_instance WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.workflow_definition_step WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.workflow_definition WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.outbox_delivery WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.outbox_event WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.inbox WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.replay_audit WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.work_schedule WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM runtime.command_idempotency WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM workflow_qualification.step_effects WHERE tenant_id = ?", fixture.tenant());
            update(connection, "DELETE FROM audit.tenant_records WHERE tenant_id = ?", fixture.tenant());
            return null;
        });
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

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("WORKFLOW_QUALIFICATION_ENV_MISSING " + name);
        }
        return value;
    }

    private static void assertCode(WorkflowErrorCode expected, org.junit.jupiter.api.function.Executable executable) {
        WorkflowRejectedException failure = assertThrows(WorkflowRejectedException.class, executable);
        assertEquals(expected, failure.code());
    }

    private static void assertIdempotency(
            IdempotencyErrorCode expected, org.junit.jupiter.api.function.Executable executable) {
        CommandIdempotencyException failure = assertThrows(CommandIdempotencyException.class, executable);
        assertEquals(expected, failure.code());
    }

    private record Fixture(UUID tenant, UUID activeMember, UUID nonMember) {}

    private record OutboxEventRow(
            UUID eventId,
            String eventType,
            String producer,
            int eventVersion,
            String aggregateType,
            String aggregateId,
            long aggregateSequence,
            String payload,
            Instant occurredAt,
            UUID correlationId) {}

    private record EffectRow(String phase, int stepOrder, int attemptCount, String value) {}

    private record CompensationRow(
            int stepOrder,
            String contract,
            String status,
            int attemptCount,
            int maxAttempts,
            String lastErrorCode,
            Instant completedAt) {}

    @FunctionalInterface
    private interface Work<T> {
        T run(Connection connection) throws SQLException;
    }
}
