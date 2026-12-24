package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.runtime.application.OutboxHandler;
import com.authoritypro.platform.runtime.application.RuntimeScheduler;
import com.authoritypro.platform.runtime.domain.ClaimedOutboxDelivery;
import com.authoritypro.platform.runtime.domain.InboxOutcome;
import com.authoritypro.platform.runtime.domain.OutboxConsumerException;
import com.authoritypro.platform.runtime.domain.OutboxConsumerRegistry;
import com.authoritypro.platform.runtime.domain.OutboxContext;
import com.authoritypro.platform.runtime.domain.OutboxDeliveryState;
import com.authoritypro.platform.runtime.domain.OutboxDeliveryStatus;
import com.authoritypro.platform.runtime.domain.OutboxErrorCode;
import com.authoritypro.platform.runtime.domain.OutboxPolicy;
import com.authoritypro.platform.runtime.domain.OutboxRejectedException;
import com.authoritypro.platform.runtime.domain.OutboxRules;
import com.authoritypro.platform.runtime.domain.SchedulerPolicy;
import com.authoritypro.platform.runtime.domain.WorkerIdentity;
import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Per-tenant polling dispatcher with stream ordering, lease fencing, parking, replay and retention. */
public final class JdbcOutboxDispatcher {
    private static final int TENANT_SCAN_LIMIT = 20;
    private static final String CLAIM_HEAD =
            """
            SELECT d.event_id, d.attempt_count, d.replay_count, d.status
            FROM runtime.outbox_delivery d
            JOIN runtime.outbox_event e ON e.tenant_id = d.tenant_id AND e.event_id = d.event_id
            WHERE d.tenant_id = ?
              AND d.consumer = ?
              AND ((d.status = 'PENDING' AND d.next_attempt_at <= ? AND d.attempt_count < ? * (d.replay_count + 1))
                OR (d.status = 'LEASED' AND d.lease_expires_at <= ?))
              AND NOT EXISTS (
                SELECT 1
                FROM runtime.outbox_delivery p
                JOIN runtime.outbox_event pe ON pe.tenant_id = p.tenant_id AND pe.event_id = p.event_id
                WHERE p.tenant_id = d.tenant_id
                  AND p.consumer = d.consumer
                  AND pe.aggregate_type = e.aggregate_type
                  AND pe.aggregate_id = e.aggregate_id
                  AND pe.aggregate_sequence < e.aggregate_sequence
                  AND p.status <> 'COMPLETED')
            ORDER BY e.occurred_at, e.aggregate_sequence, e.event_id
            LIMIT 1
            FOR UPDATE OF d SKIP LOCKED
            """;
    private static final String PARK_EXHAUSTED_LEASE =
            """
            UPDATE runtime.outbox_delivery
            SET status = 'PARKED', parked_at = ?, last_error_code = COALESCE(last_error_code, 'LEASE_EXHAUSTED'),
                lease_owner = NULL, lease_token = NULL, lease_expires_at = NULL, lease_claimed_at = NULL
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED'
            """;
    private static final String LEASE_DELIVERY =
            """
            UPDATE runtime.outbox_delivery
            SET status = 'LEASED', lease_owner = ?, lease_token = ?, lease_expires_at = ?, lease_claimed_at = ?,
                attempt_count = ?
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status IN ('PENDING', 'LEASED')
            """;
    private static final String READ_EVENT =
            """
            SELECT producer, aggregate_type, aggregate_id, aggregate_sequence, event_type, event_version,
                payload, occurred_at, correlation_id, causation_id
            FROM runtime.outbox_event
            WHERE tenant_id = ? AND event_id = ?
            """;
    private static final String LOCK_SCHEDULE = "SELECT 1 FROM runtime.work_schedule WHERE tenant_id = ? FOR UPDATE";
    private static final String COMPLETE_DELIVERY =
            """
            UPDATE runtime.outbox_delivery
            SET status = 'COMPLETED', completed_at = ?, lease_owner = NULL, lease_token = NULL,
                lease_expires_at = NULL, lease_claimed_at = NULL
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED' AND lease_token = ?
            """;
    private static final String PARK_DELIVERY =
            """
            UPDATE runtime.outbox_delivery
            SET status = 'PARKED', parked_at = ?, last_error_code = ?, lease_owner = NULL, lease_token = NULL,
                lease_expires_at = NULL, lease_claimed_at = NULL
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED' AND lease_token = ?
            """;
    private static final String RELEASE_FOR_RETRY =
            """
            UPDATE runtime.outbox_delivery
            SET status = 'PENDING', next_attempt_at = ?, last_error_code = ?, lease_owner = NULL,
                lease_token = NULL, lease_expires_at = NULL, lease_claimed_at = NULL
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED' AND lease_token = ?
            """;
    private static final String RENEW_LEASE =
            """
            UPDATE runtime.outbox_delivery SET lease_expires_at = ?
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'LEASED'
              AND lease_token = ? AND lease_expires_at > ?
            """;
    private static final String READ_STATE =
            """
            SELECT status, attempt_count, replay_count, next_attempt_at, lease_token, lease_owner,
                lease_expires_at, parked_at, completed_at, last_error_code
            FROM runtime.outbox_delivery
            WHERE tenant_id = ? AND consumer = ? AND event_id = ?
            """;
    private static final String REQUIRE_MEMBERSHIP =
            """
            SELECT count(*) FROM tenancy.memberships
            WHERE user_id = ? AND tenant_id = ? AND active AND disabled_at IS NULL
            """;
    private static final String INSERT_REPLAY_AUDIT =
            """
            INSERT INTO runtime.replay_audit (tenant_id, consumer, event_id, actor_id, prior_attempt_count,
                prior_replay_count, replayed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String REPLAY_DELIVERY =
            """
            UPDATE runtime.outbox_delivery
            SET status = 'PENDING', replay_count = replay_count + 1, next_attempt_at = ?, parked_at = NULL,
                last_error_code = NULL
            WHERE tenant_id = ? AND consumer = ? AND event_id = ? AND status = 'PARKED' AND replay_count = ?
            """;
    private static final String DELETE_COMPLETED =
            """
            DELETE FROM runtime.outbox_delivery
            WHERE tenant_id = ? AND status = 'COMPLETED' AND completed_at < ?
            """;
    private static final String DELETE_ORPHAN_EVENTS =
            """
            DELETE FROM runtime.outbox_event e
            WHERE e.tenant_id = ? AND e.created_at < ?
              AND NOT EXISTS (SELECT 1 FROM runtime.outbox_delivery d
                  WHERE d.tenant_id = e.tenant_id AND d.event_id = e.event_id)
            """;
    private static final String SNAPSHOT_CONSUMER_METRICS =
            """
            SELECT d.consumer,
                count(*) FILTER (WHERE d.status IN ('PENDING', 'LEASED')) AS pending_count,
                count(*) FILTER (WHERE d.status = 'PARKED') AS parked_count,
                COALESCE(MAX(CASE WHEN d.status IN ('PENDING', 'LEASED') THEN GREATEST(0,
                    FLOOR(EXTRACT(EPOCH FROM (?::timestamptz - CASE WHEN d.status = 'LEASED'
                        THEN COALESCE(d.lease_claimed_at, d.lease_expires_at)
                        ELSE d.next_attempt_at END)))) END), 0) AS oldest_pending_age_seconds,
                COALESCE(MAX(CASE WHEN d.status IN ('PENDING', 'LEASED') THEN GREATEST(0,
                    FLOOR(EXTRACT(EPOCH FROM (?::timestamptz - e.occurred_at)))) END), 0) AS lag_seconds,
                count(DISTINCT CASE WHEN d.status IN ('PENDING', 'LEASED') AND EXISTS (
                    SELECT 1
                    FROM runtime.outbox_delivery p
                    JOIN runtime.outbox_event pe ON pe.tenant_id = p.tenant_id AND pe.event_id = p.event_id
                    WHERE p.tenant_id = d.tenant_id
                      AND p.consumer = d.consumer
                      AND pe.aggregate_type = e.aggregate_type
                      AND pe.aggregate_id = e.aggregate_id
                      AND pe.aggregate_sequence < e.aggregate_sequence
                      AND p.status <> 'COMPLETED')
                    THEN e.aggregate_type || ':' || e.aggregate_id END) AS blocked_streams
            FROM runtime.outbox_delivery d
            JOIN runtime.outbox_event e ON e.tenant_id = d.tenant_id AND e.event_id = d.event_id
            WHERE d.tenant_id = ? AND d.status IN ('PENDING', 'LEASED', 'PARKED')
            GROUP BY d.consumer
            ORDER BY d.consumer
            """;

    private final OutboxTransactions transactions;
    private final OutboxConsumerRegistry registry;
    private final OutboxPolicy policy;
    private final RuntimeScheduler scheduler = new JdbcRuntimeScheduler();
    private final RuntimeMetrics metrics;
    private final SchedulerPolicy schedulerPolicy;
    private final JdbcConsumerInbox inbox;

    public JdbcOutboxDispatcher(DataSource dataSource, OutboxConsumerRegistry registry, OutboxPolicy policy) {
        this(dataSource, registry, policy, RuntimeMetrics.noop(), SchedulerPolicy.PRODUCTION);
    }

    public JdbcOutboxDispatcher(
            DataSource dataSource,
            OutboxConsumerRegistry registry,
            OutboxPolicy policy,
            RuntimeMetrics metrics,
            SchedulerPolicy schedulerPolicy) {
        if (dataSource == null || registry == null || policy == null || schedulerPolicy == null) {
            throw OutboxRules.invalid();
        }
        this.transactions = new OutboxTransactions(dataSource);
        this.registry = registry;
        this.policy = policy;
        this.metrics = metrics == null ? RuntimeMetrics.noop() : metrics;
        this.schedulerPolicy = schedulerPolicy;
        this.inbox = new JdbcConsumerInbox(this.metrics);
    }

    public record DispatchResult(ClaimedOutboxDelivery delivery, InboxOutcome inboxOutcome, boolean acknowledged) {}

    public Optional<ClaimedOutboxDelivery> claimNext(
            String workerId, String consumer, Instant now, Duration leaseDuration) {
        WorkerIdentity identity = WorkerIdentity.scheduler(workerId);
        OutboxRules.requireContractToken(consumer, 96);
        OutboxRules.requireInstant(now);
        requireLease(leaseDuration);
        if (!registry.containsConsumer(consumer)) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_CONSUMER_UNREGISTERED);
        }
        List<UUID> candidates =
                transactions.schedulerMetadata(connection -> scheduler.dueTenants(connection, now, TENANT_SCAN_LIMIT));
        if (candidates.size() >= TENANT_SCAN_LIMIT) {
            metrics.dispatcherSaturation();
        }
        for (UUID tenantId : candidates) {
            Optional<ClaimedOutboxDelivery> claimed = transactions.inTenant(
                    tenantId,
                    identity.actorId(),
                    connection ->
                            claimForTenant(connection, tenantId, identity.workerId(), consumer, now, leaseDuration));
            if (claimed.isPresent()) {
                refreshMetricsQuietly(tenantId, identity.actorId(), now);
                return claimed;
            }
        }
        return Optional.empty();
    }

    public Optional<DispatchResult> dispatchNext(
            String workerId, String consumer, Instant now, OutboxHandler handler, double jitterFraction) {
        if (handler == null || !validJitter(jitterFraction)) throw OutboxRules.invalid();
        Optional<ClaimedOutboxDelivery> claimed = claimNext(workerId, consumer, now, policy.defaultLease());
        if (claimed.isEmpty()) return Optional.empty();
        ClaimedOutboxDelivery delivery = claimed.get();
        UUID schedulerActor = WorkerIdentity.scheduler(workerId).actorId();
        try {
            registry.validateDelivery(delivery);
        } catch (OutboxRejectedException failure) {
            if (failure.code() == OutboxErrorCode.OUTBOX_CONSUMER_CONTRACT_VIOLATION) {
                boolean acknowledged = retry(delivery, "CONTRACT_VIOLATION", true, now, jitterFraction);
                return Optional.of(new DispatchResult(delivery, null, acknowledged));
            }
            throw failure;
        }
        InboxOutcome outcome;
        try {
            outcome = transactions.inTenant(
                    delivery.tenantId(),
                    schedulerActor,
                    connection -> inbox.consume(
                            connection,
                            delivery.tenantId(),
                            delivery.consumer(),
                            delivery.eventId(),
                            now,
                            effectsConnection -> handler.handle(delivery, effectsConnection)));
        } catch (OutboxConsumerException failure) {
            boolean acknowledged = retry(delivery, failure.errorCode(), true, now, jitterFraction);
            return Optional.of(new DispatchResult(delivery, null, acknowledged));
        } catch (RuntimeException failure) {
            boolean acknowledged = retry(delivery, "HANDLER_TRANSIENT", false, now, jitterFraction);
            return Optional.of(new DispatchResult(delivery, null, acknowledged));
        }
        boolean acknowledged = complete(delivery, now);
        return Optional.of(new DispatchResult(delivery, outcome, acknowledged));
    }

    public boolean complete(ClaimedOutboxDelivery delivery, Instant now) {
        requireDeliveryAndNow(delivery, now);
        boolean acknowledged =
                transactions.inTenant(delivery.tenantId(), OutboxContext.SCHEDULER_ACTOR_ID, connection -> {
                    lockSchedule(connection, delivery.tenantId());
                    int updated;
                    try (PreparedStatement statement = connection.prepareStatement(COMPLETE_DELIVERY)) {
                        statement.setTimestamp(1, Timestamp.from(now));
                        statement.setObject(2, delivery.tenantId());
                        statement.setString(3, delivery.consumer());
                        statement.setObject(4, delivery.eventId());
                        statement.setObject(5, delivery.leaseToken());
                        updated = statement.executeUpdate();
                    }
                    scheduler.refresh(connection, delivery.tenantId(), policy);
                    return updated == 1;
                });
        if (!acknowledged) metrics.staleCompletionRejected(delivery.consumer());
        refreshMetricsQuietly(delivery.tenantId(), OutboxContext.SCHEDULER_ACTOR_ID, now);
        return acknowledged;
    }

    public boolean renew(ClaimedOutboxDelivery delivery, Instant now, Duration leaseDuration) {
        requireDeliveryAndNow(delivery, now);
        requireLease(leaseDuration);
        boolean renewed = transactions.inTenant(delivery.tenantId(), OutboxContext.SCHEDULER_ACTOR_ID, connection -> {
            lockSchedule(connection, delivery.tenantId());
            int updated;
            try (PreparedStatement statement = connection.prepareStatement(RENEW_LEASE)) {
                statement.setTimestamp(1, Timestamp.from(now.plus(leaseDuration)));
                statement.setObject(2, delivery.tenantId());
                statement.setString(3, delivery.consumer());
                statement.setObject(4, delivery.eventId());
                statement.setObject(5, delivery.leaseToken());
                statement.setTimestamp(6, Timestamp.from(now));
                updated = statement.executeUpdate();
            }
            scheduler.refresh(connection, delivery.tenantId(), policy);
            return updated == 1;
        });
        if (!renewed) metrics.staleCompletionRejected(delivery.consumer());
        return renewed;
    }

    public boolean retry(
            ClaimedOutboxDelivery delivery,
            String errorCode,
            boolean deterministic,
            Instant now,
            double jitterFraction) {
        requireDeliveryAndNow(delivery, now);
        OutboxRules.requireErrorCode(errorCode);
        if (!validJitter(jitterFraction)) throw OutboxRules.invalid();
        boolean acknowledged =
                transactions.inTenant(delivery.tenantId(), OutboxContext.SCHEDULER_ACTOR_ID, connection -> {
                    lockSchedule(connection, delivery.tenantId());
                    OutboxDeliveryState state =
                            readState(connection, delivery.tenantId(), delivery.consumer(), delivery.eventId());
                    if (state == null
                            || state.status() != OutboxDeliveryStatus.LEASED
                            || !delivery.leaseToken().equals(state.leaseToken())) {
                        return false;
                    }
                    boolean exhausted = state.attemptCount() >= policy.attemptBudget(state.replayCount());
                    if (deterministic || exhausted) {
                        int parked;
                        try (PreparedStatement statement = connection.prepareStatement(PARK_DELIVERY)) {
                            statement.setTimestamp(1, Timestamp.from(now));
                            statement.setString(2, errorCode);
                            statement.setObject(3, delivery.tenantId());
                            statement.setString(4, delivery.consumer());
                            statement.setObject(5, delivery.eventId());
                            statement.setObject(6, delivery.leaseToken());
                            parked = statement.executeUpdate();
                        }
                        scheduler.refresh(connection, delivery.tenantId(), policy);
                        return parked == 1;
                    }
                    Instant next = now.plusMillis(policy.backoffMillis(state.attemptCount(), jitterFraction));
                    int updated;
                    try (PreparedStatement statement = connection.prepareStatement(RELEASE_FOR_RETRY)) {
                        statement.setTimestamp(1, Timestamp.from(next));
                        statement.setString(2, errorCode);
                        statement.setObject(3, delivery.tenantId());
                        statement.setString(4, delivery.consumer());
                        statement.setObject(5, delivery.eventId());
                        statement.setObject(6, delivery.leaseToken());
                        updated = statement.executeUpdate();
                    }
                    scheduler.refresh(connection, delivery.tenantId(), policy);
                    return updated == 1;
                });
        if (!acknowledged) metrics.staleCompletionRejected(delivery.consumer());
        refreshMetricsQuietly(delivery.tenantId(), OutboxContext.SCHEDULER_ACTOR_ID, now);
        return acknowledged;
    }

    public boolean replay(UUID tenantId, UUID actorId, String consumer, UUID eventId, Instant now) {
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireUuid(actorId);
        OutboxRules.requireContractToken(consumer, 96);
        OutboxRules.requireUuid(eventId);
        OutboxRules.requireInstant(now);
        boolean replayed = transactions.inTenant(tenantId, actorId, connection -> {
            requireActiveMembership(connection, tenantId, actorId);
            lockSchedule(connection, tenantId);
            OutboxDeliveryState state = readState(connection, tenantId, consumer, eventId);
            if (state == null || state.status() != OutboxDeliveryStatus.PARKED) return false;
            try (PreparedStatement statement = connection.prepareStatement(INSERT_REPLAY_AUDIT)) {
                statement.setObject(1, tenantId);
                statement.setString(2, consumer);
                statement.setObject(3, eventId);
                statement.setObject(4, actorId);
                statement.setInt(5, state.attemptCount());
                statement.setInt(6, state.replayCount());
                statement.setTimestamp(7, Timestamp.from(now));
                if (statement.executeUpdate() != 1) throw new SQLException("Missing replay audit insert result");
            }
            int updated;
            try (PreparedStatement statement = connection.prepareStatement(REPLAY_DELIVERY)) {
                statement.setTimestamp(1, Timestamp.from(now));
                statement.setObject(2, tenantId);
                statement.setString(3, consumer);
                statement.setObject(4, eventId);
                statement.setInt(5, state.replayCount());
                updated = statement.executeUpdate();
            }
            if (updated != 1) return false;
            scheduler.register(connection, tenantId, now);
            scheduler.refresh(connection, tenantId, policy);
            return true;
        });
        refreshMetricsQuietly(tenantId, actorId, now);
        return replayed;
    }

    public int sweepRetention(UUID tenantId, UUID actorId, Instant now) {
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireUuid(actorId);
        OutboxRules.requireInstant(now);
        OutboxPolicy.validateRetentionWindows(
                policy.publicationRetention(), policy.inboxRetention(), policy.replayWindow());
        Instant cutoff = now.minus(policy.publicationRetention());
        int removed = transactions.inTenant(tenantId, actorId, connection -> {
            int completed;
            try (PreparedStatement statement = connection.prepareStatement(DELETE_COMPLETED)) {
                statement.setObject(1, tenantId);
                statement.setTimestamp(2, Timestamp.from(cutoff));
                completed = statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(DELETE_ORPHAN_EVENTS)) {
                statement.setObject(1, tenantId);
                statement.setTimestamp(2, Timestamp.from(cutoff));
                statement.executeUpdate();
            }
            return completed;
        });
        refreshMetricsQuietly(tenantId, actorId, now);
        return removed;
    }

    public OutboxDeliveryState readState(UUID tenantId, UUID actorId, String consumer, UUID eventId) {
        OutboxRules.requireUuid(tenantId);
        OutboxRules.requireUuid(actorId);
        OutboxRules.requireContractToken(consumer, 96);
        OutboxRules.requireUuid(eventId);
        return transactions.inTenant(
                tenantId, actorId, connection -> readState(connection, tenantId, consumer, eventId));
    }

    private Optional<ClaimedOutboxDelivery> claimForTenant(
            Connection connection, UUID tenantId, String workerId, String consumer, Instant now, Duration leaseDuration)
            throws SQLException {
        Optional<Instant> scheduleDue = scheduler.lockDue(connection, tenantId, now);
        if (scheduleDue.isEmpty()) return Optional.empty();
        if (schedulerPolicy.misfired(scheduleDue.get(), now)) {
            metrics.schedulerMisfire();
        }
        UUID eventId;
        int attemptCount;
        int replayCount;
        try (PreparedStatement head = connection.prepareStatement(CLAIM_HEAD)) {
            head.setObject(1, tenantId);
            head.setString(2, consumer);
            head.setTimestamp(3, Timestamp.from(now));
            head.setInt(4, policy.maxAttempts());
            head.setTimestamp(5, Timestamp.from(now));
            try (ResultSet row = head.executeQuery()) {
                if (!row.next()) {
                    scheduler.refresh(connection, tenantId, policy);
                    return Optional.empty();
                }
                eventId = row.getObject(1, UUID.class);
                int priorAttempts = row.getInt(2);
                replayCount = row.getInt(3);
                String status = row.getString(4);
                if ("LEASED".equals(status)) {
                    metrics.leaseReclaimed(consumer);
                    if (priorAttempts >= policy.attemptBudget(replayCount)) {
                        try (PreparedStatement park = connection.prepareStatement(PARK_EXHAUSTED_LEASE)) {
                            park.setTimestamp(1, Timestamp.from(now));
                            park.setObject(2, tenantId);
                            park.setString(3, consumer);
                            park.setObject(4, eventId);
                            if (park.executeUpdate() != 1) {
                                throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_CLAIM_FAILED);
                            }
                        }
                        scheduler.refresh(connection, tenantId, policy);
                        return Optional.empty();
                    }
                }
                attemptCount = priorAttempts + 1;
            }
        }
        UUID leaseToken = UUID.randomUUID();
        try (PreparedStatement lease = connection.prepareStatement(LEASE_DELIVERY)) {
            lease.setString(1, workerId);
            lease.setObject(2, leaseToken);
            lease.setTimestamp(3, Timestamp.from(now.plus(leaseDuration)));
            lease.setTimestamp(4, Timestamp.from(now));
            lease.setInt(5, attemptCount);
            lease.setObject(6, tenantId);
            lease.setString(7, consumer);
            lease.setObject(8, eventId);
            if (lease.executeUpdate() != 1) {
                throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_CLAIM_FAILED);
            }
        }
        ClaimedOutboxDelivery delivery;
        try (PreparedStatement event = connection.prepareStatement(READ_EVENT)) {
            event.setObject(1, tenantId);
            event.setObject(2, eventId);
            try (ResultSet row = event.executeQuery()) {
                if (!row.next()) throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_CLAIM_FAILED);
                delivery = new ClaimedOutboxDelivery(
                        tenantId,
                        consumer,
                        eventId,
                        row.getString("producer"),
                        row.getString("aggregate_type"),
                        row.getString("aggregate_id"),
                        row.getLong("aggregate_sequence"),
                        row.getString("event_type"),
                        row.getInt("event_version"),
                        row.getString("payload"),
                        row.getTimestamp("occurred_at").toInstant(),
                        row.getObject("correlation_id", UUID.class),
                        row.getObject("causation_id", UUID.class),
                        leaseToken,
                        attemptCount,
                        replayCount);
            }
        }
        scheduler.refresh(connection, tenantId, policy);
        metrics.attemptClaimed(consumer);
        return Optional.of(delivery);
    }

    private void refreshMetricsQuietly(UUID tenantId, UUID actorId, Instant now) {
        if (!metrics.enabled()) return;
        try {
            List<RuntimeMetrics.TenantMetrics> snapshot = transactions.inTenant(
                    tenantId, actorId, connection -> readTenantMetrics(connection, tenantId, now));
            metrics.recordTenantSnapshot(tenantId, snapshot);
        } catch (RuntimeException ignored) {
            // Observability refresh must never alter dispatch outcomes.
        }
    }

    private static List<RuntimeMetrics.TenantMetrics> readTenantMetrics(
            Connection connection, UUID tenantId, Instant now) throws SQLException {
        List<RuntimeMetrics.TenantMetrics> snapshot = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SNAPSHOT_CONSUMER_METRICS)) {
            statement.setTimestamp(1, Timestamp.from(now));
            statement.setTimestamp(2, Timestamp.from(now));
            statement.setObject(3, tenantId);
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    snapshot.add(new RuntimeMetrics.TenantMetrics(
                            row.getString(1),
                            row.getLong(2),
                            row.getLong(3),
                            row.getLong(4),
                            row.getLong(5),
                            row.getLong(6)));
                }
            }
        }
        return snapshot;
    }

    private static void lockSchedule(Connection connection, UUID tenantId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_SCHEDULE)) {
            statement.setObject(1, tenantId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    // The row lock is held until the short transaction ends.
                }
            }
        }
    }

    private static void requireActiveMembership(Connection connection, UUID tenantId, UUID actorId)
            throws SQLException {
        long count;
        try (PreparedStatement statement = connection.prepareStatement(REQUIRE_MEMBERSHIP)) {
            statement.setObject(1, actorId);
            statement.setObject(2, tenantId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) count = 0;
                else count = row.getLong(1);
            }
        }
        if (count != 1) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_REPLAY_UNAUTHORIZED);
        }
    }

    private static OutboxDeliveryState readState(Connection connection, UUID tenantId, String consumer, UUID eventId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(READ_STATE)) {
            statement.setObject(1, tenantId);
            statement.setString(2, consumer);
            statement.setObject(3, eventId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return null;
                return new OutboxDeliveryState(
                        OutboxDeliveryStatus.valueOf(row.getString(1)),
                        row.getInt(2),
                        row.getInt(3),
                        instant(row, 4),
                        row.getObject(5, UUID.class),
                        row.getString(6),
                        instant(row, 7),
                        instant(row, 8),
                        instant(row, 9),
                        row.getString(10));
            }
        }
    }

    private static Instant instant(ResultSet row, int column) throws SQLException {
        Timestamp value = row.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static void requireDeliveryAndNow(ClaimedOutboxDelivery delivery, Instant now) {
        if (delivery == null) throw OutboxRules.invalid();
        OutboxRules.requireInstant(now);
    }

    private static void requireLease(Duration leaseDuration) {
        if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative()) {
            throw OutboxRules.invalid();
        }
    }

    private static boolean validJitter(double jitterFraction) {
        return !Double.isNaN(jitterFraction) && jitterFraction >= 0 && jitterFraction < 1;
    }
}
