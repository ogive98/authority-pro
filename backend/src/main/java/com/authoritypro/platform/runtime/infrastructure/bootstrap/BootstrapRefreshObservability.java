package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ControlCenterCrypto;
import com.authoritypro.controlcenter.ControlCenterProtocol;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Non-secret observability adapter for the runtime bootstrap refresh (ADR-0038 section 9): an
 * allowlisted structured log line, bounded-label Micrometer meters, in-memory gauges and a local
 * alert sink. Enrollment tokens, key material, signatures, payloads and cache contents have no
 * channel into this class. It never grants a permission or enforces a gate.
 */
public final class BootstrapRefreshObservability {
    public static final String LOGGER_NAME = "com.authoritypro.platform.runtime.bootstrap";
    public static final int REPEATED_FAILURES_ALERT = 3;
    public static final long OFFLINE_ALERT_SECONDS = 2 * 3600L;
    public static final Set<String> OUTCOMES = Set.of("ok", "failure");
    public static final String ALERT_REVOCATION_PURGE = "REVOCATION_PURGE";
    public static final String ALERT_CLOCK_SKEW = "CLOCK_SKEW";
    public static final String ALERT_KEY_HISTORY = "KEY_HISTORY_UNAVAILABLE";
    public static final String ALERT_REPEATED_FAILURES = "REPEATED_REFRESH_FAILURES";
    public static final String ALERT_OFFLINE_WINDOW = "OFFLINE_WINDOW_BELOW_2H";

