package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.application.OidcProvider;
import com.authoritypro.platform.identity.application.OidcSettings;
import com.authoritypro.platform.identity.infrastructure.oidc.ControlCenterOidcProvider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ControlCenterOidcProviderTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final String CLIENT_ID = "authority-pro-test";
    private static final String CLIENT_SECRET = "test-secret";
    private static final String REDIRECT_URI = "http://127.0.0.1:8080/api/v1/auth/oidc/callback";
    private static final String WEB_ORIGIN = "http://127.0.0.1:4200";
    private static final String NONCE = "expected-nonce";

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-25T10:00:00Z");

        void advance(Duration amount) {
            now = now.plus(amount);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private HttpServer server;
    private String issuer;
    private TestClock clock;
    private KeyPair pair;
    private final AtomicInteger discoveryCalls = new AtomicInteger();
    private final AtomicInteger jwksCalls = new AtomicInteger();
    private final AtomicInteger tokenCalls = new AtomicInteger();
    private final AtomicInteger revokeCalls = new AtomicInteger();
    private final AtomicReference<String> lastTokenAuthorization = new AtomicReference<>();
    private final AtomicReference<String> lastTokenBody = new AtomicReference<>();
    private final AtomicReference<String> lastRevokeBody = new AtomicReference<>();
    private final AtomicReference<String> discoveryIssuerOverride = new AtomicReference<>();
    private final AtomicReference<String> authorizationEndpointOverride = new AtomicReference<>();
    private final AtomicReference<String> revocationEndpointOverride = new AtomicReference<>();
    private final AtomicReference<String> tokenResponseOverride = new AtomicReference<>();
    private volatile int discoveryStatus = 200;
    private volatile int tokenStatus = 200;
    private volatile int revokeStatus = 200;
    private volatile String idTokenNonce = NONCE;

    @BeforeEach
    void startServer() throws Exception {
        pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/control/v1/oidc", this::handle);
        server.start();
        issuer = "http://127.0.0.1:" + server.getAddress().getPort();
        clock = new TestClock();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private OidcSettings settings() {
        return OidcSettings.from(Map.of(
                OidcSettings.ISSUER_ENV,
                issuer,
                OidcSettings.CLIENT_ID_ENV,
                CLIENT_ID,
                OidcSettings.CLIENT_SECRET_ENV,
                CLIENT_SECRET,
                OidcSettings.REDIRECT_URI_ENV,
                REDIRECT_URI,
                OidcSettings.WEB_ORIGIN_ENV,
                WEB_ORIGIN));
    }

    private ControlCenterOidcProvider provider(OidcSettings settings) {
        return new ControlCenterOidcProvider(settings, MAPPER, clock);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        try {
            switch (path) {
                case "/control/v1/oidc/.well-known/openid-configuration" -> {
                    discoveryCalls.incrementAndGet();
                    if (discoveryStatus != 200) {
                        respond(exchange, discoveryStatus, "{}");
                        return;
                    }
                    String discoveredIssuer =
                            discoveryIssuerOverride.get() != null ? discoveryIssuerOverride.get() : issuer;
                    String authorize = authorizationEndpointOverride.get() != null
                            ? authorizationEndpointOverride.get()
                            : issuer + "/control/v1/oidc/authorize";
                    String revoke = revocationEndpointOverride.get() != null
                            ? revocationEndpointOverride.get()
                            : issuer + "/control/v1/oidc/revoke";
                    String document = "{\"issuer\":\"" + discoveredIssuer + "\","
                            + "\"authorization_endpoint\":\"" + authorize + "\","
                            + "\"token_endpoint\":\"" + issuer + "/control/v1/oidc/token\","
                            + "\"jwks_uri\":\"" + issuer + "/control/v1/oidc/jwks\","
                            + (revoke == null ? "" : "\"revocation_endpoint\":\"" + revoke + "\",")
                            + "\"response_types_supported\":[\"code\"],"
                            + "\"id_token_signing_alg_values_supported\":[\"EdDSA\"],"
                            + "\"code_challenge_methods_supported\":[\"S256\"]}";
                    respond(exchange, 200, document);
                }
                case "/control/v1/oidc/jwks" -> {
                    jwksCalls.incrementAndGet();
                    respond(
                            exchange,
                            200,
                            "{\"keys\":[{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"kid\":\"k1\",\"x\":\""
                                    + rawPublicKey(pair.getPublic())
                                    + "\",\"use\":\"sig\",\"alg\":\"EdDSA\"}]}");
                }
                case "/control/v1/oidc/token" -> {
                    tokenCalls.incrementAndGet();
                    lastTokenAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
                    lastTokenBody.set(body);
                    if (tokenResponseOverride.get() != null) {
                        respond(exchange, tokenStatus, tokenResponseOverride.get());
                        return;
                    }
                    if (tokenStatus != 200) {
                        respond(exchange, tokenStatus, "{\"error\":\"invalid_grant\"}");
                        return;
                    }
                    long now = clock.instant().getEpochSecond();
                    String idToken = sign(idClaims(now), "{\"alg\":\"EdDSA\",\"typ\":\"JWT\",\"kid\":\"k1\"}");
                    String accessToken = sign(accessClaims(now), "{\"alg\":\"EdDSA\",\"typ\":\"JWT\",\"kid\":\"k1\"}");
                    String response = "{\"access_token\":\"" + accessToken + "\","
                            + "\"token_type\":\"Bearer\","
                            + "\"expires_in\":300,"
                            + "\"id_token\":\"" + idToken + "\","
                            + "\"refresh_token\":\"refresh-token-1\","
                            + "\"scope\":\"openid profile email offline_access\"}";
                    respond(exchange, 200, response);
                }
                case "/control/v1/oidc/revoke" -> {
                    revokeCalls.incrementAndGet();
                    lastRevokeBody.set(body);
                    respond(exchange, revokeStatus, "{}");
                }
                default -> respond(exchange, 404, "{}");
            }
        } finally {
            exchange.close();
        }
    }

    private String idClaims(long now) {
        return "{\"iss\":\"" + issuer + "\","
                + "\"sub\":\"control-center-subject\","
                + "\"aud\":\"" + CLIENT_ID + "\","
                + "\"azp\":\"" + CLIENT_ID + "\","
                + "\"iat\":" + (now - 5) + ","
                + "\"exp\":" + (now + 300) + ","
                + "\"auth_time\":" + (now - 5) + ","
                + "\"nonce\":\"" + idTokenNonce + "\","
                + "\"name\":\"Ada Operator\","
                + "\"preferred_username\":\"ada@example.test\","
                + "\"email\":\"Ada@Example.Test\","
                + "\"email_verified\":true,"
                + "\"authority_edition\":\"pro\"}";
    }

    private String accessClaims(long now) {
        return "{\"iss\":\"" + issuer + "\","
                + "\"sub\":\"control-center-subject\","
                + "\"aud\":\"authority-control-center\","
                + "\"client_id\":\"" + CLIENT_ID + "\","
                + "\"scope\":\"openid profile email offline_access\","
                + "\"iat\":" + (now - 5) + ","
                + "\"exp\":" + (now + 300) + ","
                + "\"jti\":\"access-token-id\","
                + "\"authority_edition\":\"pro\"}";
    }

    private String sign(String payloadJson, String headerJson) {
        try {
            String signingInput = base64Url(headerJson) + "." + base64Url(payloadJson);
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(pair.getPrivate());
            signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + base64Url(signer.sign());
        } catch (Exception unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static String base64Url(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String rawPublicKey(PublicKey key) {
        byte[] encoded = key.getEncoded();
        byte[] raw = new byte[32];
        System.arraycopy(encoded, encoded.length - 32, raw, 0, 32);
        return base64Url(raw);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @Test
    void buildsTheAuthorizationUriFromDiscoveryWithPkceS256() {
        ControlCenterOidcProvider provider = provider(settings());
        URI uri = provider.authorizationUri("state-1", "nonce-1", "challenge-1");
        String text = uri.toString();
        assertTrue(text.startsWith(issuer + "/control/v1/oidc/authorize?"), text);
        assertTrue(text.contains("response_type=code"));
        assertTrue(text.contains("client_id=" + CLIENT_ID));
        assertTrue(text.contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A8080%2Fapi%2Fv1%2Fauth%2Foidc%2Fcallback"));
        assertTrue(text.contains("scope=openid+profile+email+offline_access"));
        assertTrue(text.contains("state=state-1"));
        assertTrue(text.contains("nonce=nonce-1"));
        assertTrue(text.contains("code_challenge=challenge-1"));
        assertTrue(text.contains("code_challenge_method=S256"));
        provider.authorizationUri("state-2", "nonce-2", "challenge-2");
        assertEquals(1, discoveryCalls.get());
    }

    @Test
    void exchangesTheCodeWithClientBasicAndVerifiesBothTokens() {
        ControlCenterOidcProvider provider = provider(settings());
        OidcProvider.VerifiedIdentity identity = provider.exchangeCode("code-1", "verifier-1", REDIRECT_URI, NONCE);
        assertEquals("control-center-subject", identity.subject());
        assertEquals("ada@example.test", identity.email());
        assertEquals("Ada Operator", identity.name());
        assertEquals("refresh-token-1", identity.refreshToken());
        assertEquals(
                "Basic "
                        + Base64.getEncoder()
                                .encodeToString((CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8)),
                lastTokenAuthorization.get());
        String form = lastTokenBody.get();
        assertTrue(form.contains("grant_type=authorization_code"), form);
        assertTrue(form.contains("code=code-1"), form);
        assertTrue(
                form.contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A8080%2Fapi%2Fv1%2Fauth%2Foidc%2Fcallback"), form);
        assertTrue(form.contains("code_verifier=verifier-1"), form);
        assertTrue(jwksCalls.get() >= 1);
    }

    @Test
    void refusesHttpErrorsAndErrorPayloadsFromTheTokenEndpoint() {
        ControlCenterOidcProvider provider = provider(settings());
        tokenStatus = 400;
        assertEquals(
                OidcException.Kind.PROVIDER_REFUSED,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
        tokenStatus = 200;
        tokenResponseOverride.set("{\"error\":\"invalid_grant\"}");
        assertEquals(
                OidcException.Kind.PROVIDER_REFUSED,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
    }

    @Test
    void refusesTokensWithWrongNonceTokenTypeOrMissingIdToken() {
        ControlCenterOidcProvider provider = provider(settings());
        idTokenNonce = "other-nonce";
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
        idTokenNonce = NONCE;
        tokenResponseOverride.set("{\"access_token\":\"a\",\"token_type\":\"mac\",\"id_token\":\"b\"}");
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
        tokenResponseOverride.set("{\"access_token\":\"a\",\"token_type\":\"Bearer\"}");
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
    }

    @Test
    void refusesDiscoveryErrorsAndEndpointsOutsideTheIssuer() {
        ControlCenterOidcProvider provider = provider(settings());
        discoveryStatus = 500;
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> provider.authorizationUri("s", "n", "c"))
                        .kind());
        discoveryStatus = 200;
        discoveryIssuerOverride.set("https://other.example.test");
        ControlCenterOidcProvider wrongIssuer = provider(settings());
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> wrongIssuer.authorizationUri("s", "n", "c"))
                        .kind());
        discoveryIssuerOverride.set(null);
        for (String endpoint : new String[] {
            "https://evil.example.test/control/v1/oidc/authorize",
            issuer + "/control/v1/oidc/../authorize",
            "http://user@127.0.0.1:" + server.getAddress().getPort() + "/control/v1/oidc/authorize",
            "not a uri"
        }) {
            authorizationEndpointOverride.set(endpoint);
            ControlCenterOidcProvider bad = provider(settings());
            assertEquals(
                    OidcException.Kind.PROVIDER_UNAVAILABLE,
                    assertThrows(OidcException.class, () -> bad.authorizationUri("s", "n", "c"))
                            .kind(),
                    endpoint);
        }
        authorizationEndpointOverride.set(null);
        revocationEndpointOverride.set("https://evil.example.test/revoke");
        ControlCenterOidcProvider badRevoke = provider(settings());
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> badRevoke.authorizationUri("s", "n", "c"))
                        .kind());
    }

    @Test
    void refreshesDiscoveryAfterTenMinutes() {
        ControlCenterOidcProvider provider = provider(settings());
        provider.authorizationUri("s", "n", "c");
        assertEquals(1, discoveryCalls.get());
        clock.advance(Duration.ofMinutes(10));
        provider.authorizationUri("s", "n", "c");
        assertEquals(1, discoveryCalls.get());
        clock.advance(Duration.ofSeconds(1));
        provider.authorizationUri("s", "n", "c");
        assertEquals(2, discoveryCalls.get());
    }

    @Test
    void revokesTheRefreshTokenBestEffort() {
        ControlCenterOidcProvider provider = provider(settings());
        provider.revoke("refresh-token-1");
        assertEquals(1, revokeCalls.get());
        assertEquals("token=refresh-token-1&token_type_hint=refresh_token", lastRevokeBody.get());
        revokeStatus = 500;
        provider.revoke("refresh-token-1");
        assertEquals(2, revokeCalls.get());
        revokeStatus = 200;
        provider.revoke(null);
        provider.revoke(" ");
        assertEquals(2, revokeCalls.get());
    }

    @Test
    void skipsRevocationWithoutARevocationEndpoint() {
        revocationEndpointOverride.set("");
        OidcSettings settings = settings();
        ControlCenterOidcProvider provider = provider(settings);
        provider.revoke("refresh-token-1");
        assertEquals(0, revokeCalls.get());
    }

    @Test
    void refusesOperationsWhenFederationIsDisabled() {
        ControlCenterOidcProvider provider = provider(OidcSettings.disabled());
        assertEquals(
                "OIDC_DISABLED",
                assertThrows(IllegalStateException.class, () -> provider.authorizationUri("s", "n", "c"))
                        .getMessage());
        assertEquals(
                "OIDC_DISABLED",
                assertThrows(
                                IllegalStateException.class,
                                () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .getMessage());
        provider.revoke("refresh-token");
        assertEquals(0, revokeCalls.get());
        assertEquals(0, discoveryCalls.get());
    }

    @Test
    void rejectsAnOversizedOrNonJsonTokenResponse() {
        ControlCenterOidcProvider provider = provider(settings());
        tokenResponseOverride.set("not-json");
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
        tokenResponseOverride.set("{\"padding\":\"" + "a".repeat(70000) + "\"}");
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE))
                        .kind());
    }

    @Test
    void usesTheClientSecretOnlyInTheServerSideBasicHeader() {
        ControlCenterOidcProvider provider = provider(settings());
        URI uri = provider.authorizationUri("s", "n", "c");
        assertFalse(uri.toString().contains(CLIENT_SECRET));
        provider.exchangeCode("code", "verifier", REDIRECT_URI, NONCE);
        assertFalse(lastTokenBody.get().contains(CLIENT_SECRET));
        assertNotNull(lastTokenAuthorization.get());
        assertTrue(lastTokenAuthorization.get().startsWith("Basic "));
    }
}
