package com.authoritypro.spike;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Spike-only option 2 mechanism: durable outbox with per-consumer delivery state, lease fencing,
 * bounded backoff, parking, audited replay and per-stream ordering. Never production code.
 */
final class SpikeOutbox {

    static final int MAX_ATTEMPTS = 8;
    static final Duration INITIAL_DELAY = Duration.ofSeconds(1);
    static final Duration DELAY_CAP = Duration.ofMinutes(5);
    static final Duration DEFAULT_LEASE = Duration.ofSeconds(30);
    static final Duration PUBLICATION_RETENTION = Duration.ofHours(1);
    static final Duration INBOX_RETENTION = Duration.ofHours(24);
    static final Duration REPLAY_WINDOW = Duration.ofHours(1);
    static final String EVENT_TYPE = "spike.tenant-settings.changed";
    static final int EVENT_VERSION = 1;
    static final String AGGREGATE_TYPE = "tenant-setting";

    record ProduceResult(UUID eventId, long sequence, long revision) {}

    record ClaimedDelivery(
            UUID tenantId,
            String consumer,
            UUID eventId,
            String aggregateId,
            long aggregateSequence,
            String eventType,
            int eventVersion,
            String payload,
            Instant occurredAt,
            UUID leaseToken,
            int attemptCount,
            int replayCount) {}

    record DeliveryState(
            String status,
            int attemptCount,
            int replayCount,
            Instant nextAttemptAt,
            UUID leaseToken,
            String leaseOwner,
            Instant leaseExpiresAt,
            Instant parkedAt,
            Instant completedAt,
            String lastErrorCode) {}

    private final SpikeDatabase db;

    SpikeOutbox(SpikeDatabase db) {
        this.db = db;
    }

    ProduceResult produce(UUID tenantId, UUID userId, String settingKey, String newValue, Instant now) {
        return db.inTenant(tenantId, userId, jdbc -> {
            List<Object[]> previous = jdbc.query(
                    "SELECT setting_value, revision, aggregate_sequence FROM spike.tenant_settings "
                            + "WHERE setting_key = ? FOR UPDATE",
                    (rs, n) -> new Object[] {
                        rs.getString("setting_value"), rs.getLong("revision"), rs.getLong("aggregate_sequence")
                    },
                    settingKey);
            String oldValue = previous.isEmpty() ? null : (String) previous.get(0)[0];
            long revision = previous.isEmpty() ? 1 : (Long) previous.get(0)[1] + 1;
            long sequence = previous.isEmpty() ? 1 : (Long) previous.get(0)[2] + 1;
            if (previous.isEmpty()) {
                jdbc.update(
                        "INSERT INTO spike.tenant_settings (tenant_id, setting_key, setting_value, revision, "
                                + "aggregate_sequence, updated_by, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        tenantId,
                        settingKey,
                        newValue,
                        revision,
                        sequence,
                        userId,
                        Timestamp.from(now));
            } else {
                jdbc.update(
                        "UPDATE spike.tenant_settings SET setting_value = ?, revision = ?, aggregate_sequence = ?, "
                                + "updated_by = ?, updated_at = ? WHERE tenant_id = ? AND setting_key = ?",
                        newValue,
                        revision,
                        sequence,
                        userId,
                        Timestamp.from(now),
                        tenantId,
                        settingKey);
            }
            jdbc.update(
                    "INSERT INTO spike.settings_history (tenant_id, setting_key, revision, old_value, new_value, "
                            + "actor_id, occurred_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    tenantId,
                    settingKey,
                    revision,
                    oldValue,
                    newValue,
                    userId,
                    Timestamp.from(now));
            UUID eventId = UUID.randomUUID();
            SpikeSettingsChangedEvent event = new SpikeSettingsChangedEvent(settingKey, sequence, newValue);
            jdbc.update(
                    "INSERT INTO spike.outbox_event (tenant_id, event_id, aggregate_type, aggregate_id, "
                            + "aggregate_sequence, event_type, event_version, payload, occurred_at, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    tenantId,
                    eventId,
                    AGGREGATE_TYPE,
                    settingKey,
                    sequence,
                    EVENT_TYPE,
                    EVENT_VERSION,
                    event.wire(),
                    Timestamp.from(now),
                    Timestamp.from(now));
            for (String consumer : SpikeDatabase.CONSUMERS) {
                jdbc.update(
                        "INSERT INTO spike.outbox_delivery (tenant_id, consumer, event_id, status, attempt_count, "
                                + "replay_count, next_attempt_at, created_at) "
                                + "VALUES (?, ?, ?, 'PENDING', 0, 0, ?, ?)",
                        tenantId,
                        consumer,
                        eventId,
                        Timestamp.from(now),
                        Timestamp.from(now));
            }
            upsertSchedule(jdbc, tenantId, now);
            return new ProduceResult(eventId, sequence, revision);
        });
    }

