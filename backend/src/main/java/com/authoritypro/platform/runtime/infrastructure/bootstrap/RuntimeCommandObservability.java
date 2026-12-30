package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ControlCenterProtocol;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Non-secret observability adapter for the inert runtime command and telemetry scheduler
 * (ADR-0038 sections 9 and 19): allowlisted structured log lines, bounded-label Micrometer meters,
 * last-success gauges and a local alert sink. Command ids, payloads, signatures, tokens, key
 * material and cache contents have no channel into this class. It never starts a scheduler, grants
 * a permission or enforces a gate.
 */
public final class RuntimeCommandObservability {
    public static final String LOGGER_NAME = "com.authoritypro.platform.runtime.bootstrap";
    public static final int REPEATED_FAILURES_ALERT = 3;
    public static final Set<String> OUTCOMES = Set.of("ok", "failure");
    public static final Set<String> HEALTHS = Set.of("OK", "DEGRADED");
    public static final String STREAM_COMMANDS = "commands";
    public static final String STREAM_TELEMETRY = "telemetry";
    public static final String ALERT_REVOCATION_PURGE = "REVOCATION_PURGE";
    public static final String ALERT_REPEATED_COMMAND_FAILURES = "REPEATED_COMMAND_FAILURES";
    public static final String ALERT_REPEATED_TELEMETRY_FAILURES = "REPEATED_TELEMETRY_FAILURES";

    private static final Logger LOG = LoggerFactory.getLogger(LOGGER_NAME);
    private static final Pattern REASON =
            Pattern.compile("^(CC\\.[A-Z0-9_]+|INTERNAL_ERROR:[A-Za-z0-9_]{1,64}|[A-Z][A-Z0-9_]{0,63})$");

    public record CommandEvent(
            String outcome, String reason, Integer httpStatus, boolean purged, int pulled, int reported, int skipped) {
        public CommandEvent {
            outcome = OUTCOMES.contains(outcome) ? outcome : "failure";
            reason = normalizeReason(reason);
            httpStatus = httpStatus != null && httpStatus >= 100 && httpStatus <= 599 ? httpStatus : null;
            pulled = Math.max(0, pulled);
            reported = Math.max(0, reported);
            skipped = Math.max(0, skipped);
        }
    }

    public record TelemetryEvent(String outcome, String reason, Integer httpStatus, boolean purged, String health) {
        public TelemetryEvent {
            outcome = OUTCOMES.contains(outcome) ? outcome : "failure";
            reason = normalizeReason(reason);
            httpStatus = httpStatus != null && httpStatus >= 100 && httpStatus <= 599 ? httpStatus : null;
            health = health != null && HEALTHS.contains(health) ? health : null;
        }
    }

    public record Alert(String stream, String kind, String reason, Integer httpStatus, Instant at) {}

    private final MeterRegistry registry;
    private final Consumer<Alert> alertSink;
    private final Supplier<Instant> clock;
    private final AtomicLong lastCommandsSuccessEpoch = new AtomicLong(-1L);
    private final AtomicLong lastTelemetrySuccessEpoch = new AtomicLong(-1L);

    public RuntimeCommandObservability(MeterRegistry registry, Consumer<Alert> alertSink, Supplier<Instant> clock) {
        this.registry = registry;
        this.alertSink = alertSink == null ? alert -> {} : alertSink;
        this.clock = clock == null ? Instant::now : clock;
        if (registry != null) {
            Gauge.builder(
                            "authority.bootstrap.commands.last.success.epoch.seconds",
                            lastCommandsSuccessEpoch,
                            AtomicLong::doubleValue)
                    .register(registry);
            Gauge.builder(
                            "authority.bootstrap.telemetry.last.success.epoch.seconds",
                            lastTelemetrySuccessEpoch,
                            AtomicLong::doubleValue)
                    .register(registry);
        }
    }

    public static RuntimeCommandObservability noop() {
        return new RuntimeCommandObservability(null, null, Instant::now);
    }

