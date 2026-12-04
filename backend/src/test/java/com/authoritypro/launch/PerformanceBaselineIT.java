package com.authoritypro.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Skeleton-scope performance smoke: three scenarios on the packaged artifact, no
 * database. Ceilings are deliberately generous so shared CI runners stay stable;
 * the evidence file records the measured values.
 */
class PerformanceBaselineIT {
    private static final Path JAR = Path.of(System.getProperty("skeleton.jar")).toAbsolutePath();
    private static final Path EVIDENCE = Path.of("target", "perf-baseline.json").toAbsolutePath();
    private static final int WARMUP = 20;
    private static final int MEASURED = 200;
    private static final double P95_CEILING_MS = 1_000;
    private static final double P99_CEILING_MS = 2_000;

    @Test
    void skeletonScenariosMeetTheProvisionalLatencyCeilingsAndRecordEvidence() throws Exception {
        try (var reservation = new ServerSocket(8080, 1, InetAddress.getByName("127.0.0.1"))) {
            assertThat(reservation.isBound()).isTrue();
        }
        var run = start();
        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1))
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build()) {
            await().atMost(Duration.ofSeconds(35))
                    .pollInterval(Duration.ofMillis(150))
                    .until(() -> {
                        assertThat(run.process().isAlive())
                                .withFailMessage(() -> readLog(run.log()))
                                .isTrue();
                        try {
                            return get(client, "/actuator/health/liveness").statusCode() == 200;
                        } catch (IOException exception) {
                            return false;
                        }
                    });
            assertThat(get(client, "/actuator/health/liveness").statusCode()).isEqualTo(200);
            get(client, "/actuator/prometheus");
            List<String[]> scenarios = new ArrayList<>();
            for (String[] scenario : List.of(
                    new String[] {"liveness", "/actuator/health/liveness"},
                    new String[] {"readiness", "/actuator/health/readiness"},
                    new String[] {"denied", "/"})) {
                String name = scenario[0];
                String path = scenario[1];
                for (int index = 0; index < WARMUP; index++) get(client, path);
                long[] samples = new long[MEASURED];
                for (int index = 0; index < MEASURED; index++) {
                    long started = System.nanoTime();
                    HttpResponse<String> response = get(client, path);
                    samples[index] = System.nanoTime() - started;
                    assertThat(response.statusCode()).as(name).isIn(200, 403, 503);
                }
                double p50 = percentile(samples, 0.50);
                double p95 = percentile(samples, 0.95);
                double p99 = percentile(samples, 0.99);
                double max = percentile(samples, 1.0);
                assertThat(p95).as(name + " p95").isLessThanOrEqualTo(P95_CEILING_MS);
                assertThat(p99).as(name + " p99").isLessThanOrEqualTo(P99_CEILING_MS);
                scenarios.add(new String[] {
                    name,
                    String.valueOf(p50),
                    String.valueOf(p95),
                    String.valueOf(p99),
                    String.valueOf(max),
                    String.valueOf(MEASURED)
                });
            }
            String scrape = get(client, "/actuator/prometheus").body();
            long instrumented = scrape.lines()
                    .filter((line) -> line.startsWith("authority_http_requests_total{"))
                    .mapToLong(PerformanceBaselineIT::value)
                    .sum();
            long observed = scrape.lines()
                    .filter((line) -> line.startsWith("http_server_requests_seconds_count{"))
                    .mapToLong(PerformanceBaselineIT::value)
                    .sum();
            long heapUsed = scrape.lines()
                    .filter((line) -> line.startsWith("jvm_memory_used_bytes{") && line.contains("area=\"heap\""))
                    .mapToLong(PerformanceBaselineIT::value)
                    .sum();
            // The final scrape is not yet counted when it renders; two earlier requests
            // (await probe and pre-load scrape) are guaranteed beyond the load itself.
            long sent = (long) (WARMUP + MEASURED) * 3 + 2;
            assertThat(instrumented).as("bounded counter total").isGreaterThanOrEqualTo(sent);
            assertThat(observed).as("http.server.requests total").isPositive();
            assertThat(heapUsed).as("heap used bytes").isPositive().isLessThan(256L * 1024 * 1024);
            StringBuilder json = new StringBuilder("{\n  \"date\": \"" + LocalDate.now(ZoneOffset.UTC) + "\",\n");
            json.append("  \"scope\": \"skeleton (no database)\",\n  \"warmup\": ")
                    .append(WARMUP)
                    .append(",\n  \"measured\": ")
                    .append(MEASURED)
                    .append(",\n  \"instrumentedRequests\": ")
                    .append(instrumented)
                    .append(",\n  \"observedHttpServerRequests\": ")
                    .append(observed)
                    .append(",\n  \"heapUsedBytes\": ")
                    .append(heapUsed)
                    .append(",\n  \"scenarios\": {\n");
            for (int index = 0; index < scenarios.size(); index++) {
                String[] row = scenarios.get(index);
                json.append(String.format(
                        Locale.ROOT,
                        "    \"%s\": {\"p50Ms\": %s, \"p95Ms\": %s, \"p99Ms\": %s, \"maxMs\": %s, \"count\": %s}%s%n",
                        row[0],
                        row[1],
                        row[2],
                        row[3],
                        row[4],
                        row[5],
                        index + 1 < scenarios.size() ? "," : ""));
            }
            json.append("  }\n}\n");
            Files.writeString(EVIDENCE, json);
        } finally {
            stop(run.process());
        }
        assertThat(run.process().isAlive())
                .as("The measured process must be stopped")
                .isFalse();
    }

    private static double percentile(long[] values, double fraction) {
        long[] sorted = values.clone();
        Arrays.sort(sorted);
        int index = Math.max(0, (int) Math.ceil(fraction * sorted.length) - 1);
        return Math.round(sorted[index] / 1_000.0) / 1_000.0;
    }

    private static long value(String line) {
        String[] parts = line.split(" ");
        return Math.round(Double.parseDouble(parts[parts.length - 1]));
    }

    private static HttpResponse<String> get(HttpClient client, String path) throws IOException, InterruptedException {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:8080" + path))
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static Run start() throws IOException {
        Path directory = Files.createTempDirectory(Path.of("target"), "perf-").toAbsolutePath();
        Path log = directory.resolve("process.log");
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        var command = new ArrayList<String>();
        command.add(Path.of(System.getProperty("java.home"), "bin", executable).toString());
        command.add("-Xmx256m");
        command.add("-Djava.io.tmpdir=" + directory);
        command.addAll(List.of("-jar", JAR.toString()));
        var builder = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile());
        builder.environment().clear();
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot != null) {
            builder.environment().put("SystemRoot", systemRoot);
        }
        builder.environment().put("AUTHORITY_PRO_MODE", "skeleton-local");
        return new Run(builder.start(), log);
    }

    private static String readLog(Path log) {
        try {
            return Files.readString(log);
        } catch (IOException exception) {
            return "Measured process stopped; test log unavailable";
        }
    }

    private static void stop(Process process) throws InterruptedException {
        process.destroy();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            assertThat(process.destroyForcibly().waitFor(5, TimeUnit.SECONDS))
                    .as("The measured test process must terminate")
                    .isTrue();
        }
    }

    private record Run(Process process, Path log) {}
}