    Optional<ClaimedDelivery> claim(String workerId, String consumer, Instant now, Duration leaseDuration) {
        List<UUID> candidates = db.withoutTenant(jdbc -> jdbc.query(
                "SELECT tenant_id FROM spike.work_schedule WHERE next_due_at <= ? "
                        + "ORDER BY next_due_at, tenant_id LIMIT 20",
                (rs, n) -> rs.getObject("tenant_id", UUID.class),
                Timestamp.from(now)));
        for (UUID tenantId : candidates) {
            Optional<ClaimedDelivery> claimed = db.inTenant(
                    tenantId,
                    SpikeDatabase.SCHEDULER_USER,
                    jdbc -> claimForTenant(jdbc, tenantId, workerId, consumer, now, leaseDuration));
            if (claimed.isPresent()) {
                return claimed;
            }
            db.inTenant(tenantId, SpikeDatabase.SCHEDULER_USER, jdbc -> {
                refreshSchedule(jdbc, tenantId, now);
                return null;
            });
        }
        return Optional.empty();
    }

    private Optional<ClaimedDelivery> claimForTenant(
            JdbcTemplate jdbc, UUID tenantId, String workerId, String consumer, Instant now, Duration leaseDuration) {
        List<Boolean> due = jdbc.query(
                "SELECT (next_due_at <= ?) FROM spike.work_schedule WHERE tenant_id = ? FOR UPDATE SKIP LOCKED",
                (rs, n) -> rs.getBoolean(1),
                Timestamp.from(now),
                tenantId);
        if (due.isEmpty() || !due.get(0)) {
            return Optional.empty();
        }
        List<Object[]> heads = jdbc.query(
                """
                SELECT d.event_id, d.attempt_count, d.replay_count
                FROM spike.outbox_delivery d
                JOIN spike.outbox_event e ON e.tenant_id = d.tenant_id AND e.event_id = d.event_id
                WHERE d.tenant_id = ?
                  AND d.consumer = ?
                  AND d.attempt_count < ? * (d.replay_count + 1)
                  AND ((d.status = 'PENDING' AND d.next_attempt_at <= ?)
                    OR (d.status = 'LEASED' AND d.lease_expires_at <= ?))
                  AND NOT EXISTS (
                    SELECT 1
                    FROM spike.outbox_delivery p
                    JOIN spike.outbox_event pe ON pe.tenant_id = p.tenant_id AND pe.event_id = p.event_id
                    WHERE p.tenant_id = d.tenant_id
                      AND p.consumer = d.consumer
                      AND pe.aggregate_type = e.aggregate_type
                      AND pe.aggregate_id = e.aggregate_id
                      AND pe.aggregate_sequence < e.aggregate_sequence
                      AND p.status <> 'COMPLETED')
                ORDER BY e.occurred_at, e.aggregate_sequence, e.event_id
                LIMIT 1
                FOR UPDATE OF d SKIP LOCKED
                """,
                (rs, n) -> new Object[] {
                    rs.getObject("event_id", UUID.class), rs.getInt("attempt_count"), rs.getInt("replay_count")
                },
                tenantId,
                consumer,
                MAX_ATTEMPTS,
                Timestamp.from(now),
                Timestamp.from(now));
        if (heads.isEmpty()) {
            refreshSchedule(jdbc, tenantId, now);
            return Optional.empty();
        }
        UUID eventId = (UUID) heads.get(0)[0];
        int attemptCount = (Integer) heads.get(0)[1] + 1;
        int replayCount = (Integer) heads.get(0)[2];
        UUID leaseToken = UUID.randomUUID();
        int updated = jdbc.update(
                "UPDATE spike.outbox_delivery SET status = 'LEASED', lease_owner = ?, lease_token = ?, "
                        + "lease_expires_at = ?, lease_claimed_at = ?, attempt_count = ? "
                        + "WHERE tenant_id = ? AND consumer = ? AND event_id = ?",
                workerId,
                leaseToken,
                Timestamp.from(now.plus(leaseDuration)),
                Timestamp.from(now),
                attemptCount,
                tenantId,
                consumer,
                eventId);
        if (updated != 1) {
            throw new IllegalStateException("SPIKE_CLAIM_FAILED");
        }
        ClaimedDelivery delivery = jdbc.queryForObject(
                "SELECT aggregate_id, aggregate_sequence, event_type, event_version, payload, occurred_at "
                        + "FROM spike.outbox_event WHERE tenant_id = ? AND event_id = ?",
                (rs, n) -> new ClaimedDelivery(
                        tenantId,
                        consumer,
                        eventId,
                        rs.getString("aggregate_id"),
                        rs.getLong("aggregate_sequence"),
                        rs.getString("event_type"),
                        rs.getInt("event_version"),
                        rs.getString("payload"),
                        rs.getTimestamp("occurred_at").toInstant(),
                        leaseToken,
                        attemptCount,
                        replayCount),
                tenantId,
                eventId);
        refreshSchedule(jdbc, tenantId, now);
        return Optional.of(delivery);
    }

