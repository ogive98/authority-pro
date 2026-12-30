package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability.Alert;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability.CommandEvent;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability.TelemetryEvent;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RuntimeCommandObservabilityTest {
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final List<Alert> alerts = new ArrayList<>();
    private final AtomicReference<Instant> clock = new AtomicReference<>(NOW);
    private final RuntimeCommandObservability observability =
            new RuntimeCommandObservability(registry, alerts::add, clock::get);

    private double counter(String name, String... tags) {
        var counter = registry.find(name).tags(tags).counter();
        return counter == null ? 0d : counter.count();
    }

    @Test
    void commandSuccessRecordsBoundedMetricsAndGauges() {
        observability.recordCommands(new CommandEvent("ok", null, null, false, 2, 1, 3), 0);
        assertThat(counter(
                        "authority.bootstrap.commands.attempts",
                        "result",
                        "ok",
                        "reason",
                        "NONE",
                        "http_class",
                        "none"))
                .isEqualTo(1d);
        assertThat(counter("authority.bootstrap.commands.failures")).isZero();
        assertThat(counter("authority.bootstrap.commands.pulled")).isEqualTo(2d);
        assertThat(counter("authority.bootstrap.commands.reported")).isEqualTo(1d);
        assertThat(counter("authority.bootstrap.commands.skipped")).isEqualTo(3d);
        assertThat(observability.lastCommandsSuccessEpochSeconds()).isEqualTo(NOW.getEpochSecond());
        assertThat(observability.lastTelemetrySuccessEpochSeconds()).isEqualTo(-1L);
        assertThat(registry.get("authority.bootstrap.commands.last.success.epoch.seconds")
                        .gauge()
                        .value())
                .isEqualTo((double) NOW.getEpochSecond());
        assertThat(registry.get("authority.bootstrap.telemetry.last.success.epoch.seconds")
                        .gauge()
                        .value())
                .isEqualTo(-1d);
        assertThat(alerts).isEmpty();
    }

    @Test
    void telemetrySuccessRecordsBoundedMetricsAndGauges() {
        observability.recordTelemetry(new TelemetryEvent("ok", null, null, false, "OK"), 0);
        assertThat(counter(
                        "authority.bootstrap.telemetry.attempts",
                        "result",
                        "ok",
                        "reason",
                        "NONE",
                        "http_class",
                        "none",
                        "health",
                        "OK"))
                .isEqualTo(1d);
        assertThat(counter("authority.bootstrap.telemetry.failures")).isZero();
        assertThat(observability.lastTelemetrySuccessEpochSeconds()).isEqualTo(NOW.getEpochSecond());
        assertThat(observability.lastCommandsSuccessEpochSeconds()).isEqualTo(-1L);
        assertThat(registry.get("authority.bootstrap.telemetry.last.success.epoch.seconds")
                        .gauge()
                        .value())
                .isEqualTo((double) NOW.getEpochSecond());
        assertThat(alerts).isEmpty();
    }

    @Test
    void repeatedFailuresAlertPerStream() {
        CommandEvent commandFailure = new CommandEvent("failure", "NETWORK_ERROR", 503, false, 0, 0, 0);
        observability.recordCommands(commandFailure, 1);
        observability.recordCommands(commandFailure, 2);
        assertThat(alerts).isEmpty();
        observability.recordCommands(commandFailure, 3);
        assertThat(counter("authority.bootstrap.commands.failures", "reason", "NETWORK_ERROR", "http_class", "5xx"))
                .isEqualTo(3d);
        assertThat(counter(
                        "authority.bootstrap.commands.attempts",
                        "result",
                        "failure",
                        "reason",
                        "NETWORK_ERROR",
                        "http_class",
                        "5xx"))
                .isEqualTo(3d);
        assertThat(alerts)
                .extracting(Alert::stream, Alert::kind, Alert::reason, Alert::httpStatus, Alert::at)
                .containsExactly(tuple("commands", "REPEATED_COMMAND_FAILURES", "NETWORK_ERROR", 503, NOW));
        alerts.clear();

        TelemetryEvent telemetryFailure = new TelemetryEvent("failure", "HTTP_503", 503, false, null);
        observability.recordTelemetry(telemetryFailure, 1);
        observability.recordTelemetry(telemetryFailure, 2);
        assertThat(alerts).isEmpty();
        observability.recordTelemetry(telemetryFailure, 3);
        assertThat(counter("authority.bootstrap.telemetry.failures", "reason", "HTTP_503", "http_class", "5xx"))
                .isEqualTo(3d);
        assertThat(alerts)
                .extracting(Alert::stream, Alert::kind, Alert::reason)
                .containsExactly(tuple("telemetry", "REPEATED_TELEMETRY_FAILURES", "HTTP_503"));
    }

    @Test
    void revocationPurgeRaisesPurgeCounterAndAlertForBothStreams() {
        observability.recordCommands(new CommandEvent("failure", "CC.INSTALLATION_REVOKED", 403, true, 0, 0, 0), 1);
        assertThat(counter("authority.bootstrap.commands.purges", "code", "CC.INSTALLATION_REVOKED"))
                .isEqualTo(1d);
        observability.recordTelemetry(new TelemetryEvent("failure", "CC.CUSTOMER_INACTIVE", 403, true, null), 1);
        assertThat(counter("authority.bootstrap.telemetry.purges", "code", "CC.CUSTOMER_INACTIVE"))
                .isEqualTo(1d);
        assertThat(alerts)
                .extracting(Alert::stream, Alert::kind, Alert::reason)
                .containsExactly(
                        tuple("commands", "REVOCATION_PURGE", "CC.INSTALLATION_REVOKED"),
                        tuple("telemetry", "REVOCATION_PURGE", "CC.CUSTOMER_INACTIVE"));
    }

    @Test
    void eventsSanitizeUnboundedValuesAndKeepOnlyAllowlistedReasons() {
        CommandEvent sanitized = new CommandEvent("unexpected", "token=abc secret", 42, false, -5, 1000000, -2);
        assertThat(sanitized.outcome()).isEqualTo("failure");
        assertThat(sanitized.reason()).isEqualTo("OTHER");
        assertThat(sanitized.httpStatus()).isNull();
        assertThat(sanitized.pulled()).isZero();
        assertThat(sanitized.reported()).isEqualTo(1000000);
        assertThat(sanitized.skipped()).isZero();
        assertThat(new CommandEvent("failure", "INTERNAL_ERROR:IllegalStateException", null, false, 0, 0, 0).reason())
                .isEqualTo("INTERNAL_ERROR:IllegalStateException");
        assertThat(new CommandEvent("failure", "CC.CUSTOMER_INACTIVE", 403, false, 0, 0, 0).reason())
                .isEqualTo("CC.CUSTOMER_INACTIVE");
        observability.recordCommands(sanitized, 3);
        assertThat(counter("authority.bootstrap.commands.failures", "reason", "OTHER", "http_class", "none"))
                .isEqualTo(1d);
        assertThat(alerts)
                .extracting(Alert::stream, Alert::kind, Alert::reason)
                .containsExactly(tuple("commands", "REPEATED_COMMAND_FAILURES", "OTHER"));
        alerts.clear();
        TelemetryEvent telemetry = new TelemetryEvent("ok", null, 200, false, "secret-health");
        assertThat(telemetry.health()).isNull();
        observability.recordTelemetry(telemetry, 0);
        assertThat(counter(
                        "authority.bootstrap.telemetry.attempts",
                        "result",
                        "ok",
                        "reason",
                        "NONE",
                        "http_class",
                        "2xx",
                        "health",
                        "NONE"))
                .isEqualTo(1d);
        assertThat(alerts).isEmpty();
    }

    @Test
    void noopAcceptsEventsWithoutRegistryOrSink() {
        RuntimeCommandObservability noop = RuntimeCommandObservability.noop();
        noop.recordCommands(null, 3);
        noop.recordTelemetry(null, 3);
        assertThat(noop.lastCommandsSuccessEpochSeconds()).isEqualTo(-1L);
        assertThat(noop.lastTelemetrySuccessEpochSeconds()).isEqualTo(-1L);
        noop.recordCommands(new CommandEvent("ok", null, null, false, 0, 0, 0), 0);
        noop.recordTelemetry(new TelemetryEvent("ok", null, null, false, "OK"), 0);
        assertThat(noop.lastCommandsSuccessEpochSeconds()).isPositive();
        assertThat(noop.lastTelemetrySuccessEpochSeconds()).isPositive();
    }
}
