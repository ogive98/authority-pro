package com.authoritypro.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.infrastructure.observability.RuntimeMetrics;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RuntimeMetricsTest {
    private static final UUID TENANT_ONE = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID TENANT_TWO = UUID.fromString("10000000-0000-4000-8000-000000000002");

    @Test
    void startupRegistersEveryRuntimeMetricFamilyWithoutTenantLabels() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RuntimeMetrics metrics = new RuntimeMetrics(registry);
        assertTrue(metrics.enabled());

        for (String name : List.of(
                "authority.runtime.outbox.attempts",
                "authority.runtime.outbox.lease.reclaims",
                "authority.runtime.outbox.stale.completions",
                "authority.runtime.inbox.duplicates",
                "authority.runtime.scheduler.misfires",
                "authority.runtime.outbox.dispatcher.saturation",
                "authority.runtime.workflow.failures",
                "authority.runtime.workflow.resumes")) {
            assertNotNull(registry.find(name).counter(), name);
        }
        assertNotNull(registry.find("authority.runtime.idempotency.conflicts")
                .tag("contract", "none")
                .counter());
        for (String name : List.of(
                "authority.runtime.outbox.pending.deliveries",
                "authority.runtime.outbox.parked.deliveries",
                "authority.runtime.outbox.oldest.pending.age.seconds",
                "authority.runtime.outbox.consumer.lag.seconds",
                "authority.runtime.outbox.blocked.streams")) {
            Gauge gauge = registry.find(name).tag("consumer", "none").gauge();
            assertNotNull(gauge, name);
            assertEquals(0.0, gauge.value());
        }
        assertTrue(registry.getMeters().stream()
                .flatMap(meter -> meter.getId().getTags().stream())
                .noneMatch(tag -> tag.getKey().contains("tenant")));
    }

    @Test
    void countersUseBoundedLabelsAndAggregateTenantSnapshots() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RuntimeMetrics metrics = new RuntimeMetrics(registry);

        metrics.attemptClaimed("projection");
        metrics.attemptClaimed("projection");
        metrics.leaseReclaimed("projection");
        metrics.staleCompletionRejected("projection");
        metrics.inboxDuplicate("projection");
        metrics.idempotencyConflict("tenancy.task.create");
        metrics.schedulerMisfire();
        metrics.schedulerMisfire();
        metrics.dispatcherSaturation();
        metrics.workflowFailed();
        metrics.workflowResumed();
        metrics.workflowResumed();
        metrics.attemptClaimed("bad consumer name");

        assertEquals(
                2.0,
                registry.find("authority.runtime.outbox.attempts")
                        .tag("consumer", "projection")
                        .counter()
                        .count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.outbox.lease.reclaims")
                        .tag("consumer", "projection")
                        .counter()
                        .count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.outbox.stale.completions")
                        .tag("consumer", "projection")
                        .counter()
                        .count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.inbox.duplicates")
                        .tag("consumer", "projection")
                        .counter()
                        .count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.idempotency.conflicts")
                        .tag("contract", "tenancy.task.create")
                        .counter()
                        .count());
        assertEquals(
                2.0,
                registry.find("authority.runtime.scheduler.misfires").counter().count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.outbox.dispatcher.saturation")
                        .counter()
                        .count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.workflow.failures").counter().count());
        assertEquals(
                2.0,
                registry.find("authority.runtime.workflow.resumes").counter().count());
        assertEquals(
                1.0,
                registry.find("authority.runtime.outbox.attempts")
                        .tag("consumer", "none")
                        .counter()
                        .count());
        assertTrue(registry.getMeters().stream()
                .flatMap(meter -> meter.getId().getTags().stream())
                .noneMatch(tag -> tag.getKey().contains("tenant")));

        metrics.recordTenantSnapshot(
                TENANT_ONE,
                List.of(
                        new RuntimeMetrics.TenantMetrics("projection", 2, 1, 30, 120, 1),
                        new RuntimeMetrics.TenantMetrics("audit", 1, 0, 5, 10, 0)));
        metrics.recordTenantSnapshot(
                TENANT_TWO, List.of(new RuntimeMetrics.TenantMetrics("projection", 1, 2, 45, 90, 2)));
        metrics.recordTenantSnapshot(null, List.of(new RuntimeMetrics.TenantMetrics("projection", 99, 99, 99, 99, 99)));

        assertEquals(3.0, gauge(registry, "authority.runtime.outbox.pending.deliveries", "projection"));
        assertEquals(3.0, gauge(registry, "authority.runtime.outbox.parked.deliveries", "projection"));
        assertEquals(45.0, gauge(registry, "authority.runtime.outbox.oldest.pending.age.seconds", "projection"));
        assertEquals(120.0, gauge(registry, "authority.runtime.outbox.consumer.lag.seconds", "projection"));
        assertEquals(3.0, gauge(registry, "authority.runtime.outbox.blocked.streams", "projection"));
        assertEquals(1.0, gauge(registry, "authority.runtime.outbox.pending.deliveries", "audit"));
        assertTrue(registry.getMeters().stream()
                .flatMap(meter -> meter.getId().getTags().stream())
                .noneMatch(tag -> tag.getKey().contains("tenant")));

        metrics.recordTenantSnapshot(TENANT_TWO, List.of());
        assertEquals(2.0, gauge(registry, "authority.runtime.outbox.pending.deliveries", "projection"));
        assertEquals(1.0, gauge(registry, "authority.runtime.outbox.parked.deliveries", "projection"));
        assertEquals(1.0, gauge(registry, "authority.runtime.outbox.blocked.streams", "projection"));
    }

    @Test
    void noopMetricsAndInvalidSnapshotsStayInert() {
        RuntimeMetrics noop = RuntimeMetrics.noop();
        assertFalse(noop.enabled());
        noop.attemptClaimed("projection");
        noop.leaseReclaimed("projection");
        noop.staleCompletionRejected("projection");
        noop.inboxDuplicate("projection");
        noop.idempotencyConflict("tenancy.task.create");
        noop.schedulerMisfire();
        noop.dispatcherSaturation();
        noop.workflowFailed();
        noop.workflowResumed();
        noop.recordTenantSnapshot(TENANT_ONE, List.of(new RuntimeMetrics.TenantMetrics("projection", 1, 0, 0, 0, 0)));

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RuntimeMetrics metrics = new RuntimeMetrics(registry);
        metrics.recordTenantSnapshot(TENANT_ONE, null);
        metrics.recordTenantSnapshot(
                TENANT_ONE,
                List.of(
                        new RuntimeMetrics.TenantMetrics("projection", 0, 0, 0, 0, 0),
                        new RuntimeMetrics.TenantMetrics("audit", 0, 0, 0, 0, 0)));
        assertEquals(0.0, gauge(registry, "authority.runtime.outbox.pending.deliveries", "projection"));

        assertThrows(
                IllegalArgumentException.class, () -> new RuntimeMetrics.TenantMetrics("projection", -1, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new RuntimeMetrics.TenantMetrics(" ", 0, 0, 0, 0, 0));
        assertThrows(
                IllegalArgumentException.class, () -> new RuntimeMetrics.TenantMetrics("projection", 0, 0, -1, 0, 0));
    }

    private static double gauge(SimpleMeterRegistry registry, String name, String consumer) {
        Gauge gauge = registry.find(name).tag("consumer", consumer).gauge();
        assertNotNull(gauge, name + "/" + consumer);
        return gauge.value();
    }
}
