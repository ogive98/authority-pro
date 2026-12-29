package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ControlCenterCrypto;
import com.authoritypro.controlcenter.RefreshResult;
import com.authoritypro.controlcenter.RuntimeBootstrapClient;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability.Event;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import tools.jackson.databind.JsonNode;

/**
 * Inert refresh orchestrator for the runtime bootstrap client (ADR-0038 section 7): single-flight
 * refresh, startup attempt, jittered next attempt at {@code refreshAfter}, bounded backoff capped
 * before {@code offlineCacheUntil}, stop and local alert on revocation purge codes, and pause until
 * an explicit time-synchronization confirmation on clock skew. It is not started by Spring, has no
 * caller and evaluates no licence, entitlement or ADR-0032 gate.
 */
public final class BootstrapRefreshScheduler implements AutoCloseable {
    public enum Mode {
        IDLE,
        RUNNING,
        PAUSED_CLOCK,
        ALERT_REVOKED,
        STOPPED
    }

    public record Snapshot(
            Mode mode,
            boolean inFlight,
            boolean lastOk,
            String lastReason,
            Instant lastAttemptAt,
            Instant nextAttemptAt,
            int consecutiveFailures) {}

    private final RuntimeBootstrapClient client;
    private final BootstrapRefreshObservability observability;
    private final Supplier<Instant> clock;
    private final IntSupplier jitterSeconds;
    private final ScheduledExecutorService injectedExecutor;
    private final Object lock = new Object();

    private Mode mode = Mode.IDLE;
    private ScheduledExecutorService executor;
    private boolean ownsExecutor;
    private ScheduledFuture<?> scheduled;
    private CompletableFuture<RefreshResult> inFlight;
    private Thread runningThread;
    private boolean lastOk;
    private String lastReason;
    private Instant lastAttemptAt;
    private Instant nextAttemptAt;
    private int consecutiveFailures;
    private RefreshResult lastResult;

    public BootstrapRefreshScheduler(
            RuntimeBootstrapClient client,
            BootstrapRefreshObservability observability,
            Supplier<Instant> clock,
            IntSupplier jitterSeconds,
            ScheduledExecutorService executor) {
        this.client = client;
        this.observability = observability == null ? BootstrapRefreshObservability.noop() : observability;
        this.clock = clock == null ? Instant::now : clock;
        this.jitterSeconds = jitterSeconds == null ? BootstrapRefreshScheduler::randomJitterSeconds : jitterSeconds;
        this.injectedExecutor = executor;
    }

    public void start() {
        synchronized (lock) {
            if (mode == Mode.STOPPED) throw new IllegalStateException("BOOTSTRAP_SCHEDULER_STOPPED");
            if (mode != Mode.IDLE) return;
            mode = Mode.RUNNING;
            scheduleNext(Duration.ZERO);
        }
    }

    public CompletableFuture<RefreshResult> requestRefresh() {
        CompletableFuture<RefreshResult> target;
        synchronized (lock) {
            if (inFlight != null && !inFlight.isDone()) return inFlight;
            if (mode == Mode.ALERT_REVOKED || mode == Mode.PAUSED_CLOCK || mode == Mode.STOPPED) {
                return CompletableFuture.completedFuture(lastResult);
            }
            cancelScheduled();
            target = new CompletableFuture<>();
            inFlight = target;
            ensureExecutor().execute(() -> execute(target));
        }
        return target;
    }

    public void confirmTimeSynchronized() {
        synchronized (lock) {
            if (mode != Mode.PAUSED_CLOCK) return;
            mode = Mode.RUNNING;
            consecutiveFailures = 0;
            scheduleNext(Duration.ZERO);
        }
    }

    public void stop() {
        Thread interrupt = null;
        ScheduledExecutorService toShutdown = null;
        synchronized (lock) {
            if (mode == Mode.STOPPED) return;
            mode = Mode.STOPPED;
            cancelScheduled();
            interrupt = runningThread;
            if (ownsExecutor) {
                toShutdown = executor;
                ownsExecutor = false;
            }
        }
        if (interrupt != null) interrupt.interrupt();
        if (toShutdown != null) toShutdown.shutdownNow();
    }

    @Override
    public void close() {
        stop();
    }

    public Snapshot snapshot() {
        synchronized (lock) {
            return new Snapshot(
                    mode,
                    inFlight != null && !inFlight.isDone(),
                    lastOk,
                    lastReason,
                    lastAttemptAt,
                    nextAttemptAt,
                    consecutiveFailures);
        }
    }

    private void cancelScheduled() {
        if (scheduled != null) {
            scheduled.cancel(false);
            scheduled = null;
        }
        nextAttemptAt = null;
    }