    public void recordCommands(CommandEvent event, int consecutiveFailures) {
        CommandEvent safe = event == null ? new CommandEvent("failure", "UNKNOWN", null, false, 0, 0, 0) : event;
        String reasonTag = safe.reason() == null ? "NONE" : safe.reason();
        String httpClass = httpClass(safe.httpStatus());
        LOG.info(
                "bootstrap commands outcome={} reason={} httpStatus={} purged={} pulled={} reported={} skipped={}",
                safe.outcome(),
                reasonTag,
                safe.httpStatus() == null ? "none" : safe.httpStatus(),
                safe.purged(),
                safe.pulled(),
                safe.reported(),
                safe.skipped());
        if (registry != null) {
            Counter.builder("authority.bootstrap.commands.attempts")
                    .tags("result", safe.outcome(), "reason", reasonTag, "http_class", httpClass)
                    .register(registry)
                    .increment();
            if ("failure".equals(safe.outcome())) {
                Counter.builder("authority.bootstrap.commands.failures")
                        .tags("reason", reasonTag, "http_class", httpClass)
                        .register(registry)
                        .increment();
            }
            if ("ok".equals(safe.outcome())) {
                Counter.builder("authority.bootstrap.commands.pulled")
                        .register(registry)
                        .increment(safe.pulled());
                Counter.builder("authority.bootstrap.commands.reported")
                        .register(registry)
                        .increment(safe.reported());
                Counter.builder("authority.bootstrap.commands.skipped")
                        .register(registry)
                        .increment(safe.skipped());
            }
            if (ControlCenterProtocol.PURGE_CODES.contains(reasonTag)) {
                Counter.builder("authority.bootstrap.commands.purges")
                        .tag("code", reasonTag)
                        .register(registry)
                        .increment();
            }
        }
        Instant now = clock.get();
        if ("ok".equals(safe.outcome())) lastCommandsSuccessEpoch.set(now.getEpochSecond());
        if (ControlCenterProtocol.PURGE_CODES.contains(reasonTag)) {
            alert(STREAM_COMMANDS, ALERT_REVOCATION_PURGE, safe.reason(), safe.httpStatus(), now);
        }
        if ("failure".equals(safe.outcome()) && consecutiveFailures == REPEATED_FAILURES_ALERT) {
            alert(STREAM_COMMANDS, ALERT_REPEATED_COMMAND_FAILURES, safe.reason(), safe.httpStatus(), now);
        }
    }

    public void recordTelemetry(TelemetryEvent event, int consecutiveFailures) {
        TelemetryEvent safe = event == null ? new TelemetryEvent("failure", "UNKNOWN", null, false, null) : event;
        String reasonTag = safe.reason() == null ? "NONE" : safe.reason();
        String httpClass = httpClass(safe.httpStatus());
        String healthTag = safe.health() == null ? "NONE" : safe.health();
        LOG.info(
                "bootstrap telemetry outcome={} reason={} httpStatus={} purged={} health={}",
                safe.outcome(),
                reasonTag,
                safe.httpStatus() == null ? "none" : safe.httpStatus(),
                safe.purged(),
                healthTag);
        if (registry != null) {
            Counter.builder("authority.bootstrap.telemetry.attempts")
                    .tags("result", safe.outcome(), "reason", reasonTag, "http_class", httpClass, "health", healthTag)
                    .register(registry)
                    .increment();
            if ("failure".equals(safe.outcome())) {
                Counter.builder("authority.bootstrap.telemetry.failures")
                        .tags("reason", reasonTag, "http_class", httpClass)
                        .register(registry)
                        .increment();
            }
            if (ControlCenterProtocol.PURGE_CODES.contains(reasonTag)) {
                Counter.builder("authority.bootstrap.telemetry.purges")
                        .tag("code", reasonTag)
                        .register(registry)
                        .increment();
            }
        }
        Instant now = clock.get();
        if ("ok".equals(safe.outcome())) lastTelemetrySuccessEpoch.set(now.getEpochSecond());
        if (ControlCenterProtocol.PURGE_CODES.contains(reasonTag)) {
            alert(STREAM_TELEMETRY, ALERT_REVOCATION_PURGE, safe.reason(), safe.httpStatus(), now);
        }
        if ("failure".equals(safe.outcome()) && consecutiveFailures == REPEATED_FAILURES_ALERT) {
            alert(STREAM_TELEMETRY, ALERT_REPEATED_TELEMETRY_FAILURES, safe.reason(), safe.httpStatus(), now);
        }
    }

    public long lastCommandsSuccessEpochSeconds() {
        return lastCommandsSuccessEpoch.get();
    }

    public long lastTelemetrySuccessEpochSeconds() {
        return lastTelemetrySuccessEpoch.get();
    }

    private void alert(String stream, String kind, String reason, Integer httpStatus, Instant now) {
        Alert alert = new Alert(
                stream,
                kind,
                reason,
                httpStatus != null && httpStatus >= 100 && httpStatus <= 599 ? httpStatus : null,
                now);
        LOG.warn(
                "bootstrap alert stream={} kind={} reason={} httpStatus={}",
                alert.stream(),
                alert.kind(),
                alert.reason() == null ? "NONE" : alert.reason(),
                alert.httpStatus() == null ? "none" : alert.httpStatus());
        alertSink.accept(alert);
    }

    private static String httpClass(Integer status) {
        if (status == null) return "none";
        int family = status / 100;
        return family >= 1 && family <= 5 ? family + "xx" : "other";
    }

    private static String normalizeReason(String reason) {
        return reason != null && REASON.matcher(reason).matches() ? reason : (reason == null ? null : "OTHER");
    }
}
