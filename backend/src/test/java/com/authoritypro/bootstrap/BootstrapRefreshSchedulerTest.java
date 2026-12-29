package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.authoritypro.controlcenter.BootstrapVerifier;
import com.authoritypro.controlcenter.CacheStore;
import com.authoritypro.controlcenter.ControlCenterProtocol;
import com.authoritypro.controlcenter.ExpectedBinding;
import com.authoritypro.controlcenter.RefreshResult;
import com.authoritypro.controlcenter.RuntimeBootstrapClient;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability.Alert;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshScheduler;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshScheduler.Mode;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshScheduler.Snapshot;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class BootstrapRefreshSchedulerTest {
    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final ExpectedBinding EXPECTED =
            new ExpectedBinding("installation-1", "instance-1", "customer-1", "pro", "production");

    private RuntimeBootstrapClient client;
    private ScheduledExecutorService executor;
    private List<Long> delays;
    private List<Runnable> scheduledTasks;

    @BeforeEach
    void setUp() {
        client = mock(RuntimeBootstrapClient.class);
        RuntimeBootstrapClient.Config config = mock(RuntimeBootstrapClient.Config.class);
        when(config.installationId()).thenReturn("installation-1");
        when(client.config()).thenReturn(config);
        when(client.readCache()).thenReturn(Optional.empty());
        executor = mock(ScheduledExecutorService.class);
        delays = new ArrayList<>();
        scheduledTasks = new ArrayList<>();
        when(executor.schedule(any(Runnable.class), anyLong(), any(TimeUnit.class)))
                .thenAnswer(invocation -> {
                    Object millis = invocation.getArgument(1);
                    delays.add(((Number) millis).longValue());
                    scheduledTasks.add(invocation.getArgument(0, Runnable.class));
                    return mock(ScheduledFuture.class);
                });
        doAnswer(invocation -> {
                    invocation.getArgument(0, Runnable.class).run();
                    return null;
                })
                .when(executor)
                .execute(any(Runnable.class));
    }

    private static ObjectNode payload(Instant offlineUntil) {
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("issuedAt", NOW.minusSeconds(10).toString());
        if (offlineUntil != null) payload.put("offlineCacheUntil", offlineUntil.toString());
        return payload;
    }

    private static RefreshResult success(Instant refreshAfter, Instant offlineUntil) {
        ObjectNode payload = payload(offlineUntil);
        if (refreshAfter != null) payload.put("refreshAfter", refreshAfter.toString());
        ObjectNode body = MAPPER.createObjectNode();
        body.putObject("bundle").put("keyId", "cc-key-1");
        BootstrapVerifier.Verified verified = new BootstrapVerifier.Verified(
                MAPPER.createObjectNode(),
                payload,
                "ACTIVE",
                MAPPER.createObjectNode(),
                "ACTIVE",
                "assignment-1",
                MAPPER.createObjectNode());
        return new RefreshResult(true, null, "", 200, false, verified, body);
    }

    private static RefreshResult failure(String reason, Integer status, boolean purged) {
        return RefreshResult.failure(reason, "", status, purged, null);
    }

    private BootstrapRefreshScheduler scheduler(int jitter, BootstrapRefreshObservability observability) {
        return new BootstrapRefreshScheduler(client, observability, () -> NOW, () -> jitter, executor);
    }

    private BootstrapRefreshScheduler scheduler(int jitter) {
        return scheduler(jitter, BootstrapRefreshObservability.noop());
    }

    private void runScheduled() {
        assertThat(scheduledTasks).isNotEmpty();
        scheduledTasks.remove(0).run();
    }

    @Test
    void startRunsAnImmediateAttemptAndSchedulesJitteredRefreshAfter() {
        when(client.refresh()).thenReturn(success(NOW.plusSeconds(300), NOW.plusSeconds(86400)));
        BootstrapRefreshScheduler scheduler = scheduler(15);
        scheduler.start();
        assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.RUNNING);
        assertThat(scheduler.snapshot().nextAttemptAt()).isEqualTo(NOW);
        assertThat(delays).containsExactly(0L);
        runScheduled();
        Snapshot snapshot = scheduler.snapshot();
        assertThat(snapshot.lastOk()).isTrue();
        assertThat(snapshot.consecutiveFailures()).isZero();
        assertThat(snapshot.lastAttemptAt()).isEqualTo(NOW);
        assertThat(delays).containsExactly(0L, 315_000L);
        assertThat(snapshot.nextAttemptAt()).isEqualTo(NOW.plusSeconds(315));
        verify(client).refresh();
    }

    @Test
    void failureRetriesFollowTheBoundedBackoffSequence() {
        when(client.refresh()).thenReturn(failure("NETWORK_ERROR", null, false));
        BootstrapRefreshScheduler scheduler = scheduler(0);
        scheduler.start();
        for (int attempt = 1; attempt <= 5; attempt++) {
            runScheduled();
            assertThat(scheduler.snapshot().consecutiveFailures()).isEqualTo(attempt);
        }
        assertThat(delays).containsExactly(0L, 60_000L, 300_000L, 900_000L, 3_600_000L, 3_600_000L);
        assertThat(scheduler.snapshot().nextAttemptAt()).isEqualTo(NOW.plusSeconds(3600));
    }

    @Test
    void retryBackoffIsCappedBeforeTheOpenOfflineWindow() {
        ObjectNode response = MAPPER.createObjectNode();
        response.putObject("bundle")
                .putObject("payload")
                .put("issuedAt", NOW.minusSeconds(10).toString())
                .put("offlineCacheUntil", NOW.plusSeconds(30).toString());
        CacheStore.Cache cache = new CacheStore.Cache(
                ControlCenterProtocol.CACHE_VERSION,
                NOW.toString(),
                EXPECTED,
                List.of(),
                NOW.minusSeconds(10).toString(),
                response);
        when(client.readCache()).thenReturn(Optional.of(cache));
        when(client.refresh()).thenReturn(failure("NETWORK_ERROR", null, false));
        BootstrapRefreshScheduler scheduler = scheduler(0);
        scheduler.start();
        runScheduled();
        assertThat(delays).containsExactly(0L, 30_000L);
    }

    @Test
    void revocationPurgeStopsAutomaticRefreshAndRaisesALocalAlert() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        List<Alert> alerts = new ArrayList<>();
        BootstrapRefreshObservability observability =
                new BootstrapRefreshObservability(registry, alerts::add, () -> NOW);
        when(client.refresh()).thenReturn(failure("CC.INSTALLATION_REVOKED", 403, true));
        BootstrapRefreshScheduler scheduler = scheduler(0, observability);
        scheduler.start();
        runScheduled();
        Snapshot snapshot = scheduler.snapshot();
        assertThat(snapshot.mode()).isEqualTo(Mode.ALERT_REVOKED);
        assertThat(snapshot.nextAttemptAt()).isNull();
        assertThat(delays).containsExactly(0L);
        assertThat(alerts)
                .extracting(Alert::kind)
                .containsExactly(BootstrapRefreshObservability.ALERT_REVOCATION_PURGE);
        assertThat(registry.get("authority.bootstrap.purges")
                        .tag("code", "CC.INSTALLATION_REVOKED")
                        .counter()
                        .count())
                .isEqualTo(1d);
        CompletableFuture<RefreshResult> declined = scheduler.requestRefresh();
        assertThat(declined).isCompleted();
        assertThat(declined.getNow(null).reason()).isEqualTo("CC.INSTALLATION_REVOKED");
        verify(client, times(1)).refresh();
    }

    @Test
    void clockSkewPausesRetriesUntilTimeSynchronizationIsConfirmed() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        List<Alert> alerts = new ArrayList<>();
        BootstrapRefreshObservability observability =
                new BootstrapRefreshObservability(registry, alerts::add, () -> NOW);
        when(client.refresh()).thenReturn(failure("CC.SIGNATURE_TIMESTAMP_SKEW", 403, false));
        BootstrapRefreshScheduler scheduler = scheduler(15, observability);
        scheduler.start();
        runScheduled();
        assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.PAUSED_CLOCK);
        assertThat(scheduler.snapshot().nextAttemptAt()).isNull();
        assertThat(delays).containsExactly(0L);
        assertThat(alerts).extracting(Alert::kind).contains(BootstrapRefreshObservability.ALERT_CLOCK_SKEW);
        CompletableFuture<RefreshResult> paused = scheduler.requestRefresh();
        assertThat(paused).isCompleted();
        assertThat(paused.getNow(null).reason()).isEqualTo("CC.SIGNATURE_TIMESTAMP_SKEW");
        verify(client, times(1)).refresh();
        when(client.refresh()).thenReturn(success(NOW.plusSeconds(300), NOW.plusSeconds(86400)));
        scheduler.confirmTimeSynchronized();
        assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.RUNNING);
        assertThat(delays).containsExactly(0L, 0L);
        runScheduled();
        assertThat(scheduler.snapshot().lastOk()).isTrue();
        assertThat(scheduler.snapshot().consecutiveFailures()).isZero();
        assertThat(delays).containsExactly(0L, 0L, 315_000L);
        verify(client, times(2)).refresh();
    }

    @Test
    void concurrentTriggersCoalesceIntoOneInFlightRefresh() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(client.refresh()).thenAnswer(invocation -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return success(NOW.plusSeconds(300), NOW.plusSeconds(86400));
        });
        ScheduledExecutorService real = Executors.newSingleThreadScheduledExecutor();
        try {
            BootstrapRefreshScheduler scheduler = new BootstrapRefreshScheduler(
                    client, BootstrapRefreshObservability.noop(), () -> NOW, () -> 0, real);
            CompletableFuture<RefreshResult> first = scheduler.requestRefresh();
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            CompletableFuture<RefreshResult> second = scheduler.requestRefresh();
            CompletableFuture<RefreshResult> third = scheduler.requestRefresh();
            assertThat(second).isSameAs(first);
            assertThat(third).isSameAs(first);
            assertThat(scheduler.snapshot().inFlight()).isTrue();
            release.countDown();
            RefreshResult result = first.get(5, TimeUnit.SECONDS);
            assertThat(result.ok()).isTrue();
            assertThat(second).isCompleted();
            verify(client, times(1)).refresh();
            assertThat(delays).isEmpty();
            assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.IDLE);
            assertThat(scheduler.snapshot().inFlight()).isFalse();
        } finally {
            real.shutdownNow();
        }
    }

    @Test
    void stopInterruptsThePendingWaitWithoutPurgingTheCache() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        when(client.refresh()).thenAnswer(invocation -> {
            calls.incrementAndGet();
            entered.countDown();
            try {
                Thread.sleep(10_000L);
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
                interrupted.countDown();
                return failure("NETWORK_ERROR", null, false);
            }
            return success(NOW.plusSeconds(300), NOW.plusSeconds(86400));
        });
        BootstrapRefreshScheduler scheduler =
                new BootstrapRefreshScheduler(client, BootstrapRefreshObservability.noop(), () -> NOW, () -> 0, null);
        scheduler.start();
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
        scheduler.stop();
        assertThat(interrupted.await(5, TimeUnit.SECONDS)).isTrue();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (scheduler.snapshot().inFlight() && System.nanoTime() < deadline) {
            Thread.sleep(20L);
        }
        assertThat(scheduler.snapshot().inFlight()).isFalse();
        assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.STOPPED);
        assertThat(scheduler.snapshot().nextAttemptAt()).isNull();
        assertThat(scheduler.snapshot().lastReason()).isEqualTo("NETWORK_ERROR");
        verify(client, never()).purgeCache();
        CompletableFuture<RefreshResult> declined = scheduler.requestRefresh();
        assertThat(declined).isCompleted();
        assertThat(declined.getNow(null).reason()).isEqualTo("NETWORK_ERROR");
        assertThat(calls).hasValue(1);
    }

    @Test
    void startIsIdempotentAndARestartAfterStopIsRefused() {
        BootstrapRefreshScheduler scheduler = scheduler(0);
        scheduler.start();
        scheduler.start();
        assertThat(delays).containsExactly(0L);
        scheduler.stop();
        assertThatThrownBy(scheduler::start)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("BOOTSTRAP_SCHEDULER_STOPPED");
        assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.STOPPED);
    }

    @Test
    void successResetsTheFailureStreakBeforeScheduling() {
        when(client.refresh())
                .thenReturn(failure("NETWORK_ERROR", null, false))
                .thenReturn(failure("HTTP_503", 503, false))
                .thenReturn(success(NOW.plusSeconds(120), NOW.plusSeconds(86400)));
        BootstrapRefreshScheduler scheduler = scheduler(0);
        scheduler.start();
        runScheduled();
        runScheduled();
        assertThat(scheduler.snapshot().consecutiveFailures()).isEqualTo(2);
        runScheduled();
        assertThat(scheduler.snapshot().consecutiveFailures()).isZero();
        assertThat(scheduler.snapshot().lastOk()).isTrue();
        assertThat(delays).containsExactly(0L, 60_000L, 300_000L, 120_000L);
        verify(client, times(3)).refresh();
    }
}