    private void scheduleNext(Duration delay) {
        if (mode != Mode.RUNNING) {
            nextAttemptAt = null;
            return;
        }
        Duration clean = delay == null || delay.isNegative() ? Duration.ZERO : delay;
        nextAttemptAt = clock.get().plus(clean);
        scheduled = ensureExecutor().schedule(this::onScheduledTick, clean.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void onScheduledTick() {
        CompletableFuture<RefreshResult> target;
        synchronized (lock) {
            scheduled = null;
            nextAttemptAt = null;
            if (mode != Mode.RUNNING) return;
            if (inFlight != null && !inFlight.isDone()) return;
            target = new CompletableFuture<>();
            inFlight = target;
        }
        execute(target);
    }

    private void execute(CompletableFuture<RefreshResult> target) {
        synchronized (lock) {
            runningThread = Thread.currentThread();
        }
        RefreshResult result;
        try {
            result = client.refresh();
        } catch (RuntimeException unexpected) {
            String message = unexpected.getMessage();
            result = RefreshResult.failure(
                    "INTERNAL_ERROR",
                    message == null ? unexpected.getClass().getSimpleName() : message,
                    null,
                    false,
                    null);
        } finally {
            Thread.interrupted();
            synchronized (lock) {
                runningThread = null;
            }
        }
        complete(target, result);
    }

    private void complete(CompletableFuture<RefreshResult> target, RefreshResult result) {
        Instant now = clock.get();
        int failuresForObservability;
        Long offlineRemainingSeconds;
        Event event;
        synchronized (lock) {
            lastResult = result;
            lastOk = result.ok();
            lastReason = result.reason();
            lastAttemptAt = now;
            JsonNode payload = payloadFor(result);
            Instant offlineUntil = ControlCenterCrypto.instant(text(payload, "offlineCacheUntil"));
            offlineRemainingSeconds = offlineUntil == null
                    ? null
                    : Duration.between(now, offlineUntil).getSeconds();
            event = new Event(
                    result.ok() ? "ok" : "failure",
                    result.reason(),
                    result.status(),
                    client.config().installationId(),
                    keyIdOf(result),
                    text(payload, "issuedAt"),
                    text(payload, "refreshAfter"),
                    text(payload, "offlineCacheUntil"));
            switch (BootstrapRefreshPolicy.classify(result)) {
                case STOP_REVOKED -> {
                    consecutiveFailures++;
                    mode = Mode.ALERT_REVOKED;
                    nextAttemptAt = null;
                }
                case PAUSE_CLOCK_SKEW -> {
                    consecutiveFailures++;
                    mode = Mode.PAUSED_CLOCK;
                    nextAttemptAt = null;
                }
                case SCHEDULE -> {
                    if (result.ok()) {
                        consecutiveFailures = 0;
                        Instant refreshAfter = ControlCenterCrypto.instant(text(payload, "refreshAfter"));
                        scheduleNext(BootstrapRefreshPolicy.successDelay(refreshAfter, now, jitterSeconds.getAsInt()));
                    } else {
                        consecutiveFailures++;
                        scheduleNext(BootstrapRefreshPolicy.failureDelay(consecutiveFailures, now, offlineUntil));
                    }
                }
            }
            failuresForObservability = consecutiveFailures;
        }
        observability.recordAttempt(event, failuresForObservability, offlineRemainingSeconds);
        target.complete(result);
        synchronized (lock) {
            if (inFlight == target) inFlight = null;
        }
    }

    private JsonNode payloadFor(RefreshResult result) {
        if (result.ok() && result.verified() != null) return result.verified().payload();
        return client.readCache()
                .map(cache -> {
                    JsonNode response = cache.response();
                    JsonNode bundle = response == null ? null : response.get("bundle");
                    JsonNode payload = bundle == null ? null : bundle.get("payload");
                    return payload != null && payload.isObject() ? payload : null;
                })
                .orElse(null);
    }

    private static String keyIdOf(RefreshResult result) {
        JsonNode body = result.body();
        JsonNode bundle = body == null ? null : body.get("bundle");
        return text(bundle, "keyId");
    }

    private static String text(JsonNode object, String field) {
        JsonNode value = object == null ? null : object.get(field);
        return value != null && value.isString() ? value.asString() : null;
    }

    private ScheduledExecutorService ensureExecutor() {
        if (executor != null) return executor;
        if (injectedExecutor != null) {
            executor = injectedExecutor;
            return executor;
        }
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "bootstrap-refresh");
            thread.setDaemon(true);
            return thread;
        });
        ownsExecutor = true;
        return executor;
    }

    private static int randomJitterSeconds() {
        return java.util.concurrent.ThreadLocalRandom.current()
                .nextInt(BootstrapRefreshPolicy.MAXIMUM_JITTER_SECONDS + 1);
    }
}
