package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.RuntimeCommandProcessor;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Inert command and telemetry orchestrator for the runtime command processor (L28 / CC-ADR-038,
 * ADR-0038). It schedules the two independent streams at fixed intervals after completion, keeps
 * one in-flight call per stream, reports bounded non-secret outcomes to the observability adapter
 * and stops cleanly without touching the cache. It is never started by Spring, has no caller and
 * activates no licence, entitlement or ADR-0032 gate.
 */
public final class RuntimeCommandScheduler implements AutoCloseable {
    public enum Mode {
        IDLE,
        RUNNING,
        STOPPED
    }

    public static final Duration DEFAULT_COMMANDS_INTERVAL = Duration.ofSeconds(60);
    public static final Duration DEFAULT_TELEMETRY_INTERVAL = Duration.ofMinutes(5);

    public record CommandsSnapshot(Instant at, boolean ok, String reason, int pulled, int reported, int skipped) {}

    public record TelemetrySnapshot(Instant at, boolean ok, String reason, String health) {}

    public record Snapshot(
            Mode mode,
            boolean commandsInFlight,
            boolean telemetryInFlight,
            CommandsSnapshot lastCommands,
            TelemetrySnapshot lastTelemetry,
            Instant nextCommandsAt,
            Instant nextTelemetryAt) {}

    private final RuntimeCommandProcessor processor;
    private final Supplier<Instant> clock;
    private final Duration commandInterval;
    private final Duration telemetryInterval;
    private final ScheduledExecutorService injectedExecutor;
    private final RuntimeCommandObservability observability;
    private final Object lock = new Object();

    private Mode mode = Mode.IDLE;
    private ScheduledExecutorService executor;
    private boolean ownsExecutor;
    private ScheduledFuture<?> scheduledCommands;
    private ScheduledFuture<?> scheduledTelemetry;
    private Thread commandThread;
    private Thread telemetryThread;
    private boolean commandsInFlight;
    private boolean telemetryInFlight;
    private int consecutiveCommandFailures;
    private int consecutiveTelemetryFailures;
    private CommandsSnapshot lastCommands;
    private TelemetrySnapshot lastTelemetry;
    private Instant nextCommandsAt;
    private Instant nextTelemetryAt;

    public RuntimeCommandScheduler(
            RuntimeCommandProcessor processor,
            Supplier<Instant> clock,
            Duration commandInterval,
            Duration telemetryInterval,
            ScheduledExecutorService executor) {
        this(processor, clock, commandInterval, telemetryInterval, executor, RuntimeCommandObservability.noop());
    }

    public RuntimeCommandScheduler(
            RuntimeCommandProcessor processor,
            Supplier<Instant> clock,
            Duration commandInterval,
            Duration telemetryInterval,
            ScheduledExecutorService executor,
            RuntimeCommandObservability observability) {
        this.processor = processor;
        this.clock = clock == null ? Instant::now : clock;
        this.commandInterval = interval(commandInterval, DEFAULT_COMMANDS_INTERVAL);
        this.telemetryInterval = interval(telemetryInterval, DEFAULT_TELEMETRY_INTERVAL);
        this.injectedExecutor = executor;
        this.observability = observability == null ? RuntimeCommandObservability.noop() : observability;
    }

    public void start() {
        synchronized (lock) {
            if (mode == Mode.STOPPED) throw new IllegalStateException("COMMAND_SCHEDULER_STOPPED");
            if (mode != Mode.IDLE) return;
            mode = Mode.RUNNING;
            scheduleCommands(Duration.ZERO);
            scheduleTelemetry(Duration.ZERO);
        }
    }