    private static final Logger LOG = LoggerFactory.getLogger(LOGGER_NAME);
    private static final Pattern REASON = Pattern.compile("^(CC\\.[A-Z0-9_]+|[A-Z][A-Z0-9_]{0,63})$");
    private static final Pattern TEXT = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:+-]{0,127}$");
    private static final Pattern TIMESTAMP = Pattern.compile("^[0-9T:.+\\-Z]{0,40}$");

    public record Event(
            String outcome,
            String reason,
            Integer httpStatus,
            String installationId,
            String keyId,
            String issuedAt,
            String refreshAfter,
            String offlineCacheUntil) {
        public Event {
            outcome = OUTCOMES.contains(outcome) ? outcome : "failure";
            reason = normalizeReason(reason);
            httpStatus = httpStatus != null && httpStatus >= 100 && httpStatus <= 599 ? httpStatus : null;
            installationId = text(installationId);
            keyId = text(keyId);
            issuedAt = timestamp(issuedAt);
            refreshAfter = timestamp(refreshAfter);
            offlineCacheUntil = timestamp(offlineCacheUntil);
        }
    }

    public record Alert(String kind, String reason, String installationId, String keyId, Instant at) {}

    private final MeterRegistry registry;
    private final Consumer<Alert> alertSink;
    private final Supplier<Instant> clock;
    private final AtomicLong lastSuccessEpoch = new AtomicLong(-1L);
    private final AtomicLong cacheIssuedEpoch = new AtomicLong(-1L);
    private final AtomicLong offlineUntilEpoch = new AtomicLong(-1L);

    public BootstrapRefreshObservability(MeterRegistry registry, Consumer<Alert> alertSink, Supplier<Instant> clock) {
        this.registry = registry;
        this.alertSink = alertSink == null ? alert -> {} : alertSink;
        this.clock = clock == null ? Instant::now : clock;
        if (registry != null) {
            Gauge.builder("authority.bootstrap.cache.age.seconds", this, source -> source.cacheAgeSeconds())
                    .register(registry);
            Gauge.builder(
                            "authority.bootstrap.offline.remaining.seconds",
                            this,
                            BootstrapRefreshObservability::offlineRemainingSeconds)
                    .register(registry);
            Gauge.builder("authority.bootstrap.last.success.epoch.seconds", lastSuccessEpoch, AtomicLong::doubleValue)
                    .register(registry);
        }
    }

    public static BootstrapRefreshObservability noop() {
        return new BootstrapRefreshObservability(null, null, Instant::now);
    }

    public void recordAttempt(Event event, int consecutiveFailures, Long offlineRemainingSeconds) {
        Event safe = event == null ? new Event("failure", "UNKNOWN", null, null, null, null, null, null) : event;
        String reasonTag = safe.reason() == null ? "NONE" : safe.reason();
        String httpClass = httpClass(safe.httpStatus());
        LOG.info(
                "bootstrap refresh outcome={} reason={} httpStatus={} installationId={} keyId={} issuedAt={} refreshAfter={} offlineCacheUntil={}",
                safe.outcome(),
                reasonTag,
                safe.httpStatus() == null ? "none" : safe.httpStatus(),
                safe.installationId() == null ? "none" : safe.installationId(),
                safe.keyId() == null ? "none" : safe.keyId(),
                safe.issuedAt() == null ? "none" : safe.issuedAt(),
                safe.refreshAfter() == null ? "none" : safe.refreshAfter(),
                safe.offlineCacheUntil() == null ? "none" : safe.offlineCacheUntil());
        if (registry != null) {
            Counter.builder("authority.bootstrap.refresh.attempts")
                    .tags("result", safe.outcome(), "reason", reasonTag, "http_class", httpClass)
                    .register(registry)
                    .increment();
            if ("failure".equals(safe.outcome())) {
                Counter.builder("authority.bootstrap.refresh.failures")
                        .tags("reason", reasonTag, "http_class", httpClass)
                        .register(registry)
                        .increment();
            }
            if ("ok".equals(safe.outcome())) {
                keyHistoryCounter("ok");
            } else if (reasonTag.startsWith("KEY_HISTORY")) {
                keyHistoryCounter("failure");
            }
            if (ControlCenterProtocol.PURGE_CODES.contains(reasonTag)) {
                Counter.builder("authority.bootstrap.purges")
                        .tag("code", reasonTag)
                        .register(registry)
                        .increment();
            }
        }
        Instant now = clock.get();
        if ("ok".equals(safe.outcome())) lastSuccessEpoch.set(now.getEpochSecond());
        updateEpoch(cacheIssuedEpoch, safe.issuedAt());
        updateEpoch(offlineUntilEpoch, safe.offlineCacheUntil());
        boolean keyHistoryFailure = "failure".equals(safe.outcome()) && reasonTag.startsWith("KEY_HISTORY");
        if ("failure".equals(safe.outcome()) && ControlCenterProtocol.PURGE_CODES.contains(reasonTag)) {
            alert(ALERT_REVOCATION_PURGE, safe, now);
        }
        if (BootstrapRefreshPolicy.CLOCK_SKEW_REASON.equals(reasonTag)) {
            alert(ALERT_CLOCK_SKEW, safe, now);
        }
        if (keyHistoryFailure) {
            alert(ALERT_KEY_HISTORY, safe, now);
        }
        if ("failure".equals(safe.outcome()) && consecutiveFailures == REPEATED_FAILURES_ALERT) {
            alert(ALERT_REPEATED_FAILURES, safe, now);
        }
        if (offlineRemainingSeconds != null && offlineRemainingSeconds < OFFLINE_ALERT_SECONDS) {
            alert(ALERT_OFFLINE_WINDOW, safe, now);
        }
    }

    public long lastSuccessEpochSeconds() {
        return lastSuccessEpoch.get();
    }

    private void keyHistoryCounter(String result) {
        Counter.builder("authority.bootstrap.key.history")
                .tag("result", result)
                .register(registry)
                .increment();
    }

    private void alert(String kind, Event event, Instant now) {
        Alert alert = new Alert(kind, event.reason(), event.installationId(), event.keyId(), now);
        LOG.warn(
                "bootstrap alert kind={} reason={} installationId={} keyId={}",
                alert.kind(),
                alert.reason() == null ? "NONE" : alert.reason(),
                alert.installationId() == null ? "none" : alert.installationId(),
                alert.keyId() == null ? "none" : alert.keyId());
        alertSink.accept(alert);
    }

    private double cacheAgeSeconds() {
        long issued = cacheIssuedEpoch.get();
        if (issued < 0) return 0d;
        return Math.max(
                0d, Duration.between(Instant.ofEpochSecond(issued), clock.get()).getSeconds());
    }

    private double offlineRemainingSeconds() {
        long until = offlineUntilEpoch.get();
        if (until < 0) return 0d;
        return Math.max(
                0d, Duration.between(clock.get(), Instant.ofEpochSecond(until)).getSeconds());
    }

    private static void updateEpoch(AtomicLong target, String timestamp) {
        Instant parsed = ControlCenterCrypto.instant(timestamp);
        if (parsed != null) target.set(parsed.getEpochSecond());
    }

    private static String httpClass(Integer status) {
        if (status == null) return "none";
        int family = status / 100;
        return family >= 1 && family <= 5 ? family + "xx" : "other";
    }

    private static String normalizeReason(String reason) {
        return reason != null && REASON.matcher(reason).matches() ? reason : (reason == null ? null : "OTHER");
    }

    private static String text(String value) {
        return value != null && TEXT.matcher(value).matches() ? value : (value == null ? null : "invalid");
    }

    private static String timestamp(String value) {
        return value != null && TIMESTAMP.matcher(value).matches() ? value : null;
    }
}
