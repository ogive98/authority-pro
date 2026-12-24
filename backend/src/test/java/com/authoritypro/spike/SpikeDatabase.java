package com.authoritypro.spike;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Spike-only access to the disposable {@code authority_pro_ld_spike} database. Test scope only;
 * refuses any other database. Passwords come from the environment and are never printed.
 */
final class SpikeDatabase implements AutoCloseable {

    static final String CONSUMER_PROJECTION = "settings-projection";
    static final String CONSUMER_AUDIT = "settings-audit";
    static final List<String> CONSUMERS = List.of(CONSUMER_PROJECTION, CONSUMER_AUDIT);
    static final UUID SCHEDULER_USER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final String EXPECTED_URL = "jdbc:postgresql://127.0.0.1:5434/authority_pro_ld_spike";
    private static final List<String> STATE_TABLES = List.of(
            "tenant_settings",
            "settings_history",
            "outbox_event",
            "outbox_delivery",
            "inbox",
            "consumer_effects",
            "replay_audit",
            "event_publication",
            "work_schedule");

    private final HikariDataSource runtime;
    private final HikariDataSource migrator;
    private final JdbcTemplate jdbc;
    private final JdbcTemplate ownerJdbc;
    private final TransactionTemplate tx;
    private final TransactionTemplate ownerTx;

    private SpikeDatabase(String url, String runtimePassword, String migratorPassword) {
        if (!EXPECTED_URL.equals(url)) {
            throw new IllegalStateException(
                    "SPIKE_DATABASE_REFUSED the qualification runs only on authority_pro_ld_spike");
        }
        this.runtime = pool(
                url,
                "authority_pro_runtime",
                runtimePassword,
                4,
                "ld-spike-runtime",
                "-c statement_timeout=5000 -c lock_timeout=3000 -c row_security=on -c search_path=pg_catalog,public",
                null);
        this.migrator = pool(
                url,
                "authority_pro_migrator",
                migratorPassword,
                2,
                "ld-spike-owner",
                null,
                "SET ROLE authority_pro_owner");
        this.jdbc = new JdbcTemplate(runtime);
        this.ownerJdbc = new JdbcTemplate(migrator);
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(runtime));
        this.ownerTx = new TransactionTemplate(new DataSourceTransactionManager(migrator));
    }

    static SpikeDatabase fromEnvironment() {
        String url = required("LD_SPIKE_URL");
        String runtimePassword = required("LD_SPIKE_RUNTIME_PASSWORD");
        String migratorPassword = required("LD_SPIKE_MIGRATOR_PASSWORD");
        return new SpikeDatabase(url, runtimePassword, migratorPassword);
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("SPIKE_ENV_MISSING " + name);
        }
        return value;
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
        config.setMinimumIdle(1);
        config.setPoolName(poolName);
        if (options != null) {
            config.addDataSourceProperty("options", options);
        }
        if (initSql != null) {
            config.setConnectionInitSql(initSql);
        }
        config.setConnectionTimeout(10_000);
        return new HikariDataSource(config);
    }

    DataSource runtimeDataSource() {
        return runtime;
    }

    DataSource migratorDataSource() {
        return migrator;
    }

    <T> T inTenant(UUID tenantId, UUID userId, Function<JdbcTemplate, T> action) {
        return tx.execute(status -> {
            jdbc.query(
                    "SELECT set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true)",
                    ps -> {
                        ps.setString(1, tenantId.toString());
                        ps.setString(2, userId.toString());
                    },
                    rs -> {
                        rs.next();
                        return null;
                    });
            return action.apply(jdbc);
        });
    }

    <T> T withoutTenant(Function<JdbcTemplate, T> action) {
        return tx.execute(status -> action.apply(jdbc));
    }

    <T> T asOwner(Function<JdbcTemplate, T> action) {
        return ownerTx.execute(status -> action.apply(ownerJdbc));
    }

    /** Inbox claim and effect in one transaction; returns true only when the effect was applied. */
    boolean applyInboxEffect(
            UUID tenantId,
            UUID userId,
            String consumer,
            UUID eventId,
            String aggregateId,
            long aggregateSequence,
            String effectValue,
            Instant now) {
        return inTenant(tenantId, userId, jdbc -> {
            int inserted = jdbc.update(
                    "INSERT INTO spike.inbox (tenant_id, consumer, event_id, processed_at) VALUES (?, ?, ?, ?) "
                            + "ON CONFLICT (tenant_id, consumer, event_id) DO NOTHING",
                    tenantId,
                    consumer,
                    eventId,
                    Timestamp.from(now));
            if (inserted == 0) {
                return false;
            }
            jdbc.update(
                    "INSERT INTO spike.consumer_effects (tenant_id, consumer, event_id, aggregate_id, "
                            + "aggregate_sequence, effect_value, applied_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    tenantId,
                    consumer,
                    eventId,
                    aggregateId,
                    aggregateSequence,
                    effectValue,
                    Timestamp.from(now));
            return true;
        });
    }

    void truncateSpikeState() {
        asOwner(jdbc -> {
            jdbc.execute("TRUNCATE spike.outbox_delivery, spike.outbox_event, spike.consumer_effects, spike.inbox, "
                    + "spike.replay_audit, spike.tenant_settings, spike.settings_history, spike.event_publication, "
                    + "spike.work_schedule");
            return null;
        });
    }

    void snapshotState() {
        asOwner(jdbc -> {
            toggleForce(jdbc, false);
            for (String table : STATE_TABLES) {
                jdbc.execute("DELETE FROM spike.snapshot_" + table);
                jdbc.execute("INSERT INTO spike.snapshot_" + table + " SELECT * FROM spike." + table);
            }
            toggleForce(jdbc, true);
            return null;
        });
    }

    void wipeState() {
        asOwner(jdbc -> {
            toggleForce(jdbc, false);
            jdbc.execute("TRUNCATE spike.outbox_delivery, spike.outbox_event, spike.consumer_effects, spike.inbox, "
                    + "spike.replay_audit, spike.tenant_settings, spike.settings_history, spike.event_publication, "
                    + "spike.work_schedule");
            toggleForce(jdbc, true);
            return null;
        });
    }

    void restoreState() {
        asOwner(jdbc -> {
            toggleForce(jdbc, false);
            for (String table : STATE_TABLES) {
                jdbc.execute("INSERT INTO spike." + table + " SELECT * FROM spike.snapshot_" + table);
            }
            toggleForce(jdbc, true);
            return null;
        });
    }

    private static void toggleForce(JdbcTemplate owner, boolean force) {
        String mode = force ? "FORCE" : "NO FORCE";
        for (String table : STATE_TABLES) {
            owner.execute("ALTER TABLE spike." + table + " " + mode + " ROW LEVEL SECURITY");
        }
    }

    @Override
    public void close() {
        runtime.close();
        migrator.close();
    }
}
