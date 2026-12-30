package com.authoritypro.controlcenter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reference client for the Control Center runtime bootstrap (L17 / CC-ADR-027): signed refresh,
 * trusted key history, atomic cache and fail-closed offline evaluation. It is a pure library: no
 * Spring bean, no environment or system property read and no wiring into AuthorizationPro gates.
 */
public final class RuntimeBootstrapClient {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final JsonNode EMPTY_OBJECT = MAPPER.readTree("{}");
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "[::1]");

    @FunctionalInterface
    public interface HttpTransport {
        TransportResponse send(HttpRequest request) throws IOException, InterruptedException;
    }

    public record TransportResponse(int status, String body) {}

    public record SignedResponse(int status, JsonNode body) {}

    public record Config(
            URI baseUrl,
            String installationId,
            PrivateKey privateKey,
            Path cachePath,
            ExpectedBinding expected,
            Duration timeout,
            Supplier<Instant> clock,
            HttpTransport transport) {
        public Config {
            baseUrl = normalizeBaseUrl(baseUrl);
            if (installationId == null || installationId.isBlank()) {
                throw new IllegalArgumentException("installationId is required");
            }
            Objects.requireNonNull(privateKey, "privateKey");
            Objects.requireNonNull(cachePath, "cachePath");
            Objects.requireNonNull(expected, "expected");
            timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
            if (timeout.isZero() || timeout.isNegative()) {
                throw new IllegalArgumentException("timeout must be positive");
            }
            clock = clock == null ? Instant::now : clock;
            transport = transport == null ? defaultTransport(timeout) : transport;
        }

        public static Config of(
                URI baseUrl, String installationId, PrivateKey privateKey, Path cachePath, ExpectedBinding expected) {
            return new Config(baseUrl, installationId, privateKey, cachePath, expected, null, null, null);
        }
    }

    private final Config config;

    public RuntimeBootstrapClient(Config config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    public Config config() {
        return config;
    }

    public List<TrustedKey> fetchKeyHistory() {
        try {
            HttpRequest request = HttpRequest.newBuilder(uri(ControlCenterProtocol.KEYS_HISTORY_PATH))
                    .timeout(config.timeout())
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            TransportResponse response = config.transport().send(request);
            if (response.status() < 200 || response.status() >= 300) return null;
            return TrustedKey.parseList(parseJsonOrNull(response.body()));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }

    public SignedResponse signedGet(String path) throws IOException, InterruptedException {
        return signedRequest("GET", path, "");
    }

    /** Signed POST with the exact raw JSON body transmitted (L28 contract). */
    public SignedResponse signedPost(String path, String rawBody) throws IOException, InterruptedException {
        return signedRequest("POST", path, rawBody == null ? "" : rawBody);
    }

    private SignedResponse signedRequest(String method, String path, String rawBody)
            throws IOException, InterruptedException {
        long timestampMs = config.clock().get().toEpochMilli();
        String signature =
                ControlCenterCrypto.signInstallationRequest(config.privateKey(), method, path, timestampMs, rawBody);
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .timeout(config.timeout())
                .header("Accept", "application/json")
                .header("X-Installation-Id", config.installationId())
                .header("X-Request-Timestamp", Long.toString(timestampMs))
                .header("X-Request-Signature", signature);
        if ("GET".equals(method)) {
            builder.GET();
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(rawBody, StandardCharsets.UTF_8));
        }
        TransportResponse response = config.transport().send(builder.build());
        JsonNode parsed = parseJsonOrNull(response.body());
        return new SignedResponse(response.status(), parsed == null ? EMPTY_OBJECT : parsed);
    }

    public RefreshResult refresh() {
        SignedResponse response;
        try {
            response = signedGet(ControlCenterProtocol.BOOTSTRAP_PATH);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return RefreshResult.failure("NETWORK_ERROR", "interrupted", null, false, null);
        } catch (IOException | RuntimeException networkFailure) {
            return RefreshResult.failure("NETWORK_ERROR", message(networkFailure), null, false, null);
        }
        if (response.status() == 403) {
            JsonNode codeNode = response.body().isObject() ? response.body().get("code") : null;
            String code = codeNode != null && codeNode.isString() ? codeNode.asString() : "FORBIDDEN";
            boolean purged = false;
            if (ControlCenterProtocol.PURGE_CODES.contains(code)) {
                try {
                    purgeCache();
                    purged = true;
                } catch (RuntimeException purgeFailure) {
                    purged = false;
                }
            }
            return RefreshResult.failure(code, "", 403, purged, response.body());
        }
        if (response.status() != 200) {
            return RefreshResult.failure("HTTP_" + response.status(), "", response.status(), false, response.body());
        }
        List<TrustedKey> trustedKeys = fetchKeyHistory();
        if (trustedKeys == null) {
            return RefreshResult.failure("KEY_HISTORY_UNAVAILABLE", "", response.status(), false, response.body());
        }
        for (TrustedKey key : trustedKeys) {
            if (key == null || !key.trustAnchor()) {
                return RefreshResult.failure(
                        "KEY_HISTORY_INVALID",
                        key == null ? "null" : key.keyId(),
                        response.status(),
                        false,
                        response.body());
            }
        }
        Instant lastIssuedAt = CacheStore.read(config.cachePath())
                .map(CacheStore.Cache::lastIssuedAt)
                .map(ControlCenterCrypto::instant)
                .orElse(null);
        Instant now = config.clock().get();
        BootstrapVerifier.VerificationResult verified =
                BootstrapVerifier.verify(response.body(), trustedKeys, config.expected(), now, lastIssuedAt);
        if (verified instanceof BootstrapVerifier.Rejected rejected) {
            return RefreshResult.failure(
                    rejected.reason(), rejected.detail(), response.status(), false, response.body());
        }
        BootstrapVerifier.Verified valid = (BootstrapVerifier.Verified) verified;
        String issuedAt = text(valid.payload().get("issuedAt"));
        CacheStore.Cache cache = new CacheStore.Cache(
                ControlCenterProtocol.CACHE_VERSION,
                now.toString(),
                config.expected(),
                trustedKeys,
                issuedAt,
                response.body());
        try {
            CacheStore.writeAtomic(config.cachePath(), cache);
        } catch (IOException writeFailure) {
            return RefreshResult.failure(
                    "CACHE_WRITE_FAILED", message(writeFailure), response.status(), false, response.body());
        }
        return RefreshResult.success(response.body(), valid);
    }

    public OfflineEvaluation evaluateOffline(Instant now) {
        return OfflineEvaluator.evaluate(CacheStore.read(config.cachePath()).orElse(null), config.expected(), now);
    }

    public OfflineEvaluation evaluateOffline() {
        return evaluateOffline(config.clock().get());
    }

    public java.util.Optional<CacheStore.Cache> readCache() {
        return CacheStore.read(config.cachePath());
    }

    public boolean cacheExists() {
        return Files.exists(config.cachePath());
    }

    public void purgeCache() {
        try {
            Files.deleteIfExists(config.cachePath());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    public static boolean needsRefresh(JsonNode payload, Instant now) {
        Instant refreshAfter = ControlCenterCrypto.instant(text(payload == null ? null : payload.get("refreshAfter")));
        return refreshAfter == null || now == null || !now.isBefore(refreshAfter);
    }

    private URI uri(String path) {
        return URI.create(config.baseUrl() + path);
    }

    private static String text(JsonNode value) {
        return value != null && value.isString() ? value.asString() : null;
    }

    private static JsonNode parseJsonOrNull(String body) {
        try {
            JsonNode parsed = MAPPER.readTree(body == null ? "" : body);
            return parsed == null || parsed.isMissingNode() ? null : parsed;
        } catch (RuntimeException invalidJson) {
            return null;
        }
    }

    private static String message(Throwable failure) {
        String message = failure.getMessage();
        return message != null ? message : failure.getClass().getSimpleName();
    }

    private static URI normalizeBaseUrl(URI baseUrl) {
        Objects.requireNonNull(baseUrl, "baseUrl");
        if (baseUrl.getScheme() == null
                || baseUrl.getHost() == null
                || baseUrl.getUserInfo() != null
                || baseUrl.getQuery() != null
                || baseUrl.getFragment() != null) {
            throw new IllegalArgumentException("BASE_URL_INVALID");
        }
        String scheme = baseUrl.getScheme().toLowerCase(Locale.ROOT);
        String host = baseUrl.getHost().toLowerCase(Locale.ROOT);
        boolean local = LOCAL_HOSTS.contains(host);
        if (!"https".equals(scheme) && !("http".equals(scheme) && local)) {
            throw new IllegalArgumentException("BASE_URL_INSECURE");
        }
        if (baseUrl.getPort() == 0) throw new IllegalArgumentException("BASE_URL_INVALID");
        String normalized = baseUrl.toString().replaceAll("/+$", "");
        return URI.create(normalized);
    }

    private static HttpTransport defaultTransport(Duration timeout) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return request -> {
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new TransportResponse(response.statusCode(), response.body());
        };
    }
}