    public void stop() {
        Thread command;
        Thread telemetry;
        ScheduledExecutorService toShutdown = null;
        synchronized (lock) {
            if (mode == Mode.STOPPED) return;
            mode = Mode.STOPPED;
            cancelScheduledCommands();
            cancelScheduledTelemetry();
            command = commandThread;
            telemetry = telemetryThread;
            if (ownsExecutor) {
                toShutdown = executor;
                ownsExecutor = false;
            }
        }
        if (command != null) command.interrupt();
        if (telemetry != null) telemetry.interrupt();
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
                    commandsInFlight,
                    telemetryInFlight,
                    lastCommands,
                    lastTelemetry,
                    nextCommandsAt,
                    nextTelemetryAt);
        }
    }

    private void cancelScheduledCommands() {
        if (scheduledCommands != null) {
            scheduledCommands.cancel(false);
            scheduledCommands = null;
        }
        nextCommandsAt = null;
    }

    private void cancelScheduledTelemetry() {
        if (scheduledTelemetry != null) {
            scheduledTelemetry.cancel(false);
            scheduledTelemetry = null;
        }
        nextTelemetryAt = null;
    }

    private void scheduleCommands(Duration delay) {
        if (mode != Mode.RUNNING) {
            nextCommandsAt = null;
            return;
        }
        Duration clean = delay == null || delay.isNegative() ? Duration.ZERO : delay;
        nextCommandsAt = clock.get().plus(clean);
        scheduledCommands = ensureExecutor().schedule(this::onCommandTick, clean.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void scheduleTelemetry(Duration delay) {
        if (mode != Mode.RUNNING) {
            nextTelemetryAt = null;
            return;
        }
        Duration clean = delay == null || delay.isNegative() ? Duration.ZERO : delay;
        nextTelemetryAt = clock.get().plus(clean);
        scheduledTelemetry = ensureExecutor().schedule(this::onTelemetryTick, clean.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void onCommandTick() {
        synchronized (lock) {
            scheduledCommands = null;
            nextCommandsAt = null;
            if (mode != Mode.RUNNING) return;
            if (commandsInFlight) {
                scheduleCommands(commandInterval);
                return;
            }
            commandsInFlight = true;
            commandThread = Thread.currentThread();
        }
        RuntimeCommandProcessor.ProcessResult result;
        try {
            result = processor.processCommands();
        } catch (RuntimeException unexpected) {
            String reason = unexpected.getClass().getSimpleName();
            result = new RuntimeCommandProcessor.ProcessResult(
                    false, "INTERNAL_ERROR:" + reason, null, false, null, 0, 0, List.of(), List.of());
        } finally {
            Thread.interrupted();
            synchronized (lock) {
                commandThread = null;
                commandsInFlight = false;
            }
        }
        int skipped = result.skipped() == null ? 0 : result.skipped().size();
        CommandsSnapshot snapshot = new CommandsSnapshot(
                clock.get(), result.ok(), result.reason(), result.pulled(), result.reported(), skipped);
        int failures;
        synchronized (lock) {
            lastCommands = snapshot;
            consecutiveCommandFailures = result.ok() ? 0 : consecutiveCommandFailures + 1;
            failures = consecutiveCommandFailures;
            if (mode == Mode.RUNNING) scheduleCommands(commandInterval);
        }
        RuntimeCommandObservability.CommandEvent event = new RuntimeCommandObservability.CommandEvent(
                result.ok() ? "ok" : "failure",
                result.reason(),
                result.status(),
                result.purged(),
                result.pulled(),
                result.reported(),
                skipped);
        try {
            observability.recordCommands(event, failures);
        } catch (RuntimeException ignored) {
            // Observability must not disturb the inert schedule.
        }
    }

    private void onTelemetryTick() {
        synchronized (lock) {
            scheduledTelemetry = null;
            nextTelemetryAt = null;
            if (mode != Mode.RUNNING) return;
            if (telemetryInFlight) {
                scheduleTelemetry(telemetryInterval);
                return;
            }
            telemetryInFlight = true;
            telemetryThread = Thread.currentThread();
        }
        RuntimeCommandProcessor.TelemetryResult result;
        try {
            result = processor.sendTelemetry();
        } catch (RuntimeException unexpected) {
            String reason = unexpected.getClass().getSimpleName();
            result = new RuntimeCommandProcessor.TelemetryResult(
                    false, "INTERNAL_ERROR:" + reason, null, false, null, null, null, null, null);
        } finally {
            Thread.interrupted();
            synchronized (lock) {
                telemetryThread = null;
                telemetryInFlight = false;
            }
        }
        TelemetrySnapshot snapshot = new TelemetrySnapshot(clock.get(), result.ok(), result.reason(), result.health());
        int failures;
        synchronized (lock) {
            lastTelemetry = snapshot;
            consecutiveTelemetryFailures = result.ok() ? 0 : consecutiveTelemetryFailures + 1;
            failures = consecutiveTelemetryFailures;
            if (mode == Mode.RUNNING) scheduleTelemetry(telemetryInterval);
        }
        RuntimeCommandObservability.TelemetryEvent event = new RuntimeCommandObservability.TelemetryEvent(
                result.ok() ? "ok" : "failure", result.reason(), result.status(), result.purged(), result.health());
        try {
            observability.recordTelemetry(event, failures);
        } catch (RuntimeException ignored) {
            // Observability must not disturb the inert schedule.
        }
    }

    private ScheduledExecutorService ensureExecutor() {
        if (executor != null) return executor;
        if (injectedExecutor != null) {
            executor = injectedExecutor;
            return executor;
        }
        executor = Executors.newScheduledThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "bootstrap-commands");
            thread.setDaemon(true);
            return thread;
        });
        ownsExecutor = true;
        return executor;
    }

    private static Duration interval(Duration candidate, Duration fallback) {
        return candidate == null || candidate.isZero() || candidate.isNegative() ? fallback : candidate;
    }
}
