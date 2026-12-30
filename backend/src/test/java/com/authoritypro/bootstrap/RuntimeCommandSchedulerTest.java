package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.authoritypro.controlcenter.RuntimeCommandProcessor;
import com.authoritypro.controlcenter.RuntimeCommandProcessor.CommandSkip;
import com.authoritypro.controlcenter.RuntimeCommandProcessor.ProcessResult;
import com.authoritypro.controlcenter.RuntimeCommandProcessor.TelemetryResult;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandScheduler;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandScheduler.Mode;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandScheduler.Snapshot;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RuntimeCommandSchedulerTest {
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

    private RuntimeCommandProcessor processor;
    private ScheduledExecutorService executor;
    private List<Long> delays;
    private List<Runnable> scheduledTasks;

    @BeforeEach
    void setUp() {
        processor = mock(RuntimeCommandProcessor.class);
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

    private static ProcessResult commandSuccess() {
        return new ProcessResult(
                true,
                null,
                null,
                false,
                "installation-1",
                2,
                1,
                List.of(new CommandSkip("command-1", "COMMAND_EXPIRED")),
                List.of());
    }

    private static ProcessResult commandFailure(String reason) {
        return new ProcessResult(false, reason, null, false, null, 0, 0, null, null);
    }

    private static TelemetryResult telemetrySuccess() {
        return new TelemetryResult(true, null, null, false, "installation-1", "OK", true, true, NOW.toString());
    }

    private static TelemetryResult telemetryFailure(String reason) {
        return new TelemetryResult(false, reason, 503, false, null, null, null, null, null);
    }

    private RuntimeCommandScheduler scheduler() {
        return new RuntimeCommandScheduler(processor, () -> NOW, null, null, executor);
    }

    private void runScheduled() {
        assertThat(scheduledTasks).isNotEmpty();
        scheduledTasks.remove(0).run();
    }

    @Test
    void startSchedulesBothStreamsAndReschedulesAfterCompletion() {
        when(processor.processCommands()).thenReturn(commandSuccess());
        when(processor.sendTelemetry()).thenReturn(telemetrySuccess());
        RuntimeCommandScheduler scheduler = scheduler();
        scheduler.start();
        Snapshot started = scheduler.snapshot();
        assertThat(started.mode()).isEqualTo(Mode.RUNNING);
        assertThat(started.nextCommandsAt()).isEqualTo(NOW);
        assertThat(started.nextTelemetryAt()).isEqualTo(NOW);
        assertThat(delays).containsExactly(0L, 0L);
        runScheduled();
        Snapshot afterCommands = scheduler.snapshot();
        assertThat(afterCommands.lastCommands().ok()).isTrue();
        assertThat(afterCommands.lastCommands().pulled()).isEqualTo(2);
        assertThat(afterCommands.lastCommands().reported()).isEqualTo(1);
        assertThat(afterCommands.lastCommands().skipped()).isEqualTo(1);
        assertThat(afterCommands.lastCommands().at()).isEqualTo(NOW);
        assertThat(afterCommands.nextCommandsAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(afterCommands.nextTelemetryAt()).isEqualTo(NOW);
        assertThat(delays).containsExactly(0L, 0L, 60_000L);
        runScheduled();
        Snapshot afterTelemetry = scheduler.snapshot();
        assertThat(afterTelemetry.lastTelemetry().ok()).isTrue();
        assertThat(afterTelemetry.lastTelemetry().health()).isEqualTo("OK");
        assertThat(afterTelemetry.lastTelemetry().at()).isEqualTo(NOW);
        assertThat(afterTelemetry.nextTelemetryAt()).isEqualTo(NOW.plusSeconds(300));
        assertThat(afterTelemetry.nextCommandsAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(delays).containsExactly(0L, 0L, 60_000L, 300_000L);
        verify(processor).processCommands();
        verify(processor).sendTelemetry();
    }

    @Test
    void failuresAreRecordedAndStillRescheduled() {
        when(processor.processCommands()).thenReturn(commandFailure("NETWORK_ERROR"));
        when(processor.sendTelemetry()).thenReturn(telemetryFailure("HTTP_503"));
        RuntimeCommandScheduler scheduler = scheduler();
        scheduler.start();
        runScheduled();
        runScheduled();
        Snapshot snapshot = scheduler.snapshot();
        assertThat(snapshot.lastCommands().ok()).isFalse();
        assertThat(snapshot.lastCommands().reason()).isEqualTo("NETWORK_ERROR");
        assertThat(snapshot.lastCommands().skipped()).isZero();
        assertThat(snapshot.lastTelemetry().ok()).isFalse();
        assertThat(snapshot.lastTelemetry().reason()).isEqualTo("HTTP_503");
        assertThat(snapshot.lastTelemetry().health()).isNull();
        assertThat(delays).containsExactly(0L, 0L, 60_000L, 300_000L);
    }

    @Test
    void unexpectedExceptionsAreContainedAsInternalErrors() {
        when(processor.processCommands()).thenThrow(new IllegalStateException("boom"));
        when(processor.sendTelemetry()).thenThrow(new IllegalArgumentException("bad"));
        RuntimeCommandScheduler scheduler = scheduler();
        scheduler.start();
        runScheduled();
        runScheduled();
        Snapshot snapshot = scheduler.snapshot();
        assertThat(snapshot.lastCommands().ok()).isFalse();
        assertThat(snapshot.lastCommands().reason()).isEqualTo("INTERNAL_ERROR:IllegalStateException");
        assertThat(snapshot.lastTelemetry().ok()).isFalse();
        assertThat(snapshot.lastTelemetry().reason()).isEqualTo("INTERNAL_ERROR:IllegalArgumentException");
        assertThat(delays).containsExactly(0L, 0L, 60_000L, 300_000L);
    }

    @Test
    void customIntervalsAreUsedForRescheduling() {
        when(processor.processCommands()).thenReturn(commandSuccess());
        when(processor.sendTelemetry()).thenReturn(telemetrySuccess());
        RuntimeCommandScheduler scheduler = new RuntimeCommandScheduler(
                processor, () -> NOW, Duration.ofSeconds(10), Duration.ofSeconds(20), executor);
        scheduler.start();
        runScheduled();
        runScheduled();
        assertThat(delays).containsExactly(0L, 0L, 10_000L, 20_000L);
        assertThat(scheduler.snapshot().nextCommandsAt()).isEqualTo(NOW.plusSeconds(10));
        assertThat(scheduler.snapshot().nextTelemetryAt()).isEqualTo(NOW.plusSeconds(20));
    }

    @Test
    void stopInterruptsBothStreamsWithoutRescheduling() throws Exception {
        CountDownLatch entered = new CountDownLatch(2);
        CountDownLatch interrupted = new CountDownLatch(2);
        when(processor.processCommands()).thenAnswer(invocation -> {
            entered.countDown();
            try {
                Thread.sleep(10_000L);
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
                interrupted.countDown();
            }
            return commandFailure("NETWORK_ERROR");
        });
        when(processor.sendTelemetry()).thenAnswer(invocation -> {
            entered.countDown();
            try {
                Thread.sleep(10_000L);
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
                interrupted.countDown();
            }
            return telemetryFailure("NETWORK_ERROR");
        });
        RuntimeCommandScheduler scheduler = new RuntimeCommandScheduler(processor, () -> NOW, null, null, null);
        scheduler.start();
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
        scheduler.stop();
        assertThat(interrupted.await(5, TimeUnit.SECONDS)).isTrue();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while ((scheduler.snapshot().commandsInFlight()
                        || scheduler.snapshot().telemetryInFlight()
                        || scheduler.snapshot().lastCommands() == null
                        || scheduler.snapshot().lastTelemetry() == null)
                && System.nanoTime() < deadline) {
            Thread.sleep(20L);
        }
        Snapshot snapshot = scheduler.snapshot();
        assertThat(snapshot.mode()).isEqualTo(Mode.STOPPED);
        assertThat(snapshot.commandsInFlight()).isFalse();
        assertThat(snapshot.telemetryInFlight()).isFalse();
        assertThat(snapshot.nextCommandsAt()).isNull();
        assertThat(snapshot.nextTelemetryAt()).isNull();
        assertThat(snapshot.lastCommands().reason()).isEqualTo("NETWORK_ERROR");
        assertThat(snapshot.lastTelemetry().reason()).isEqualTo("NETWORK_ERROR");
        verify(processor, times(1)).processCommands();
        verify(processor, times(1)).sendTelemetry();
    }

    @Test
    void startIsIdempotentAndARestartAfterStopIsRefused() {
        RuntimeCommandScheduler scheduler = scheduler();
        scheduler.start();
        scheduler.start();
        assertThat(delays).containsExactly(0L, 0L);
        scheduler.stop();
        scheduler.close();
        assertThat(scheduler.snapshot().mode()).isEqualTo(Mode.STOPPED);
        assertThat(scheduler.snapshot().nextCommandsAt()).isNull();
        assertThat(scheduler.snapshot().nextTelemetryAt()).isNull();
        assertThatThrownBy(scheduler::start)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("COMMAND_SCHEDULER_STOPPED");
    }
}