    DeliveryState readState(UUID tenantId, UUID userId, String consumer, UUID eventId) {
        return db.inTenant(tenantId, userId, jdbc -> readState(jdbc, tenantId, consumer, eventId));
    }

    static DeliveryState readState(JdbcTemplate jdbc, UUID tenantId, String consumer, UUID eventId) {
        List<DeliveryState> rows = jdbc.query(
                "SELECT status, attempt_count, replay_count, next_attempt_at, lease_token, lease_owner, "
                        + "lease_expires_at, parked_at, completed_at, last_error_code FROM spike.outbox_delivery "
                        + "WHERE tenant_id = ? AND consumer = ? AND event_id = ?",
                (rs, n) -> new DeliveryState(
                        rs.getString("status"),
                        rs.getInt("attempt_count"),
                        rs.getInt("replay_count"),
                        instant(rs, "next_attempt_at"),
                        rs.getObject("lease_token", UUID.class),
                        rs.getString("lease_owner"),
                        instant(rs, "lease_expires_at"),
                        instant(rs, "parked_at"),
                        instant(rs, "completed_at"),
                        rs.getString("last_error_code")),
                tenantId,
                consumer,
                eventId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    boolean complete(ClaimedDelivery delivery, Instant now) {
        return db.inTenant(delivery.tenantId(), SpikeDatabase.SCHEDULER_USER, jdbc -> {
            lockSchedule(jdbc, delivery.tenantId());
            int updated = jdbc.update(
                    "UPDATE spike.outbox_delivery SET status = 'COMPLETED', completed_at = ?, lease_owner = NULL, "
                            + "lease_token = NULL, lease_expires_at = NULL, lease_claimed_at = NULL "
                            + "WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED' "
                            + "AND lease_token = ?",
                    Timestamp.from(now),
                    delivery.tenantId(),
                    delivery.consumer(),
                    delivery.eventId(),
                    delivery.leaseToken());
            refreshSchedule(jdbc, delivery.tenantId(), now);
            return updated == 1;
        });
    }

    boolean retry(
            ClaimedDelivery delivery, String errorCode, boolean deterministic, Instant now, double jitterFraction) {
        return db.inTenant(delivery.tenantId(), SpikeDatabase.SCHEDULER_USER, jdbc -> {
            lockSchedule(jdbc, delivery.tenantId());
            DeliveryState state = readState(jdbc, delivery.tenantId(), delivery.consumer(), delivery.eventId());
            if (state == null
                    || !"LEASED".equals(state.status())
                    || !delivery.leaseToken().equals(state.leaseToken())) {
                return false;
            }
            boolean exhausted = state.attemptCount() >= MAX_ATTEMPTS * (state.replayCount() + 1);
            if (deterministic || exhausted) {
                int parked = jdbc.update(
                        "UPDATE spike.outbox_delivery SET status = 'PARKED', parked_at = ?, last_error_code = ?, "
                                + "lease_owner = NULL, lease_token = NULL, lease_expires_at = NULL, "
                                + "lease_claimed_at = NULL WHERE tenant_id = ? AND consumer = ? AND event_id = ? "
                                + "AND status = 'LEASED' AND lease_token = ?",
                        Timestamp.from(now),
                        errorCode,
                        delivery.tenantId(),
                        delivery.consumer(),
                        delivery.eventId(),
                        delivery.leaseToken());
                refreshSchedule(jdbc, delivery.tenantId(), now);
                return parked == 1;
            }
            Instant next = now.plusMillis(backoffMillis(state.attemptCount(), jitterFraction));
            int updated = jdbc.update(
                    "UPDATE spike.outbox_delivery SET status = 'PENDING', next_attempt_at = ?, last_error_code = ?, "
                            + "lease_owner = NULL, lease_token = NULL, lease_expires_at = NULL, lease_claimed_at = NULL "
                            + "WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED' "
                            + "AND lease_token = ?",
                    Timestamp.from(next),
                    errorCode,
                    delivery.tenantId(),
                    delivery.consumer(),
                    delivery.eventId(),
                    delivery.leaseToken());
            refreshSchedule(jdbc, delivery.tenantId(), now);
            return updated == 1;
        });
    }

    static long backoffMillis(int attemptCount, double jitterFraction) {
        if (attemptCount < 1 || Double.isNaN(jitterFraction) || jitterFraction < 0 || jitterFraction >= 1) {
            throw new IllegalArgumentException("Invalid backoff input");
        }
        long cap = DELAY_CAP.toMillis();
        long base = INITIAL_DELAY.toMillis();
        for (int index = 1; index < attemptCount && base < cap; index++) {
            base = Math.min(cap, base * 2);
        }
        long jittered = base + (long) Math.floor(base * 0.25 * jitterFraction);
        return Math.min(cap, jittered);
    }

    boolean replay(UUID tenantId, UUID actorId, String consumer, UUID eventId, Instant now) {
        return db.inTenant(tenantId, actorId, jdbc -> {
            lockSchedule(jdbc, tenantId);
            DeliveryState state = readState(jdbc, tenantId, consumer, eventId);
            if (state == null || !"PARKED".equals(state.status())) {
                return false;
            }
            jdbc.update(
                    "INSERT INTO spike.replay_audit (tenant_id, consumer, event_id, actor_id, prior_attempt_count, "
                            + "prior_replay_count, replayed_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    tenantId,
                    consumer,
                    eventId,
                    actorId,
                    state.attemptCount(),
                    state.replayCount(),
                    Timestamp.from(now));
            int updated = jdbc.update(
                    "UPDATE spike.outbox_delivery SET status = 'PENDING', replay_count = replay_count + 1, "
                            + "next_attempt_at = ?, parked_at = NULL, last_error_code = NULL "
                            + "WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'PARKED' "
                            + "AND replay_count = ?",
                    Timestamp.from(now),
                    tenantId,
                    consumer,
                    eventId,
                    state.replayCount());
            upsertSchedule(jdbc, tenantId, now);
            refreshSchedule(jdbc, tenantId, now);
            return updated == 1;
        });
    }

    boolean applyConsumer(ClaimedDelivery delivery, Instant now) {
        SpikeSettingsChangedEvent event = validate(delivery);
        return db.applyInboxEffect(
                delivery.tenantId(),
                SpikeDatabase.SCHEDULER_USER,
                delivery.consumer(),
                delivery.eventId(),
                event.aggregateId(),
                event.sequence(),
                event.value(),
                now);
    }

    private static SpikeSettingsChangedEvent validate(ClaimedDelivery delivery) {
        if (!EVENT_TYPE.equals(delivery.eventType()) || delivery.eventVersion() != EVENT_VERSION) {
            throw new IllegalArgumentException("Unknown spike event contract");
        }
        SpikeSettingsChangedEvent event = SpikeSettingsChangedEvent.parse(delivery.payload());
        if (!event.aggregateId().equals(delivery.aggregateId()) || event.sequence() != delivery.aggregateSequence()) {
            throw new IllegalArgumentException("Spike event aggregate mismatch");
        }
        return event;
    }

    static void validateRetentionPolicy(Duration publicationRetention, Duration inboxRetention, Duration replayWindow) {
        if (inboxRetention.compareTo(replayWindow) <= 0) {
            throw new IllegalArgumentException("SPIKE_INBOX_RETENTION_NOT_BEYOND_REPLAY_WINDOW");
        }
        if (publicationRetention.compareTo(inboxRetention) > 0) {
            throw new IllegalArgumentException("SPIKE_PUBLICATION_RETENTION_OUTRUNS_INBOX");
        }
    }

    int sweepRetention(UUID tenantId, UUID userId, Instant now, Duration publicationRetention) {
        validateRetentionPolicy(publicationRetention, INBOX_RETENTION, REPLAY_WINDOW);
        return db.inTenant(tenantId, userId, jdbc -> {
            Instant cutoff = now.minus(publicationRetention);
            int completed = jdbc.update(
                    "DELETE FROM spike.outbox_delivery WHERE tenant_id = ? AND status = 'COMPLETED' "
                            + "AND completed_at < ?",
                    tenantId,
                    Timestamp.from(cutoff));
            jdbc.update(
                    "DELETE FROM spike.outbox_event e WHERE e.tenant_id = ? AND e.created_at < ? "
                            + "AND NOT EXISTS (SELECT 1 FROM spike.outbox_delivery d "
                            + "WHERE d.tenant_id = e.tenant_id AND d.event_id = e.event_id)",
                    tenantId,
                    Timestamp.from(cutoff));
            return completed;
        });
    }

    private static void lockSchedule(JdbcTemplate jdbc, UUID tenantId) {
        jdbc.query("SELECT 1 FROM spike.work_schedule WHERE tenant_id = ? FOR UPDATE", (rs, n) -> 1, tenantId);
    }

    private static void upsertSchedule(JdbcTemplate jdbc, UUID tenantId, Instant dueAt) {
        jdbc.update(
                "INSERT INTO spike.work_schedule (tenant_id, next_due_at) VALUES (?, ?) "
                        + "ON CONFLICT (tenant_id) DO UPDATE SET "
                        + "next_due_at = LEAST(spike.work_schedule.next_due_at, EXCLUDED.next_due_at)",
                tenantId,
                Timestamp.from(dueAt));
    }

    private static void refreshSchedule(JdbcTemplate jdbc, UUID tenantId, Instant now) {
        jdbc.update(
                """
                UPDATE spike.work_schedule s SET next_due_at = COALESCE((
                    SELECT MIN(CASE WHEN d.status = 'PENDING' THEN d.next_attempt_at ELSE d.lease_expires_at END)
                    FROM spike.outbox_delivery d
                    JOIN spike.outbox_event e ON e.tenant_id = d.tenant_id AND e.event_id = d.event_id
                    WHERE d.tenant_id = s.tenant_id
                      AND d.status IN ('PENDING', 'LEASED')
                      AND d.attempt_count < ? * (d.replay_count + 1)
                      AND NOT EXISTS (
                        SELECT 1
                        FROM spike.outbox_delivery p
                        JOIN spike.outbox_event pe ON pe.tenant_id = p.tenant_id AND pe.event_id = p.event_id
                        WHERE p.tenant_id = d.tenant_id
                          AND p.consumer = d.consumer
                          AND pe.aggregate_type = e.aggregate_type
                          AND pe.aggregate_id = e.aggregate_id
                          AND pe.aggregate_sequence < e.aggregate_sequence
                          AND p.status <> 'COMPLETED')
                ), 'infinity'::timestamptz) WHERE s.tenant_id = ?
                """,
                MAX_ATTEMPTS,
                tenantId);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
