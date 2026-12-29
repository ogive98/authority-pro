package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability.Alert;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability.Event;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class BootstrapRefreshObservabilityTest {
    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final List<Alert> alerts = new ArrayList<>();
    private final AtomicReference<Instant> clock = new AtomicReference<>(NOW);
    private final BootstrapRefreshObservability observability =
            new BootstrapRefreshObservability(registry, alerts::add, clock::get);

    private static Event okEvent() {
        return new Event(
                "ok",
                null,
                200,
                "installation-1",
                "cc-key-1",
                NOW.minusSeconds(100).toString(),
                NOW.plusSeconds(300).toString(),
                NOW.plusSeconds(86400).toString());
    }

    private double counter(String name, String... tags) {
        var counter = registry.find(name).tags(tags).counter();
        return counter == null ? 0d : counter.count();
    }

    @Test
    void successRecordsBoundedMetricsGaugesAndStructuredEvent() {
        observability.recordAttempt(okEvent(), 0, 86400L);
        assertThat(counter(
                        "authority.bootstrap.refresh.attempts", "result", "ok", "reason", "NONE", "http_class", "2xx"))
                .isEqualTo(1d);
        assertThat(counter("authority.bootstrap.refresh.failures")).isZero();
        assertThat(counter("authority.bootstrap.key.history", "result", "ok")).isEqualTo(1d);
        assertThat(observability.lastSuccessEpochSeconds()).isEqualTo(NOW.getEpochSecond());
        assertThat(registry.get("authority.bootstrap.last.success.epoch.seconds")
                        .gauge()
                        .value())
                .isEqualTo((double) NOW.getEpochSecond());
        assertThat(registry.get("authority.bootstrap.cache.age.seconds").gauge().value())
                .isEqualTo(100d);
        assertThat(registry.get("authority.bootstrap.offline.remaining.seconds")
                        .gauge()
                        .value())
                .isEqualTo(86400d);
        assertThat(alerts).isEmpty();
        clock.set(NOW.plusSeconds(50));
        assertThat(registry.get("authority.bootstrap.cache.age.seconds").gauge().value())
                .isEqualTo(150d);
    }

    @Test
    void failureCountsAttemptsAndFailuresAndAlertsOnRepeatedFailures() {
        Event failure = new Event("failure", "NETWORK_ERROR", null, "installation-1", null, null, null, null);
        observability.recordAttempt(failure, 1, null);
        observability.recordAttempt(failure, 2, null);
        assertThat(alerts).isEmpty();
        observability.recordAttempt(failure, 3, null);
        assertThat(counter("authority.bootstrap.refresh.failures", "reason", "NETWORK_ERROR", "http_class", "none"))
                .isEqualTo(3d);
        assertThat(counter(
                        "authority.bootstrap.refresh.attempts",
                        "result",
                        "failure",
                        "reason",
                        "NETWORK_ERROR",
                        "http_class",
                        "none"))
                .isEqualTo(3d);
        assertThat(alerts)
                .extracting(Alert::kind)
                .containsExactly(BootstrapRefreshObservability.ALERT_REPEATED_FAILURES);
        observability.recordAttempt(failure, 4, null);
        assertThat(alerts).hasSize(1);
    }

    @Test
    void revocationPurgeClockSkewKeyHistoryAndOfflineWindowRaiseAlerts() {
        observability.recordAttempt(
                new Event("failure", "CC.INSTALLATION_REVOKED", 403, "installation-1", null, null, null, null),
                1,
                3600L);
        assertThat(counter("authority.bootstrap.purges", "code", "CC.INSTALLATION_REVOKED"))
                .isEqualTo(1d);
        assertThat(alerts)
                .extracting(Alert::kind)
                .containsExactly(
                        BootstrapRefreshObservability.ALERT_REVOCATION_PURGE,
                        BootstrapRefreshObservability.ALERT_OFFLINE_WINDOW);
        alerts.clear();
        observability.recordAttempt(
                new Event("failure", "CC.SIGNATURE_TIMESTAMP_SKEW", 403, "installation-1", null, null, null, null),
                2,
                null);
        observability.recordAttempt(
                new Event("failure", "KEY_HISTORY_UNAVAILABLE", 500, "installation-1", null, null, null, null),
                1,
                null);
        assertThat(counter("authority.bootstrap.key.history", "result", "failure"))
                .isEqualTo(1d);
        assertThat(alerts)
                .extracting(Alert::kind)
                .containsExactly(
                        BootstrapRefreshObservability.ALERT_CLOCK_SKEW,
                        BootstrapRefreshObservability.ALERT_KEY_HISTORY);
        alerts.clear();
        observability.recordAttempt(okEvent(), 0, 7200L);
        assertThat(alerts).isEmpty();
        observability.recordAttempt(okEvent(), 0, 7199L);
        assertThat(alerts).extracting(Alert::kind).containsExactly(BootstrapRefreshObservability.ALERT_OFFLINE_WINDOW);
    }

    @Test
    void eventSanitizesUnboundedOrForeignValuesAndNeverCarriesPayloads() {
        Event event = new Event(
                "unexpected",
                "token=abc secret",
                42,
                "bad id with secret",
                "key\nwith-newline",
                "not-a-timestamp",
                NOW.toString(),
                "x".repeat(500));
        assertThat(event.outcome()).isEqualTo("failure");
        assertThat(event.reason()).isEqualTo("OTHER");
        assertThat(event.httpStatus()).isNull();
        assertThat(event.installationId()).isEqualTo("invalid");
        assertThat(event.keyId()).isEqualTo("invalid");
        assertThat(event.issuedAt()).isNull();
        assertThat(event.refreshAfter()).isEqualTo(NOW.toString());
        assertThat(event.offlineCacheUntil()).isNull();
        Event ccReason =
                new Event("failure", "CC.CUSTOMER_INACTIVE", 403, "installation-1", "cc-key-1", null, null, null);
        assertThat(ccReason.reason()).isEqualTo("CC.CUSTOMER_INACTIVE");
        observability.recordAttempt(event, 3, null);
        assertThat(counter("authority.bootstrap.refresh.failures", "reason", "OTHER", "http_class", "none"))
                .isEqualTo(1d);
        assertThat(alerts)
                .extracting(Alert::kind)
                .containsExactly(BootstrapRefreshObservability.ALERT_REPEATED_FAILURES);
        assertThat(alerts.get(0).reason()).isEqualTo("OTHER");
    }

    @Test
    void noopAcceptsAttemptsWithoutRegistryOrSink() {
        BootstrapRefreshObservability noop = BootstrapRefreshObservability.noop();
        noop.recordAttempt(new Event("failure", "NETWORK_ERROR", null, null, null, null, null, null), 1, null);
        assertThat(noop.lastSuccessEpochSeconds()).isEqualTo(-1L);
        noop.recordAttempt(okEvent(), 0, 10L);
        assertThat(noop.lastSuccessEpochSeconds()).isPositive();
        noop.recordAttempt(null, 3, null);
    }
}
