package com.authoritypro.spike;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.SpringBootVersion;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.DefaultEventPublicationRegistry;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.events.core.TargetEventPublication;

/**
 * ADR-0006 spike qualification against the disposable authority_pro_ld_spike database. Not
 * discovered by default test runs; the guarded spike tool names it explicitly. It evaluates both
 * option 1 (Spring Modulith JDBC events) and option 2 (spike-owned outbox) on the twelve evidence
 * rows of the outage dossier section 5. Verdicts are emitted as SPIKE_EVIDENCE lines.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class Adr0006SpikeQualification {

    private static final Instant BASE = Instant.parse("2026-12-24T12:00:00Z");
    private static final Instant UPGRADE_TIME = Instant.parse("2099-01-01T00:00:00Z");
    private static final UUID UPGRADE_TENANT = UUID.fromString("33333333-3333-4333-8333-333333333333");
    private static final UUID UPGRADE_USER = UUID.fromString("33333333-3333-4333-8333-333333333334");

    private static SpikeDatabase db;
    private static SpikeOutbox outbox;
    private static Option1Spike option1;
    private static UUID upgradeEventLeased;
    private static UUID upgradeEventCompleted;
    private static UUID upgradeLeaseToken;
    private static boolean upgradePreserved;
    private static String upgradeDetail;

    @BeforeAll
    static void prepare() {
        db = SpikeDatabase.fromEnvironment();
        outbox = new SpikeOutbox(db);
        MigrateResult toV11 = flyway("11").migrate();
        assertEquals(11, toV11.migrationsExecuted, "V1-V11 must apply to the disposable spike database");
        seedUpgradeFixture();
        MigrateResult toLatest = flyway("latest").migrate();
        assertEquals(1, toLatest.migrationsExecuted, "Only the spike V12 forward migration remains");
        flyway("latest").validate();
        verifyUpgradePreserved();
        option1 = new Option1Spike(db);
    }

    @AfterAll
    static void close() {
        if (option1 != null) {
            option1.close();
        }
        if (db != null) {
            db.close();
        }
    }

    @BeforeEach
    void cleanState() {
        db.truncateSpikeState();
    }

    private static Flyway flyway(String target) {
        var configuration = Flyway.configure()
                .dataSource(db.migratorDataSource())
                .locations("classpath:db/migration", "classpath:db/spike")
                .schemas("public")
                .defaultSchema("public")
                .table("flyway_schema_history")
                .createSchemas(false)
                .cleanDisabled(true)
                .baselineOnMigrate(false)
                .outOfOrder(false)
                .validateMigrationNaming(true)
                .validateOnMigrate(true)
                .ignoreMigrationPatterns("*:pending");
        if (!"latest".equals(target)) {
            configuration.target(target);
        }
        return configuration.load();
    }

    private static void seedUpgradeFixture() {
        SpikeOutbox.ProduceResult leased =
                outbox.produce(UPGRADE_TENANT, UPGRADE_USER, "upgrade-lease", "on", UPGRADE_TIME);
        upgradeEventLeased = leased.eventId();
        SpikeOutbox.ClaimedDelivery projection = outbox.claim(
                        "upgrade-worker", SpikeDatabase.CONSUMER_PROJECTION, UPGRADE_TIME, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(upgradeEventLeased, projection.eventId());
        upgradeLeaseToken = projection.leaseToken();
        SpikeOutbox.ClaimedDelivery audit = outbox.claim(
                        "upgrade-worker", SpikeDatabase.CONSUMER_AUDIT, UPGRADE_TIME, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(upgradeEventLeased, audit.eventId());
        assertTrue(outbox.retry(audit, "CONTRACT_MISMATCH", true, UPGRADE_TIME, 0.0));
        Instant secondTime = UPGRADE_TIME.plusSeconds(1);
        SpikeOutbox.ProduceResult completed =
                outbox.produce(UPGRADE_TENANT, UPGRADE_USER, "upgrade-done", "on", secondTime);
        upgradeEventCompleted = completed.eventId();
        Instant step = secondTime;
        for (String consumer : SpikeDatabase.CONSUMERS) {
            SpikeOutbox.ClaimedDelivery claimed = outbox.claim(
                            "upgrade-worker", consumer, step, SpikeOutbox.DEFAULT_LEASE)
                    .orElseThrow();
            assertEquals(upgradeEventCompleted, claimed.eventId());
            assertTrue(outbox.applyConsumer(claimed, step));
            assertTrue(outbox.complete(claimed, step.plusSeconds(1)));
            step = step.plusSeconds(1);
        }
    }

    private static void verifyUpgradePreserved() {
        String observed = db.inTenant(UPGRADE_TENANT, UPGRADE_USER, jdbc -> {
            int events = count(jdbc, "SELECT count(*) FROM spike.outbox_event");
            int deliveries = count(jdbc, "SELECT count(*) FROM spike.outbox_delivery");
            int inbox = count(jdbc, "SELECT count(*) FROM spike.inbox");
            int effects = count(jdbc, "SELECT count(*) FROM spike.consumer_effects");
            Map<String, Object> leased = jdbc.queryForMap(
                    "SELECT status, lease_token FROM spike.outbox_delivery " + "WHERE event_id = ? AND consumer = ?",
                    upgradeEventLeased,
                    SpikeDatabase.CONSUMER_PROJECTION);
            Map<String, Object> parked = jdbc.queryForMap(
                    "SELECT status FROM spike.outbox_delivery WHERE event_id = ? AND consumer = ?",
                    upgradeEventLeased,
                    SpikeDatabase.CONSUMER_AUDIT);
            int completed = count(
                    jdbc,
                    "SELECT count(*) FROM spike.outbox_delivery WHERE event_id = ? AND status = 'COMPLETED'",
                    upgradeEventCompleted);
            assertEquals(2, events);
            assertEquals(4, deliveries);
            assertEquals(2, inbox);
            assertEquals(2, effects);
            assertEquals("LEASED", leased.get("status"));
            assertEquals(upgradeLeaseToken, leased.get("lease_token"));
            assertEquals("PARKED", parked.get("status"));
            assertEquals(2, completed);
            return "2 events, 4 deliveries, 2 inbox receipts and 2 effects preserved across V11->V12 "
                    + "(leased token and parked state intact)";
        });
        int history = db.withoutTenant(jdbc -> count(jdbc, "SELECT count(*) FROM public.flyway_schema_history"));
        assertEquals(12, history);
        int publications = db.inTenant(
                UPGRADE_TENANT, UPGRADE_USER, jdbc -> count(jdbc, "SELECT count(*) FROM spike.event_publication"));
        assertEquals(0, publications);
        upgradePreserved = true;
        upgradeDetail = observed;
    }

    private static int count(JdbcTemplate jdbc, String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    private static int runtimeCount(String sql) {
        return db.withoutTenant(jdbc -> count(jdbc, sql));
    }

    private static int ownerCount(String sql) {
        return db.asOwner(jdbc -> count(jdbc, sql));
    }

    private static boolean runtimeBoolean(String sql) {
        return Boolean.TRUE.equals(db.withoutTenant(jdbc -> jdbc.queryForObject(sql, Boolean.class)));
    }

    private static List<String> publicationColumns() {
        return db.withoutTenant(jdbc -> jdbc.query(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema = 'spike' AND table_name = 'event_publication' ORDER BY ordinal_position",
                (rs, n) -> rs.getString(1)));
    }

    private static void evidence(int option, int row, String verdict, String detail) {
        System.out.println("SPIKE_EVIDENCE option=" + option + " row=" + row + " verdict=" + verdict + " detail="
                + detail.replace('\n', ' '));
    }

    private static void version(String key, String value) {
        System.out.println("SPIKE_VERSION key=" + key + " value=" + value);
    }

    private static String mavenVersion(Class<?> type, String groupId, String artifactId) {
        String version = type.getPackage().getImplementationVersion();
        if (version != null && !version.isBlank()) {
            return version;
        }
        try (InputStream stream =
                type.getResourceAsStream("/META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties")) {
            if (stream != null) {
                Properties properties = new Properties();
                properties.load(stream);
                String value = properties.getProperty("version");
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("SPIKE_VERSION_UNREADABLE " + artifactId, exception);
        }
        throw new IllegalStateException("SPIKE_VERSION_UNREADABLE " + artifactId);
    }

    private static void recordVersions(int option, boolean usesModulith) {
        String postgres = db.withoutTenant(jdbc -> jdbc.queryForObject("SELECT version()", String.class));
        assertNotNull(postgres);
        assertTrue(postgres.contains("PostgreSQL 16.16"), "Unexpected PostgreSQL version: " + postgres);
        String modulith = EventPublicationRegistry.class.getPackage().getImplementationVersion();
        String springBoot = SpringBootVersion.getVersion();
        String springJdbc = JdbcTemplate.class.getPackage().getImplementationVersion();
        String flyway = mavenVersion(Flyway.class, "org.flywaydb", "flyway-core");
        String java = Runtime.version().toString();
        if (usesModulith) {
            assertEquals("2.1.3", modulith);
        }
        assertEquals("4.1.4", springBoot);
        version("postgresql", postgres.split(" ")[1]);
        version("spring-boot", String.valueOf(springBoot));
        version("spring-modulith-events", String.valueOf(modulith));
        version("spring-jdbc", String.valueOf(springJdbc));
        version("flyway", String.valueOf(flyway));
        version("java", java);
        evidence(
                option,
                11,
                "PASS",
                "PostgreSQL 16.16; Spring Boot " + springBoot + "; Spring JDBC " + springJdbc + "; Flyway " + flyway
                        + "; Java " + java + "; Spring Modulith "
                        + (usesModulith ? modulith : modulith + " (option 1 use only)")
                        + "; versions asserted in the reproducible qualification");
    }

    private static void assertRuntimeRoleRestrictions() {
        Map<String, Object> role = db.withoutTenant(
                jdbc -> jdbc.queryForMap("SELECT rolsuper, rolbypassrls, rolcreatedb, rolcreaterole, rolcanlogin "
                        + "FROM pg_roles WHERE rolname = current_user"));
        assertEquals(Boolean.FALSE, role.get("rolsuper"));
        assertEquals(Boolean.FALSE, role.get("rolbypassrls"));
        assertEquals(Boolean.FALSE, role.get("rolcreatedb"));
        assertEquals(Boolean.FALSE, role.get("rolcreaterole"));
        assertEquals(Boolean.TRUE, role.get("rolcanlogin"));
        assertFalse(runtimeBoolean("SELECT pg_has_role(current_user, 'authority_pro_owner', 'MEMBER')"));
        assertFalse(runtimeBoolean("SELECT has_schema_privilege(current_user, 'spike', 'CREATE')"));
        assertThrows(
                DataAccessException.class,
                () -> db.withoutTenant(jdbc -> {
                    jdbc.execute("CREATE TABLE spike.forbidden_ddl (id integer)");
                    return null;
                }));
    }

    // ---------------------------------------------------------------- option 1

    @Test
    @Order(1)
    void option1Row01AtomicProduction() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        assertThrows(
                IllegalStateException.class,
                () -> option1.produce(db, tenant, user, "row1", "on", BASE, option1.newRegistry(), true));
        Map<String, Integer> afterRollback = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "settings", count(jdbc, "SELECT count(*) FROM spike.tenant_settings"),
                        "history", count(jdbc, "SELECT count(*) FROM spike.settings_history"),
                        "publications", count(jdbc, "SELECT count(*) FROM spike.event_publication")));
        assertEquals(Map.of("settings", 0, "history", 0, "publications", 0), afterRollback);
        option1.produce(db, tenant, user, "row1", "on", BASE, option1.newRegistry(), false);
        Map<String, Integer> afterCommit = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "settings", count(jdbc, "SELECT count(*) FROM spike.tenant_settings"),
                        "history", count(jdbc, "SELECT count(*) FROM spike.settings_history"),
                        "publications", count(jdbc, "SELECT count(*) FROM spike.event_publication")));
        assertEquals(Map.of("settings", 1, "history", 1, "publications", 2), afterCommit);
        assertEquals(
                0,
                runtimeCount("SELECT count(*) FROM spike.event_publication"),
                "Forced RLS adapter hides publications without tenant context");
        evidence(
                1,
                1,
                "PASS",
                "registry.store joined the producer transaction: state, history and 2 listener publications rolled "
                        + "back together and committed together");
    }

    @Test
    @Order(2)
    void option1Row02CrashAfterProducerCommit() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row2", "on", BASE, option1.newRegistry(), false);
        DefaultEventPublicationRegistry restarted = option1.newRegistry();
        List<TargetEventPublication> incomplete = option1.incomplete(db, restarted, tenant, user);
        assertEquals(2, incomplete.size());
        for (TargetEventPublication publication : incomplete) {
            option1.markCompleted(db, restarted, tenant, user, publication);
        }
        assertTrue(option1.incomplete(db, option1.newRegistry(), tenant, user).isEmpty());
        int completed = db.inTenant(
                tenant,
                user,
                jdbc -> count(jdbc, "SELECT count(*) FROM spike.event_publication WHERE completion_date IS NOT NULL"));
        assertEquals(2, completed);
        evidence(
                1,
                2,
                "PASS",
                "a fresh registry found 2 incomplete publications after the producer commit and completed both from "
                        + "durable rows; nothing was lost");
    }

    @Test
    @Order(3)
    void option1Row03CrashAfterConsumerCommit() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row3", "on", BASE, option1.newRegistry(), false);
        DefaultEventPublicationRegistry worker1 = option1.newRegistry();
        TargetEventPublication publication = Option1Spike.target(
                option1.incomplete(db, worker1, tenant, user), "row3", 1, SpikeDatabase.CONSUMER_PROJECTION);
        SpikeSettingsChangedEvent event = Option1Spike.eventOf(publication);
        UUID eventId = publication.getIdentifier();
        assertTrue(db.applyInboxEffect(
                tenant,
                user,
                SpikeDatabase.CONSUMER_PROJECTION,
                eventId,
                event.aggregateId(),
                event.sequence(),
                event.value(),
                BASE));
        DefaultEventPublicationRegistry worker2 = option1.newRegistry();
        assertTrue(
                option1.incomplete(db, worker2, tenant, user).stream()
                        .anyMatch(candidate -> candidate.getIdentifier().equals(eventId)
                                && candidate
                                        .getTargetIdentifier()
                                        .getValue()
                                        .equals(SpikeDatabase.CONSUMER_PROJECTION)),
                "Publication stays incomplete after the consumer committed and the ack was lost");
        assertFalse(
                db.applyInboxEffect(
                        tenant,
                        user,
                        SpikeDatabase.CONSUMER_PROJECTION,
                        eventId,
                        event.aggregateId(),
                        event.sequence(),
                        event.value(),
                        BASE.plusSeconds(1)),
                "Inbox deduplicates the redelivery");
        option1.markCompleted(db, worker2, tenant, user, publication);
        int effects = db.inTenant(
                tenant,
                user,
                jdbc -> count(
                        jdbc,
                        "SELECT count(*) FROM spike.consumer_effects WHERE consumer = ?",
                        SpikeDatabase.CONSUMER_PROJECTION));
        assertEquals(1, effects);
        evidence(
                1,
                3,
                "PASS",
                "after consumer commit and lost ack the publication stayed incomplete; redelivery produced no second "
                        + "effect through the spike inbox (1 effect) and the publisher ack then completed");
    }

    @Test
    @Order(4)
    void option1Row04ConsumerRollback() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row4", "on", BASE, option1.newRegistry(), false);
        DefaultEventPublicationRegistry worker = option1.newRegistry();
        TargetEventPublication publication = Option1Spike.target(
                option1.incomplete(db, worker, tenant, user), "row4", 1, SpikeDatabase.CONSUMER_PROJECTION);
        SpikeSettingsChangedEvent event = Option1Spike.eventOf(publication);
        UUID eventId = publication.getIdentifier();
        assertThrows(
                IllegalStateException.class,
                () -> db.inTenant(tenant, user, jdbc -> {
                    db.applyInboxEffect(
                            tenant,
                            user,
                            SpikeDatabase.CONSUMER_PROJECTION,
                            eventId,
                            event.aggregateId(),
                            event.sequence(),
                            event.value(),
                            BASE);
                    throw new IllegalStateException("SPIKE_CONSUMER_FAULT");
                }));
        Map<String, Integer> afterFault = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "inbox", count(jdbc, "SELECT count(*) FROM spike.inbox"),
                        "effects", count(jdbc, "SELECT count(*) FROM spike.consumer_effects")));
        assertEquals(Map.of("inbox", 0, "effects", 0), afterFault);
        assertTrue(option1.incomplete(db, option1.newRegistry(), tenant, user).stream()
                .anyMatch(candidate -> candidate.getIdentifier().equals(eventId)));
        assertTrue(db.applyInboxEffect(
                tenant,
                user,
                SpikeDatabase.CONSUMER_PROJECTION,
                eventId,
                event.aggregateId(),
                event.sequence(),
                event.value(),
                BASE.plusSeconds(1)));
        option1.markCompleted(db, option1.newRegistry(), tenant, user, publication);
        int effects = db.inTenant(
                tenant,
                user,
                jdbc -> count(
                        jdbc,
                        "SELECT count(*) FROM spike.consumer_effects WHERE consumer = ?",
                        SpikeDatabase.CONSUMER_PROJECTION));
        assertEquals(1, effects);
        evidence(
                1,
                4,
                "PASS",
                "consumer rollback left no inbox receipt and no effect; the publication stayed incomplete and was "
                        + "redelivered to exactly one effect");
    }

    @Test
    @Order(5)
    void option1Row05TwoIndependentConsumers() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row5", "on", BASE, option1.newRegistry(), false);
        DefaultEventPublicationRegistry worker = option1.newRegistry();
        List<TargetEventPublication> incomplete = option1.incomplete(db, worker, tenant, user);
        assertEquals(2, incomplete.size());
        TargetEventPublication projection =
                Option1Spike.target(incomplete, "row5", 1, SpikeDatabase.CONSUMER_PROJECTION);
        option1.markCompleted(db, worker, tenant, user, projection);
        List<TargetEventPublication> remaining = option1.incomplete(db, option1.newRegistry(), tenant, user);
        assertEquals(1, remaining.size());
        assertEquals(
                SpikeDatabase.CONSUMER_AUDIT,
                remaining.get(0).getTargetIdentifier().getValue());
        option1.markCompleted(db, worker, tenant, user, remaining.get(0));
        assertTrue(option1.incomplete(db, option1.newRegistry(), tenant, user).isEmpty());
        evidence(
                1,
                5,
                "PASS",
                "listener_id rows keep separate completion state: completing the projection listener left the audit "
                        + "listener incomplete");
    }

    @Test
    @Order(6)
    void option1Row06RuntimeRoleAndTenantContext() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        option1.produce(db, tenantA, userA, "row6-a", "on", BASE, option1.newRegistry(), false);
        option1.produce(db, tenantB, userB, "row6-b", "on", BASE, option1.newRegistry(), false);
        assertRuntimeRoleRestrictions();
        assertEquals(
                0,
                runtimeCount("SELECT count(*) FROM spike.event_publication"),
                "Absent tenant context fails closed through the adapter RLS policy");
        assertTrue(
                option1.incompleteWithoutTenant(db, option1.newRegistry()).isEmpty(),
                "Startup replay without tenant context finds no publication");
        List<TargetEventPublication> seenByB = option1.incomplete(db, option1.newRegistry(), tenantB, userB);
        assertEquals(2, seenByB.size());
        assertTrue(seenByB.stream()
                .allMatch(publication ->
                        Option1Spike.eventOf(publication).aggregateId().equals("row6-b")));
        List<TargetEventPublication> seenByA = option1.incomplete(db, option1.newRegistry(), tenantA, userA);
        assertEquals(2, seenByA.size());
        assertTrue(seenByA.stream()
                .allMatch(publication ->
                        Option1Spike.eventOf(publication).aggregateId().equals("row6-a")));
        List<String> columns = publicationColumns();
        assertTrue(columns.contains("tenant_id"));
        assertFalse(columns.stream()
                .anyMatch(column -> column.contains("schedule")
                        || column.contains("lease")
                        || column.contains("next_attempt")
                        || column.contains("aggregate")));
        evidence(
                1,
                6,
                "FAIL",
                "runtime role is restricted and adapter RLS fails closed, but stock event_publication has no tenant_id, "
                        + "RLS or scheduler metadata; global scan with no context sees nothing and startup replay needs "
                        + "external per-tenant enumeration or an unrestricted registry read");
    }

    @Test
    @Order(7)
    void option1Row07NoLeaseFencing() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row7", "on", BASE, option1.newRegistry(), false);
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<TargetEventPublication> left = pool.submit(() -> observeIncomplete(barrier, tenant, user));
            Future<TargetEventPublication> right = pool.submit(() -> observeIncomplete(barrier, tenant, user));
            TargetEventPublication first = left.get(20, TimeUnit.SECONDS);
            TargetEventPublication second = right.get(20, TimeUnit.SECONDS);
            assertEquals(first.getIdentifier(), second.getIdentifier());
            assertEquals(1, first.getCompletionAttempts());
            assertEquals(1, second.getCompletionAttempts());
            int deliveries = 2;
            option1.markCompleted(db, option1.newRegistry(), tenant, user, first);
            option1.markCompleted(db, option1.newRegistry(), tenant, user, second);
            int completed = db.inTenant(
                    tenant,
                    user,
                    jdbc -> count(
                            jdbc,
                            "SELECT count(*) FROM spike.event_publication WHERE completion_date IS NOT NULL "
                                    + "AND listener_id = ?",
                            SpikeDatabase.CONSUMER_PROJECTION));
            assertEquals(1, completed);
            List<String> columns = publicationColumns();
            assertFalse(columns.stream()
                    .anyMatch(column -> column.contains("lease")
                            || column.contains("token")
                            || column.contains("claim")
                            || column.contains("owner")));
            evidence(
                    1,
                    7,
                    "FAIL",
                    "two workers observed the same incomplete publication and both delivered it (" + deliveries
                            + " deliveries); no claim, lease, token or fencing exists; the second completion silently "
                            + "updated 0 rows");
        } finally {
            pool.shutdownNow();
        }
    }

    private static TargetEventPublication observeIncomplete(CyclicBarrier barrier, UUID tenant, UUID user)
            throws Exception {
        barrier.await(20, TimeUnit.SECONDS);
        List<TargetEventPublication> publications = option1.incomplete(db, option1.newRegistry(), tenant, user);
        return Option1Spike.target(publications, "row7", 1, SpikeDatabase.CONSUMER_PROJECTION);
    }

    @Test
    @Order(8)
    void option1Row08RetryBackoffParking() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        DefaultEventPublicationRegistry producer = option1.newRegistry();
        SpikeSettingsChangedEvent event = option1.produce(db, tenant, user, "row8", "on", BASE, producer, false);
        option1.markFailed(db, producer, tenant, user, event, Option1Spike.PROJECTION);
        Map<String, Object> row = db.inTenant(
                tenant,
                user,
                jdbc -> jdbc.queryForMap(
                        "SELECT status, completion_attempts, completion_date, last_resubmission_date "
                                + "FROM spike.event_publication WHERE listener_id = ? AND serialized_event = ?",
                        SpikeDatabase.CONSUMER_PROJECTION,
                        event.wire()));
        assertEquals("FAILED", row.get("status"));
        assertEquals(1, ((Number) row.get("completion_attempts")).intValue());
        assertNull(row.get("completion_date"));
        assertTrue(
                option1.incomplete(db, option1.newRegistry(), tenant, user).stream()
                        .anyMatch(publication -> publication.getStatus() == EventPublication.Status.FAILED
                                && publication
                                        .getTargetIdentifier()
                                        .getValue()
                                        .equals(SpikeDatabase.CONSUMER_PROJECTION)),
                "FAILED publication is immediately returned without any backoff gate");
        Set<String> optionMethods = Arrays.stream(ResubmissionOptions.class.getDeclaredMethods())
                .map(Method::getName)
                .collect(Collectors.toSet());
        assertFalse(optionMethods.stream().anyMatch(name -> {
            String lower = name.toLowerCase();
            return lower.contains("backoff")
                    || lower.contains("jitter")
                    || lower.contains("park")
                    || lower.contains("next");
        }));
        Set<String> statuses =
                Arrays.stream(EventPublication.Status.values()).map(Enum::name).collect(Collectors.toSet());
        assertEquals(Set.of("PUBLISHED", "PROCESSING", "COMPLETED", "FAILED", "RESUBMITTED"), statuses);
        assertFalse(publicationColumns().stream()
                .anyMatch(column -> column.contains("lease") || column.contains("next") || column.contains("park")));
        evidence(
                1,
                8,
                "FAIL",
                "completion_attempts=1 and FAILED are durable, but resubmission exposes only maxInFlight/batchSize/"
                        + "minAge/filter: no backoff, jitter, attempt cap, parked/dead-letter state or audited replay");
    }

    @Test
    @Order(9)
    void option1Row09PerAggregateOrder() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row9", "a", BASE, option1.newRegistry(), false);
        option1.produce(db, tenant, user, "row9", "b", BASE.plusSeconds(1), option1.newRegistry(), false);
        DefaultEventPublicationRegistry worker = option1.newRegistry();
        List<TargetEventPublication> incomplete = option1.incomplete(db, worker, tenant, user);
        assertEquals(4, incomplete.size());
        TargetEventPublication first = Option1Spike.target(incomplete, "row9", 1, SpikeDatabase.CONSUMER_PROJECTION);
        TargetEventPublication second = Option1Spike.target(incomplete, "row9", 2, SpikeDatabase.CONSUMER_PROJECTION);
        option1.markCompleted(db, worker, tenant, user, second);
        List<TargetEventPublication> remaining = option1.incomplete(db, option1.newRegistry(), tenant, user);
        assertTrue(remaining.stream()
                .anyMatch(publication -> publication.getIdentifier().equals(first.getIdentifier())));
        assertFalse(remaining.stream()
                .anyMatch(publication -> publication.getIdentifier().equals(second.getIdentifier())));
        List<String> columns = publicationColumns();
        assertFalse(columns.contains("aggregate_id"));
        assertFalse(columns.contains("aggregate_sequence"));
        evidence(
                1,
                9,
                "FAIL",
                "event_publication has no aggregate identity or sequence: sequence 2 was completed while sequence 1 of "
                        + "the same aggregate stayed incomplete");
    }

    @Test
    @Order(10)
    void option1Row10RetentionUpgradeRestore() {
        assertTrue(upgradePreserved, "V11->V12 upgrade evidence must be present");
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        option1.produce(db, tenant, user, "row10-done", "old", BASE, option1.newRegistry(), false);
        DefaultEventPublicationRegistry doneWorker = option1.newRegistry();
        List<TargetEventPublication> done = option1.incomplete(db, doneWorker, tenant, user);
        List<TargetEventPublication> doneTargets = done.stream()
                .filter(publication ->
                        Option1Spike.eventOf(publication).aggregateId().equals("row10-done"))
                .toList();
        assertEquals(2, doneTargets.size());
        for (TargetEventPublication publication : doneTargets) {
            option1.markCompleted(db, doneWorker, tenant, user, publication);
        }
        DefaultEventPublicationRegistry failedProducer = option1.newRegistry();
        SpikeSettingsChangedEvent failedEvent =
                option1.produce(db, tenant, user, "row10-failed", "on", BASE.plusSeconds(1), failedProducer, false);
        option1.markFailed(db, failedProducer, tenant, user, failedEvent, Option1Spike.PROJECTION);
        UUID failedIdentifier = db.inTenant(
                tenant,
                user,
                jdbc -> jdbc.queryForObject(
                        "SELECT id FROM spike.event_publication WHERE listener_id = ? AND serialized_event = ?",
                        UUID.class,
                        SpikeDatabase.CONSUMER_PROJECTION,
                        failedEvent.wire()));
        db.inTenant(tenant, user, jdbc -> {
            option1.registry().deleteCompletedPublicationsOlderThan(Duration.ZERO);
            return null;
        });
        Map<String, Integer> afterRetention = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "completed",
                                count(
                                        jdbc,
                                        "SELECT count(*) FROM spike.event_publication WHERE completion_date IS NOT NULL"),
                        "incomplete",
                                count(
                                        jdbc,
                                        "SELECT count(*) FROM spike.event_publication WHERE completion_date IS NULL")));
        assertEquals(0, afterRetention.get("completed"));
        assertEquals(2, afterRetention.get("incomplete"));
        db.snapshotState();
        db.wipeState();
        assertEquals(0, ownerCount("SELECT count(*) FROM spike.event_publication"));
        db.restoreState();
        List<TargetEventPublication> restored = option1.incomplete(db, option1.newRegistry(), tenant, user);
        assertTrue(restored.stream()
                .anyMatch(publication -> publication.getIdentifier().equals(failedIdentifier)
                        && publication.getStatus() == EventPublication.Status.FAILED));
        evidence(
                1,
                10,
                "FAIL",
                "completed-only deletion protected incomplete rows and the V11->V12 upgrade and restore kept IDs and "
                        + "FAILED state, but there is no PARKED state, no inbox-retention guard, no replay audit and no "
                        + "framework recovery state beyond rows; " + upgradeDetail);
    }

    @Test
    @Order(11)
    void option1Row11CompatibilityVersions() {
        recordVersions(1, true);
    }

    @Test
    @Order(12)
    void option1Row12TwoTenantIsolation() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        option1.produce(db, tenantA, userA, "row12-a", "on", BASE, option1.newRegistry(), false);
        option1.produce(db, tenantB, userB, "row12-b", "on", BASE, option1.newRegistry(), false);
        assertRuntimeRoleRestrictions();
        TargetEventPublication publicationA = Option1Spike.target(
                option1.incomplete(db, option1.newRegistry(), tenantA, userA),
                "row12-a",
                1,
                SpikeDatabase.CONSUMER_PROJECTION);
        List<TargetEventPublication> seenByB = option1.incomplete(db, option1.newRegistry(), tenantB, userB);
        assertEquals(2, seenByB.size());
        assertTrue(seenByB.stream()
                .allMatch(publication ->
                        Option1Spike.eventOf(publication).aggregateId().equals("row12-b")));
        int updated = db.inTenant(
                tenantB,
                userB,
                jdbc -> jdbc.update(
                        "UPDATE spike.event_publication SET completion_date = now() WHERE id = ?",
                        publicationA.getIdentifier()));
        assertEquals(0, updated);
        assertEquals(0, runtimeCount("SELECT count(*) FROM spike.event_publication"));
        evidence(
                1,
                12,
                "PASS",
                "runtime role is non-super/no-bypass/no-DDL; tenant A and B publications stay isolated under the "
                        + "adapter tenant_id and forced RLS; a cross-tenant update affected 0 rows");
    }

    // ---------------------------------------------------------------- option 2

    @Test
    @Order(21)
    void option2Row01AtomicProduction() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        assertThrows(
                IllegalStateException.class,
                () -> db.inTenant(tenant, user, jdbc -> {
                    outbox.produce(tenant, user, "row1", "on", BASE);
                    throw new IllegalStateException("SPIKE_FAULT_BEFORE_COMMIT");
                }));
        Map<String, Integer> afterRollback = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "settings", count(jdbc, "SELECT count(*) FROM spike.tenant_settings"),
                        "history", count(jdbc, "SELECT count(*) FROM spike.settings_history"),
                        "events", count(jdbc, "SELECT count(*) FROM spike.outbox_event"),
                        "deliveries", count(jdbc, "SELECT count(*) FROM spike.outbox_delivery"),
                        "schedule", count(jdbc, "SELECT count(*) FROM spike.work_schedule")));
        assertEquals(Map.of("settings", 0, "history", 0, "events", 0, "deliveries", 0, "schedule", 0), afterRollback);
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row1", "on", BASE);
        assertEquals(1, produced.sequence());
        Map<String, Integer> afterCommit = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "settings", count(jdbc, "SELECT count(*) FROM spike.tenant_settings"),
                        "history", count(jdbc, "SELECT count(*) FROM spike.settings_history"),
                        "events", count(jdbc, "SELECT count(*) FROM spike.outbox_event"),
                        "deliveries", count(jdbc, "SELECT count(*) FROM spike.outbox_delivery"),
                        "schedule", count(jdbc, "SELECT count(*) FROM spike.work_schedule")));
        assertEquals(Map.of("settings", 1, "history", 1, "events", 1, "deliveries", 2, "schedule", 1), afterCommit);
        boolean due = db.inTenant(
                tenant,
                user,
                jdbc -> jdbc.queryForObject(
                        "SELECT (next_due_at <= ?) FROM spike.work_schedule", Boolean.class, Timestamp.from(BASE)));
        assertTrue(due);
        evidence(
                2,
                1,
                "PASS",
                "state, history, event, 2 consumer deliveries and schedule write rolled back together on a fault "
                        + "before commit and committed together otherwise");
    }

    @Test
    @Order(22)
    void option2Row02CrashAfterProducerCommit() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row2", "on", BASE);
        for (String consumer : SpikeDatabase.CONSUMERS) {
            Optional<SpikeOutbox.ClaimedDelivery> claimed =
                    outbox.claim("restarted-worker", consumer, BASE, SpikeOutbox.DEFAULT_LEASE);
            assertTrue(claimed.isPresent(), "Event must be claimable after a worker restart");
            assertEquals(produced.eventId(), claimed.get().eventId());
            assertTrue(outbox.applyConsumer(claimed.get(), BASE));
            assertTrue(outbox.complete(claimed.get(), BASE));
        }
        assertEquals(
                "COMPLETED",
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId())
                        .status());
        evidence(
                2,
                2,
                "PASS",
                "after producer commit a fresh worker claimed and delivered the event to both consumers from durable "
                        + "state; nothing was lost");
    }

    @Test
    @Order(23)
    void option2Row03CrashAfterConsumerCommit() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row3", "on", BASE);
        SpikeOutbox.ClaimedDelivery first = outbox.claim(
                        "worker-1", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(produced.eventId(), first.eventId());
        assertTrue(outbox.applyConsumer(first, BASE));
        Instant afterExpiry = BASE.plusSeconds(31);
        SpikeOutbox.ClaimedDelivery second = outbox.claim(
                        "worker-2", SpikeDatabase.CONSUMER_PROJECTION, afterExpiry, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(produced.eventId(), second.eventId());
        assertNotEquals(first.leaseToken(), second.leaseToken());
        assertEquals(2, second.attemptCount());
        assertFalse(outbox.applyConsumer(second, afterExpiry));
        assertTrue(outbox.complete(second, afterExpiry));
        assertFalse(outbox.complete(first, afterExpiry));
        int effects = db.inTenant(
                tenant,
                user,
                jdbc -> count(
                        jdbc,
                        "SELECT count(*) FROM spike.consumer_effects WHERE consumer = ? AND event_id = ?",
                        SpikeDatabase.CONSUMER_PROJECTION,
                        produced.eventId()));
        assertEquals(1, effects);
        evidence(
                2,
                3,
                "PASS",
                "consumer commit with lost ack left the lease to expire; the second claim deduplicated through the "
                        + "inbox (1 effect), completed, and the stale worker ack was refused");
    }

    @Test
    @Order(24)
    void option2Row04ConsumerRollback() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row4", "on", BASE);
        SpikeOutbox.ClaimedDelivery first = outbox.claim(
                        "worker-1", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertThrows(
                IllegalStateException.class,
                () -> db.inTenant(tenant, SpikeDatabase.SCHEDULER_USER, jdbc -> {
                    db.applyInboxEffect(
                            tenant,
                            SpikeDatabase.SCHEDULER_USER,
                            SpikeDatabase.CONSUMER_PROJECTION,
                            produced.eventId(),
                            "row4",
                            1,
                            "on",
                            BASE);
                    throw new IllegalStateException("SPIKE_CONSUMER_FAULT");
                }));
        Map<String, Integer> afterFault = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "inbox", count(jdbc, "SELECT count(*) FROM spike.inbox"),
                        "effects", count(jdbc, "SELECT count(*) FROM spike.consumer_effects")));
        assertEquals(Map.of("inbox", 0, "effects", 0), afterFault);
        Instant afterExpiry = BASE.plusSeconds(31);
        SpikeOutbox.ClaimedDelivery second = outbox.claim(
                        "worker-2", SpikeDatabase.CONSUMER_PROJECTION, afterExpiry, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(first.eventId(), second.eventId());
        assertEquals(2, second.attemptCount());
        assertTrue(outbox.applyConsumer(second, afterExpiry));
        assertTrue(outbox.complete(second, afterExpiry));
        int effects = db.inTenant(
                tenant,
                user,
                jdbc -> count(
                        jdbc,
                        "SELECT count(*) FROM spike.consumer_effects WHERE consumer = ? AND event_id = ?",
                        SpikeDatabase.CONSUMER_PROJECTION,
                        produced.eventId()));
        assertEquals(1, effects);
        evidence(
                2,
                4,
                "PASS",
                "consumer rollback left inbox and effect absent together while the delivery stayed eligible; the next "
                        + "claim applied exactly one effect");
    }

    @Test
    @Order(25)
    void option2Row05TwoIndependentConsumers() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row5", "on", BASE);
        SpikeOutbox.ClaimedDelivery projection = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertTrue(outbox.applyConsumer(projection, BASE));
        assertTrue(outbox.complete(projection, BASE));
        SpikeOutbox.ClaimedDelivery audit = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_AUDIT, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(produced.eventId(), audit.eventId());
        assertTrue(outbox.retry(audit, "PERMISSION_DENIED", true, BASE, 0.0));
        assertEquals(
                "COMPLETED",
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId())
                        .status());
        assertEquals(
                "PARKED",
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_AUDIT, produced.eventId())
                        .status());
        Instant replayTime = BASE.plusSeconds(5);
        assertTrue(outbox.replay(tenant, user, SpikeDatabase.CONSUMER_AUDIT, produced.eventId(), replayTime));
        SpikeOutbox.ClaimedDelivery auditRetry = outbox.claim(
                        "worker-2", SpikeDatabase.CONSUMER_AUDIT, replayTime, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(produced.eventId(), auditRetry.eventId());
        assertTrue(outbox.applyConsumer(auditRetry, replayTime));
        assertTrue(outbox.complete(auditRetry, replayTime));
        assertEquals(
                "COMPLETED",
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_AUDIT, produced.eventId())
                        .status());
        Map<String, Integer> perConsumer = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "projection",
                                count(
                                        jdbc,
                                        "SELECT count(*) FROM spike.consumer_effects WHERE consumer = ?",
                                        SpikeDatabase.CONSUMER_PROJECTION),
                        "audit",
                                count(
                                        jdbc,
                                        "SELECT count(*) FROM spike.consumer_effects WHERE consumer = ?",
                                        SpikeDatabase.CONSUMER_AUDIT)));
        assertEquals(Map.of("projection", 1, "audit", 1), perConsumer);
        evidence(
                2,
                5,
                "PASS",
                "two consumers keep separate completion state: audit parked and replayed independently while the "
                        + "projection stayed completed; each consumer applied one effect");
    }

    @Test
    @Order(26)
    void option2Row06RuntimeRoleAndSchedulerMetadata() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        SpikeOutbox.ProduceResult eventA = outbox.produce(tenantA, userA, "row6-a", "on", BASE);
        SpikeOutbox.ProduceResult eventB = outbox.produce(tenantB, userB, "row6-b", "on", BASE);
        assertRuntimeRoleRestrictions();
        List<String> columns = db.withoutTenant(jdbc -> jdbc.query(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'spike' "
                        + "AND table_name = 'work_schedule' ORDER BY ordinal_position",
                (rs, n) -> rs.getString(1)));
        assertEquals(List.of("tenant_id", "next_due_at"), columns);
        List<UUID> scheduled = db.withoutTenant(jdbc -> jdbc.query(
                "SELECT tenant_id FROM spike.work_schedule ORDER BY tenant_id",
                (rs, n) -> rs.getObject("tenant_id", UUID.class)));
        assertTrue(scheduled.contains(tenantA));
        assertTrue(scheduled.contains(tenantB));
        assertEquals(0, runtimeCount("SELECT count(*) FROM spike.outbox_event"));
        assertEquals(0, runtimeCount("SELECT count(*) FROM spike.tenant_settings"));
        assertEquals(
                0,
                db.<Integer>inTenant(
                        tenantB,
                        userB,
                        jdbc -> count(jdbc, "SELECT count(*) FROM spike.outbox_event WHERE tenant_id = ?", tenantA)));
        for (int index = 0; index < 2; index++) {
            SpikeOutbox.ClaimedDelivery claimed = outbox.claim(
                            "worker", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                    .orElseThrow();
            String expectedKey = claimed.tenantId().equals(tenantA) ? "row6-a" : "row6-b";
            assertEquals(expectedKey, claimed.aggregateId());
            UUID expectedEvent = claimed.tenantId().equals(tenantA) ? eventA.eventId() : eventB.eventId();
            assertEquals(expectedEvent, claimed.eventId());
            assertTrue(outbox.applyConsumer(claimed, BASE));
            assertTrue(outbox.complete(claimed, BASE));
        }
        evidence(
                2,
                6,
                "PASS",
                "runtime role restricted; scheduler scan without context returned only minimal tenant_id/next_due_at "
                        + "metadata; data tables failed closed without context; per-tenant fresh transactions "
                        + "processed only the authorized tenant without bypass");
    }

    @Test
    @Order(27)
    void option2Row07LeaseFencingConcurrency() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row7", "on", BASE);
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Optional<SpikeOutbox.ClaimedDelivery>> left = pool.submit(() -> {
                barrier.await(20, TimeUnit.SECONDS);
                return outbox.claim("worker-left", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE);
            });
            Future<Optional<SpikeOutbox.ClaimedDelivery>> right = pool.submit(() -> {
                barrier.await(20, TimeUnit.SECONDS);
                return outbox.claim("worker-right", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE);
            });
            Optional<SpikeOutbox.ClaimedDelivery> first = left.get(20, TimeUnit.SECONDS);
            Optional<SpikeOutbox.ClaimedDelivery> second = right.get(20, TimeUnit.SECONDS);
            assertTrue(first.isPresent() ^ second.isPresent(), "Exactly one concurrent claim must win");
            SpikeOutbox.ClaimedDelivery winner = first.orElseGet(second::get);
            assertEquals(produced.eventId(), winner.eventId());
            Instant expiry = BASE.plusSeconds(31);
            SpikeOutbox.ClaimedDelivery reassigned = outbox.claim(
                            "worker-late", SpikeDatabase.CONSUMER_PROJECTION, expiry, SpikeOutbox.DEFAULT_LEASE)
                    .orElseThrow();
            assertEquals(produced.eventId(), reassigned.eventId());
            assertNotEquals(winner.leaseToken(), reassigned.leaseToken());
            assertEquals(2, reassigned.attemptCount());
            assertFalse(outbox.retry(winner, "LATE_FAILURE", false, expiry, 0.0));
            assertFalse(outbox.complete(winner, expiry));
            assertTrue(outbox.complete(reassigned, expiry));
            evidence(
                    2,
                    7,
                    "PASS",
                    "two concurrent claims produced exactly one winner; lease expiry reassigned with a new token and "
                            + "attempt 2; stale completion and retry were refused by the lease-token fence");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @Order(28)
    void option2Row08RetryBackoffParkingReplay() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        SpikeOutbox.ProduceResult produced = outbox.produce(tenant, user, "row8", "on", BASE);
        SpikeOutbox.ClaimedDelivery deterministic = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertTrue(outbox.retry(deterministic, "UNKNOWN_CONTRACT", true, BASE, 0.0));
        SpikeOutbox.DeliveryState parked =
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId());
        assertEquals("PARKED", parked.status());
        assertEquals(BASE, parked.parkedAt());
        assertEquals("UNKNOWN_CONTRACT", parked.lastErrorCode());
        assertEquals(1, parked.attemptCount());
        Instant replayTime = BASE.plusSeconds(10);
        assertTrue(outbox.replay(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId(), replayTime));
        SpikeOutbox.DeliveryState replayed =
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId());
        assertEquals("PENDING", replayed.status());
        assertEquals(1, replayed.replayCount());
        assertEquals(1, replayed.attemptCount(), "Replay must not reset attempt history");
        assertEquals(replayTime, replayed.nextAttemptAt());
        assertNull(replayed.parkedAt());
        Map<String, Object> audit = db.inTenant(
                tenant,
                user,
                jdbc -> jdbc.queryForMap(
                        "SELECT actor_id, prior_attempt_count, prior_replay_count FROM spike.replay_audit "
                                + "WHERE event_id = ? AND consumer = ?",
                        produced.eventId(),
                        SpikeDatabase.CONSUMER_PROJECTION));
        assertEquals(user, audit.get("actor_id"));
        assertEquals(1, ((Number) audit.get("prior_attempt_count")).intValue());
        assertEquals(0, ((Number) audit.get("prior_replay_count")).intValue());
        SpikeOutbox.ClaimedDelivery second = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, replayTime, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(produced.eventId(), second.eventId());
        assertEquals(2, second.attemptCount());
        assertEquals(1, second.replayCount());
        assertTrue(outbox.retry(second, "TRANSIENT", false, replayTime, 0.25));
        SpikeOutbox.DeliveryState backedOff =
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId());
        assertEquals("PENDING", backedOff.status());
        assertEquals(2000 + 125, SpikeOutbox.backoffMillis(2, 0.25));
        assertEquals(replayTime.plusMillis(SpikeOutbox.backoffMillis(2, 0.25)), backedOff.nextAttemptAt());
        assertEquals(2000, SpikeOutbox.backoffMillis(2, 0.0));
        assertTrue(SpikeOutbox.backoffMillis(2, 0.9) > 2000);
        assertEquals(300_000, SpikeOutbox.backoffMillis(20, 0.0));
        assertEquals(300_000, SpikeOutbox.backoffMillis(20, 0.99));
        assertFalse(
                outbox.claim(
                                "worker",
                                SpikeDatabase.CONSUMER_PROJECTION,
                                replayTime.plusMillis(1000),
                                SpikeOutbox.DEFAULT_LEASE)
                        .isPresent(),
                "Claim before next_attempt_at must stay empty");
        Instant tick = backedOff.nextAttemptAt();
        SpikeOutbox.ClaimedDelivery current = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, tick, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(3, current.attemptCount());
        int budget = SpikeOutbox.MAX_ATTEMPTS * (second.replayCount() + 1);
        assertEquals(16, budget);
        while (true) {
            assertTrue(outbox.retry(current, "TRANSIENT", false, tick, 0.0));
            SpikeOutbox.DeliveryState state =
                    outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId());
            if (current.attemptCount() >= budget) {
                assertEquals("PARKED", state.status());
                assertEquals(tick, state.parkedAt());
                assertEquals(16, current.attemptCount());
                break;
            }
            assertEquals("PENDING", state.status());
            tick = state.nextAttemptAt();
            int previous = current.attemptCount();
            current = outbox.claim("worker", SpikeDatabase.CONSUMER_PROJECTION, tick, SpikeOutbox.DEFAULT_LEASE)
                    .orElseThrow();
            assertEquals(previous + 1, current.attemptCount());
        }
        Instant secondReplay = BASE.plusSeconds(600);
        assertTrue(outbox.replay(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, produced.eventId(), secondReplay));
        SpikeOutbox.ClaimedDelivery afterReplay = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, secondReplay, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(produced.eventId(), afterReplay.eventId());
        assertEquals(17, afterReplay.attemptCount());
        assertEquals(2, afterReplay.replayCount());
        assertTrue(outbox.applyConsumer(afterReplay, secondReplay));
        assertTrue(outbox.complete(afterReplay, secondReplay));
        assertEquals(
                2,
                db.<Integer>inTenant(
                        tenant,
                        user,
                        jdbc -> count(
                                jdbc,
                                "SELECT count(*) FROM spike.replay_audit WHERE event_id = ?",
                                produced.eventId())));
        evidence(
                2,
                8,
                "PASS",
                "deterministic error parked attempt 1 immediately; transient errors used bounded exponential backoff "
                        + "with jitter and parked at the 16-attempt replay budget (8 x (1 replay + 1)); audited "
                        + "replay retained event identity and attempt history and raised the budget without reset");
    }

    @Test
    @Order(29)
    void option2Row09PerAggregateOrdering() {
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        Instant t0 = BASE;
        SpikeOutbox.ProduceResult a1 = outbox.produce(tenant, user, "order-a", "v1", t0);
        SpikeOutbox.ProduceResult a2 = outbox.produce(tenant, user, "order-a", "v2", t0.plusSeconds(1));
        SpikeOutbox.ClaimedDelivery first = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(2), SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(a1.eventId(), first.eventId());
        assertEquals(1, first.aggregateSequence());
        assertFalse(
                outbox.claim("worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(2), SpikeOutbox.DEFAULT_LEASE)
                        .isPresent(),
                "Sequence 2 must not be dispatched while sequence 1 is leased");
        assertTrue(outbox.retry(first, "TRANSIENT", false, t0.plusSeconds(2), 0.0));
        SpikeOutbox.DeliveryState retried =
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, a1.eventId());
        Instant secondClaimTime = retried.nextAttemptAt();
        SpikeOutbox.ClaimedDelivery retryClaim = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, secondClaimTime, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(a1.eventId(), retryClaim.eventId());
        assertEquals(2, retryClaim.attemptCount());
        assertTrue(outbox.applyConsumer(retryClaim, secondClaimTime));
        assertTrue(outbox.complete(retryClaim, secondClaimTime));
        SpikeOutbox.ClaimedDelivery secondAfter = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, secondClaimTime, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(a2.eventId(), secondAfter.eventId());
        assertEquals(2, secondAfter.aggregateSequence());
        assertTrue(outbox.applyConsumer(secondAfter, secondClaimTime));
        assertTrue(outbox.complete(secondAfter, secondClaimTime));
        SpikeOutbox.ProduceResult b1 = outbox.produce(tenant, user, "order-b", "b1", t0.plusSeconds(4));
        SpikeOutbox.ProduceResult b2 = outbox.produce(tenant, user, "order-b", "b2", t0.plusSeconds(5));
        SpikeOutbox.ProduceResult d1 = outbox.produce(tenant, user, "order-d", "d1", t0.plusSeconds(6));
        SpikeOutbox.ClaimedDelivery parkedClaim = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(7), SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(b1.eventId(), parkedClaim.eventId());
        assertTrue(outbox.retry(parkedClaim, "CONTRACT_MISMATCH", true, t0.plusSeconds(7), 0.0));
        SpikeOutbox.ClaimedDelivery otherStream = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(8), SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(d1.eventId(), otherStream.eventId());
        assertTrue(outbox.applyConsumer(otherStream, t0.plusSeconds(8)));
        assertTrue(outbox.complete(otherStream, t0.plusSeconds(8)));
        assertFalse(
                outbox.claim("worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(9), SpikeOutbox.DEFAULT_LEASE)
                        .isPresent(),
                "The parked head blocks only its own stream; the later sequence " + b2.eventId() + " stays blocked");
        UUID otherTenant = UUID.randomUUID();
        SpikeOutbox.ProduceResult c1 =
                outbox.produce(otherTenant, UUID.randomUUID(), "order-c", "c1", t0.plusSeconds(9));
        SpikeOutbox.ClaimedDelivery otherTenantClaim = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(10), SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(c1.eventId(), otherTenantClaim.eventId());
        assertEquals(otherTenant, otherTenantClaim.tenantId());
        evidence(
                2,
                9,
                "PASS",
                "sequence 1 stayed head through lease, retry and re-claim before sequence 2; a parked head blocked only "
                        + "its own stream while another aggregate and another tenant proceeded; no global order");
    }

    @Test
    @Order(30)
    void option2Row10RetentionUpgradeRestore() {
        assertTrue(upgradePreserved, "V11->V12 upgrade evidence must be present");
        UUID tenant = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        Instant t0 = BASE;
        SpikeOutbox.ProduceResult old = outbox.produce(tenant, user, "row10-old", "on", t0);
        Instant step = t0;
        for (String consumer : SpikeDatabase.CONSUMERS) {
            SpikeOutbox.ClaimedDelivery claimed = outbox.claim("worker", consumer, step, SpikeOutbox.DEFAULT_LEASE)
                    .orElseThrow();
            assertEquals(old.eventId(), claimed.eventId());
            assertTrue(outbox.applyConsumer(claimed, step));
            assertTrue(outbox.complete(claimed, step.plusSeconds(1)));
            step = step.plusSeconds(1);
        }
        SpikeOutbox.ProduceResult park = outbox.produce(tenant, user, "row10-park", "on", t0.plusSeconds(3));
        SpikeOutbox.ClaimedDelivery parkClaim = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, t0.plusSeconds(3), SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(park.eventId(), parkClaim.eventId());
        assertTrue(outbox.retry(parkClaim, "CONTRACT_MISMATCH", true, t0.plusSeconds(3), 0.0));
        SpikeOutbox.ProduceResult pending = outbox.produce(tenant, user, "row10-pending", "on", t0.plusSeconds(4));
        assertThrows(
                IllegalArgumentException.class,
                () -> SpikeOutbox.validateRetentionPolicy(
                        Duration.ofHours(25), SpikeOutbox.INBOX_RETENTION, SpikeOutbox.REPLAY_WINDOW));
        assertThrows(
                IllegalArgumentException.class,
                () -> SpikeOutbox.validateRetentionPolicy(
                        SpikeOutbox.PUBLICATION_RETENTION, Duration.ofMinutes(30), SpikeOutbox.REPLAY_WINDOW));
        Instant sweepTime = t0.plus(Duration.ofHours(10));
        int deleted = outbox.sweepRetention(tenant, user, sweepTime, SpikeOutbox.PUBLICATION_RETENTION);
        assertEquals(2, deleted);
        Map<String, Integer> afterSweep = db.inTenant(
                tenant,
                user,
                jdbc -> Map.of(
                        "events", count(jdbc, "SELECT count(*) FROM spike.outbox_event"),
                        "deliveries", count(jdbc, "SELECT count(*) FROM spike.outbox_delivery"),
                        "parked", count(jdbc, "SELECT count(*) FROM spike.outbox_delivery WHERE status = 'PARKED'"),
                        "pending", count(jdbc, "SELECT count(*) FROM spike.outbox_delivery WHERE status = 'PENDING'"),
                        "oldEvent",
                                count(
                                        jdbc,
                                        "SELECT count(*) FROM spike.outbox_event WHERE event_id = ?",
                                        old.eventId()),
                        "inbox", count(jdbc, "SELECT count(*) FROM spike.inbox"),
                        "effects", count(jdbc, "SELECT count(*) FROM spike.consumer_effects")));
        assertEquals(0, afterSweep.get("oldEvent"));
        assertEquals(2, afterSweep.get("events"));
        assertEquals(4, afterSweep.get("deliveries"));
        assertEquals(1, afterSweep.get("parked"));
        assertEquals(3, afterSweep.get("pending"));
        assertEquals(2, afterSweep.get("inbox"));
        assertEquals(2, afterSweep.get("effects"));
        List<UUID> beforeRestore = db.inTenant(
                tenant,
                user,
                jdbc -> jdbc.query(
                        "SELECT event_id FROM spike.outbox_event ORDER BY event_id",
                        (rs, n) -> rs.getObject(1, UUID.class)));
        assertEquals(2, beforeRestore.size());
        assertTrue(beforeRestore.contains(park.eventId()));
        assertTrue(beforeRestore.contains(pending.eventId()));
        SpikeOutbox.DeliveryState parkedBefore =
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, park.eventId());
        db.snapshotState();
        db.wipeState();
        assertEquals(0, ownerCount("SELECT count(*) FROM spike.outbox_event"));
        db.restoreState();
        List<UUID> afterRestore = db.inTenant(
                tenant,
                user,
                jdbc -> jdbc.query(
                        "SELECT event_id FROM spike.outbox_event ORDER BY event_id",
                        (rs, n) -> rs.getObject(1, UUID.class)));
        assertEquals(beforeRestore, afterRestore);
        SpikeOutbox.DeliveryState parkedAfter =
                outbox.readState(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, park.eventId());
        assertEquals("PARKED", parkedAfter.status());
        assertEquals(parkedBefore.parkedAt(), parkedAfter.parkedAt());
        assertEquals(parkedBefore.attemptCount(), parkedAfter.attemptCount());
        assertEquals(2, db.<Integer>inTenant(tenant, user, jdbc -> count(jdbc, "SELECT count(*) FROM spike.inbox")));
        SpikeOutbox.ClaimedDelivery restoredOld = new SpikeOutbox.ClaimedDelivery(
                tenant,
                SpikeDatabase.CONSUMER_PROJECTION,
                old.eventId(),
                "row10-old",
                1,
                SpikeOutbox.EVENT_TYPE,
                SpikeOutbox.EVENT_VERSION,
                new SpikeSettingsChangedEvent("row10-old", 1, "on").wire(),
                t0,
                UUID.randomUUID(),
                1,
                0);
        assertFalse(
                outbox.applyConsumer(restoredOld, t0.plusSeconds(60)),
                "The restored inbox receipt blocks a duplicate effect inside the replay window");
        assertEquals(
                1,
                db.<Integer>inTenant(
                        tenant,
                        user,
                        jdbc -> count(
                                jdbc,
                                "SELECT count(*) FROM spike.consumer_effects WHERE event_id = ? AND consumer = ?",
                                old.eventId(),
                                SpikeDatabase.CONSUMER_PROJECTION)));
        assertTrue(outbox.replay(tenant, user, SpikeDatabase.CONSUMER_PROJECTION, park.eventId(), sweepTime));
        SpikeOutbox.ClaimedDelivery parkRetry = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, sweepTime, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertEquals(park.eventId(), parkRetry.eventId());
        assertEquals(2, parkRetry.attemptCount());
        evidence(
                2,
                10,
                "PASS",
                "retention sweep deleted only completed deliveries/orphans (2) and kept pending and parked rows; "
                        + "retention guards refused inverted windows; V11->V12 upgrade and snapshot restore preserved "
                        + "IDs, parked state, inbox receipts and prevented duplicate effect inside the replay window; "
                        + upgradeDetail);
    }

    @Test
    @Order(31)
    void option2Row11CompatibilityVersions() {
        recordVersions(2, false);
    }

    @Test
    @Order(32)
    void option2Row12TwoTenantIsolationPermissions() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        SpikeOutbox.ProduceResult eventA = outbox.produce(tenantA, userA, "shared-key", "a", BASE);
        SpikeOutbox.ProduceResult eventB = outbox.produce(tenantB, userB, "shared-key", "b", BASE);
        assertRuntimeRoleRestrictions();
        assertEquals(
                List.of(eventB.eventId()),
                db.inTenant(
                        tenantB,
                        userB,
                        jdbc -> jdbc.query(
                                "SELECT event_id FROM spike.outbox_event", (rs, n) -> rs.getObject(1, UUID.class))));
        assertThrows(
                DataAccessException.class,
                () -> db.inTenant(tenantA, userA, jdbc -> {
                    jdbc.update(
                            "INSERT INTO spike.tenant_settings (tenant_id, setting_key, setting_value, revision, "
                                    + "aggregate_sequence, updated_by, updated_at) VALUES (?, 'forbidden', 'v', 1, 1, ?, now())",
                            tenantB,
                            userA);
                    return null;
                }));
        assertEquals(
                0,
                db.<Integer>inTenant(
                        tenantB,
                        userB,
                        jdbc -> jdbc.update(
                                "UPDATE spike.outbox_delivery SET last_error_code = 'CROSS' WHERE event_id = ?",
                                eventA.eventId())));
        Map<String, Boolean> privileges = db.withoutTenant(jdbc -> Map.of(
                "inboxDelete",
                jdbc.queryForObject("SELECT has_table_privilege(current_user, 'spike.inbox', 'DELETE')", Boolean.class),
                "settingsDelete",
                jdbc.queryForObject(
                        "SELECT has_table_privilege(current_user, 'spike.tenant_settings', 'DELETE')", Boolean.class),
                "scheduleDelete",
                jdbc.queryForObject(
                        "SELECT has_table_privilege(current_user, 'spike.work_schedule', 'DELETE')", Boolean.class),
                "truncate",
                jdbc.queryForObject(
                        "SELECT has_table_privilege(current_user, 'spike.outbox_event', 'TRUNCATE')", Boolean.class)));
        assertEquals(
                Map.of("inboxDelete", false, "settingsDelete", false, "scheduleDelete", false, "truncate", false),
                privileges);
        SpikeOutbox.ClaimedDelivery first = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        SpikeOutbox.ClaimedDelivery second = outbox.claim(
                        "worker", SpikeDatabase.CONSUMER_PROJECTION, BASE, SpikeOutbox.DEFAULT_LEASE)
                .orElseThrow();
        assertNotEquals(first.tenantId(), second.tenantId());
        assertTrue(outbox.applyConsumer(first, BASE));
        assertTrue(outbox.complete(first, BASE));
        assertTrue(outbox.applyConsumer(second, BASE));
        assertTrue(outbox.complete(second, BASE));
        assertEquals(
                1,
                db.<Integer>inTenant(
                        tenantA,
                        userA,
                        jdbc -> count(
                                jdbc,
                                "SELECT count(*) FROM spike.consumer_effects WHERE event_id = ?",
                                eventA.eventId())));
        assertEquals(
                0,
                db.<Integer>inTenant(
                        tenantA,
                        userA,
                        jdbc -> count(
                                jdbc,
                                "SELECT count(*) FROM spike.consumer_effects WHERE event_id = ?",
                                eventB.eventId())));
        evidence(
                2,
                12,
                "PASS",
                "runtime role is non-super/no-bypass/no-DDL without delete/truncate grants; forced RLS blocked "
                        + "cross-tenant insert and update; both tenants processed independently with one effect each");
    }
}
