package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshObservability.Event;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability.CommandEvent;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.RuntimeCommandObservability.TelemetryEvent;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class BootstrapAlertRulesMetricsTest {
    @Test
    void bootstrapAlertRulesReferenceFamiliesEmittedByObservabilityAdapters() throws Exception {
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        Instant now = Instant.parse("2026-12-30T10:00:00Z");
        BootstrapRefreshObservability refresh = new BootstrapRefreshObservability(registry, null, () -> now);
        refresh.recordAttempt(
                new Event(
                        "ok",
                        null,
                        200,
                        "installation-1",
                        "cc-key-1",
                        now.minusSeconds(60).toString(),
                        now.plusSeconds(300).toString(),
                        now.plusSeconds(86400).toString()),
                0,
                86400L);
        refresh.recordAttempt(
                new Event("failure", "CC.INSTALLATION_REVOKED", 403, "installation-1", null, null, null, null),
                1,
                3600L);
        refresh.recordAttempt(
                new Event("failure", "KEY_HISTORY_UNAVAILABLE", 500, "installation-1", null, null, null, null),
                2,
                null);
        RuntimeCommandObservability commands = new RuntimeCommandObservability(registry, null, () -> now);
        commands.recordCommands(new CommandEvent("ok", null, 200, false, 1, 1, 0), 0);
        commands.recordCommands(new CommandEvent("failure", "CC.INSTALLATION_REVOKED", 403, true, 0, 0, 0), 1);
        commands.recordTelemetry(new TelemetryEvent("ok", null, 200, false, "OK"), 0);
        commands.recordTelemetry(new TelemetryEvent("failure", "CC.INSTALLATION_REVOKED", 403, true, "DEGRADED"), 1);

        String scrape = registry.scrape();
        String rules = Files.readString(Path.of("..", "deploy", "observability", "prometheus-rules.yml"));
        Pattern family = Pattern.compile("\\bauthority_bootstrap_[a-z0-9_]+\\b");
        Set<String> referenced = new TreeSet<>();
        for (String line : rules.lines()
                .filter((entry) -> entry.strip().startsWith("expr:"))
                .toList()) {
            var matcher = family.matcher(line);
            while (matcher.find()) referenced.add(matcher.group());
        }
        assertThat(referenced).isNotEmpty();
        List<String> missing =
                referenced.stream().filter((name) -> !scrape.contains(name)).toList();
        assertThat(missing)
                .as("Bootstrap rule families absent from observability scrape")
                .isEmpty();
    }
}
