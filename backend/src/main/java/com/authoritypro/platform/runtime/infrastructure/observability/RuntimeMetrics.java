package com.authoritypro.platform.runtime.infrastructure.observability;

import com.authoritypro.platform.runtime.domain.CommandIdempotencyRules;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Tenant-safe runtime metrics. Only bounded contract/consumer labels are used; tenant identifiers
 * stay internal to aggregation and never become metric labels or payload logs.
 */
public final class RuntimeMetrics {
    private static final Pattern LABEL = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:@-]*");
    private static final String SENTINEL = CommandIdempotencyRules.SENTINEL_LABEL;

    private final MeterRegistry registry;
    private final boolean enabled;
    private final Map<UUID, Map<String, TenantMetrics>> tenants = new LinkedHashMap<>();
    private final Map<String, ConsumerGaugeState> consumerGauges = new LinkedHashMap<>();

    public RuntimeMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.enabled = registry != null;
        if (enabled) {
            initialize();
        }
    }

    public static RuntimeMetrics noop() {
        return new RuntimeMetrics(null);
    }

    public boolean enabled() {
        return enabled;
    }

    public void attemptClaimed(String consumer) {
        if (!enabled) return;
        consumerCounter("authority.runtime.outbox.attempts", consumer).increment();
    }

    public void leaseReclaimed(String consumer) {
        if (!enabled) return;
        consumerCounter("authority.runtime.outbox.lease.reclaims", consumer).increment();
    }

    public void staleCompletionRejected(String consumer) {
        if (!enabled) return;
        consumerCounter("authority.runtime.outbox.stale.completions", consumer).increment();
    }

    public void inboxDuplicate(String consumer) {
        if (!enabled) return;
        consumerCounter("authority.runtime.inbox.duplicates", consumer).increment();
    }

    public void idempotencyConflict(String commandContract) {
        if (!enabled) return;
        Counter.builder("authority.runtime.idempotency.conflicts")
                .tag("contract", label(commandContract, 128))
                .register(registry)
                .increment();
    }

    public void schedulerMisfire() {
        if (!enabled) return;
        plainCounter("authority.runtime.scheduler.misfires").increment();
    }

    public void dispatcherSaturation() {
        if (!enabled) return;
        plainCounter("authority.runtime.outbox.dispatcher.saturation").increment();
    }

    public void workflowFailed() {
        if (!enabled) return;
        plainCounter("authority.runtime.workflow.failures").increment();
    }

    public void workflowResumed() {
        if (!enabled) return;
        plainCounter("authority.runtime.workflow.resumes").increment();
    }

    public synchronized void recordTenantSnapshot(UUID tenantId, List<TenantMetrics> snapshot) {
        if (!enabled || tenantId == null || snapshot == null) return;
        Map<String, TenantMetrics> byConsumer = new LinkedHashMap<>();
        for (TenantMetrics item : snapshot) {
            if (item == null) continue;
            String consumer = label(item.consumer(), 96);
            byConsumer.put(consumer, item);
            ensureConsumer(consumer);
        }
        tenants.put(tenantId, byConsumer);
        recompute();
    }

    private void initialize() {
        consumerCounter("authority.runtime.outbox.attempts", SENTINEL);
        consumerCounter("authority.runtime.outbox.lease.reclaims", SENTINEL);
        consumerCounter("authority.runtime.outbox.stale.completions", SENTINEL);
        consumerCounter("authority.runtime.inbox.duplicates", SENTINEL);
        Counter.builder("authority.runtime.idempotency.conflicts")
                .tag("contract", SENTINEL)
                .register(registry);
        plainCounter("authority.runtime.scheduler.misfires");
        plainCounter("authority.runtime.outbox.dispatcher.saturation");
        plainCounter("authority.runtime.workflow.failures");
        plainCounter("authority.runtime.workflow.resumes");
        AtomicLong zero = new AtomicLong();
        Gauge.builder("authority.runtime.outbox.pending.deliveries", zero, AtomicLong::doubleValue)
                .tag("consumer", SENTINEL)
                .register(registry);
        Gauge.builder("authority.runtime.outbox.parked.deliveries", new AtomicLong(), AtomicLong::doubleValue)
                .tag("consumer", SENTINEL)
                .register(registry);
        Gauge.builder("authority.runtime.outbox.oldest.pending.age.seconds", new AtomicLong(), AtomicLong::doubleValue)
                .tag("consumer", SENTINEL)
                .register(registry);
        Gauge.builder("authority.runtime.outbox.consumer.lag.seconds", new AtomicLong(), AtomicLong::doubleValue)
                .tag("consumer", SENTINEL)
                .register(registry);
        Gauge.builder("authority.runtime.outbox.blocked.streams", new AtomicLong(), AtomicLong::doubleValue)
                .tag("consumer", SENTINEL)
                .register(registry);
    }

    private Counter consumerCounter(String name, String consumer) {
        return Counter.builder(name).tag("consumer", label(consumer, 96)).register(registry);
    }

    private Counter plainCounter(String name) {
        return Counter.builder(name).register(registry);
    }

    private void ensureConsumer(String consumer) {
        if (consumerGauges.containsKey(consumer)) return;
        ConsumerGaugeState state = new ConsumerGaugeState();
        consumerGauges.put(consumer, state);
        registerGauge("authority.runtime.outbox.pending.deliveries", consumer, state.pending);
        registerGauge("authority.runtime.outbox.parked.deliveries", consumer, state.parked);
        registerGauge("authority.runtime.outbox.oldest.pending.age.seconds", consumer, state.oldestPendingAge);
        registerGauge("authority.runtime.outbox.consumer.lag.seconds", consumer, state.lag);
        registerGauge("authority.runtime.outbox.blocked.streams", consumer, state.blockedStreams);
    }

    private void registerGauge(String name, String consumer, AtomicLong value) {
        Gauge.builder(name, value, AtomicLong::doubleValue)
                .tag("consumer", consumer)
                .register(registry);
    }

    private void recompute() {
        for (Map.Entry<String, ConsumerGaugeState> entry : consumerGauges.entrySet()) {
            long pending = 0;
            long parked = 0;
            long oldestPendingAge = 0;
            long lag = 0;
            long blockedStreams = 0;
            for (Map<String, TenantMetrics> perTenant : tenants.values()) {
                TenantMetrics metrics = perTenant.get(entry.getKey());
                if (metrics == null) continue;
                pending += metrics.pendingCount();
                parked += metrics.parkedCount();
                oldestPendingAge = Math.max(oldestPendingAge, metrics.oldestPendingAgeSeconds());
                lag = Math.max(lag, metrics.lagSeconds());
                blockedStreams += metrics.blockedStreams();
            }
            ConsumerGaugeState state = entry.getValue();
            state.pending.set(pending);
            state.parked.set(parked);
            state.oldestPendingAge.set(oldestPendingAge);
            state.lag.set(lag);
            state.blockedStreams.set(blockedStreams);
        }
    }

    private static String label(String value, int maxLength) {
        if (value == null || value.isEmpty() || value.length() > maxLength) {
            return SENTINEL;
        }
        return LABEL.matcher(value).matches() ? value : SENTINEL;
    }

    public record TenantMetrics(
            String consumer,
            long pendingCount,
            long parkedCount,
            long oldestPendingAgeSeconds,
            long lagSeconds,
            long blockedStreams) {
        public TenantMetrics {
            if (consumer == null
                    || consumer.isBlank()
                    || pendingCount < 0
                    || parkedCount < 0
                    || oldestPendingAgeSeconds < 0
                    || lagSeconds < 0
                    || blockedStreams < 0) {
                throw new IllegalArgumentException("RUNTIME_METRICS_INVALID");
            }
        }
    }

    private static final class ConsumerGaugeState {
        private final AtomicLong pending = new AtomicLong();
        private final AtomicLong parked = new AtomicLong();
        private final AtomicLong oldestPendingAge = new AtomicLong();
        private final AtomicLong lag = new AtomicLong();
        private final AtomicLong blockedStreams = new AtomicLong();
    }
}
