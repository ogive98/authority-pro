package com.authoritypro.platform.identity.infrastructure.oidc;

import com.authoritypro.platform.identity.application.FederatedSessionRevoker;
import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.application.OidcProvider;
import com.authoritypro.platform.identity.application.OidcSettings;
import com.authoritypro.platform.identity.domain.OidcTokenRefusedException;
import com.authoritypro.platform.identity.domain.OidcTokenRules;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Confidential OIDC client of the Authority Control Center. Endpoints are taken from the
 * configured issuer's discovery document, never from the request, and every endpoint must stay
 * under that issuer. Client credentials travel only in the server-side Basic header.
 */
public final class ControlCenterOidcProvider implements OidcProvider, FederatedSessionRevoker {
    private static final String DISCOVERY_PATH = "/control/v1/oidc/.well-known/openid-configuration";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration DISCOVERY_TTL = Duration.ofMinutes(10);
    private static final int MAX_RESPONSE_BYTES = 65536;

    private final OidcSettings settings;
    private final JsonMapper mapper;
    private final Clock clock;
    private final HttpClient http;
    private final EdDsaJwtVerifier verifier;
    private volatile Endpoints endpoints;
    private volatile Instant discoveredAt = Instant.EPOCH;

    private record Endpoints(URI authorization, URI token, URI jwks, URI revocation) {}

    public ControlCenterOidcProvider(OidcSettings settings, JsonMapper mapper, Clock clock) {
        this.settings = Objects.requireNonNull(settings, "SETTINGS_REQUIRED");
        this.mapper = Objects.requireNonNull(mapper, "MAPPER_REQUIRED");
        this.clock = Objects.requireNonNull(clock, "CLOCK_REQUIRED");
        this.http = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.verifier = new EdDsaJwtVerifier(this::fetchJwksKeys, mapper, clock);
    }

    @Override
    public URI authorizationUri(String state, String nonce, String codeChallenge) {
        if (!settings.enabled()) throw new IllegalStateException("OIDC_DISABLED");
        URI authorization = endpoints().authorization();
        String query = "response_type=code"
                + "&client_id=" + encode(settings.clientId())
                + "&redirect_uri=" + encode(settings.redirectUri().toString())
                + "&scope=" + encode(OidcSettings.SCOPE)
                + "&state=" + encode(state)
                + "&nonce=" + encode(nonce)
                + "&code_challenge=" + encode(codeChallenge)
                + "&code_challenge_method=S256";
        String base = authorization.toString();
        return URI.create(base + (base.contains("?") ? "&" : "?") + query);
    }

    @Override
    public VerifiedIdentity exchangeCode(String code, String codeVerifier, String redirectUri, String expectedNonce) {
        if (!settings.enabled()) throw new IllegalStateException("OIDC_DISABLED");
        Endpoints current = endpoints();
        String form = "grant_type=authorization_code"
                + "&code=" + encode(code)
                + "&redirect_uri=" + encode(redirectUri)
                + "&code_verifier=" + encode(codeVerifier);
        HttpResponse<byte[]> response = send(HttpRequest.newBuilder(current.token())
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .header("Cache-Control", "no-store")
                .header("Authorization", basicAuthorization())
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build());
        if (response.statusCode() != 200) throw OidcException.providerRefused();
        JsonNode body = readObject(response.body());
        if (body.has("error")) throw OidcException.providerRefused();
        String tokenType = text(body, "token_type");
        String idToken = text(body, "id_token");
        String accessToken = text(body, "access_token");
        if (tokenType == null || !"Bearer".equalsIgnoreCase(tokenType) || idToken == null || accessToken == null) {
            throw OidcException.tokenInvalid();
        }
        Map<String, Object> idClaims = verifier.verify(idToken);
        Map<String, Object> accessClaims = verifier.verify(accessToken);
        Instant now = clock.instant();
        OidcTokenRules.VerifiedIdToken id;
        try {
            id = OidcTokenRules.verifyIdToken(
                    idClaims, settings.issuer(), settings.clientId(), expectedNonce, settings.edition(), now);
            OidcTokenRules.verifyAccessToken(
                    accessClaims,
                    settings.issuer(),
                    settings.audience(),
                    settings.clientId(),
                    id.subject(),
                    settings.edition(),
                    now);
        } catch (OidcTokenRefusedException refused) {
            throw OidcException.tokenInvalid();
        }
        return new VerifiedIdentity(id.subject(), id.email(), id.name(), text(body, "refresh_token"));
    }

    @Override
    public void revoke(String refreshToken) {
        if (!settings.enabled() || refreshToken == null || refreshToken.isBlank()) return;
        try {
            Endpoints current = endpoints();
            if (current.revocation() == null) return;
            String form = "token=" + encode(refreshToken) + "&token_type_hint=refresh_token";
            send(HttpRequest.newBuilder(current.revocation())
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("Accept", "application/json")
                    .header("Cache-Control", "no-store")
                    .header("Authorization", basicAuthorization())
                    .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                    .build());
        } catch (RuntimeException ignored) {
            // Logout stays local even when the provider cannot confirm the revocation.
        }
    }

    private Endpoints endpoints() {
        Endpoints current = endpoints;
        Instant now = clock.instant();
        if (current != null && Duration.between(discoveredAt, now).compareTo(DISCOVERY_TTL) <= 0) return current;
        synchronized (this) {
            Endpoints latest = endpoints;
            Instant moment = clock.instant();
            if (latest != null && Duration.between(discoveredAt, moment).compareTo(DISCOVERY_TTL) <= 0) {
                return latest;
            }
            Endpoints discovered = discover();
            endpoints = discovered;
            discoveredAt = moment;
            return discovered;
        }
    }

    private Endpoints discover() {
        URI discoveryUri = URI.create(settings.issuer() + DISCOVERY_PATH);
        HttpResponse<byte[]> response = send(HttpRequest.newBuilder(discoveryUri)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .GET()
                .build());
        if (response.statusCode() != 200) throw OidcException.providerUnavailable(null);
        JsonNode document = readObject(response.body());
        if (!settings.issuer().equals(text(document, "issuer"))) throw OidcException.providerUnavailable(null);
        URI authorization = endpoint(text(document, "authorization_endpoint"), true);
        URI token = endpoint(text(document, "token_endpoint"), true);
        URI jwks = endpoint(text(document, "jwks_uri"), true);
        URI revocation = endpoint(text(document, "revocation_endpoint"), false);
        return new Endpoints(authorization, token, jwks, revocation);
    }

    private URI endpoint(String raw, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) throw OidcException.providerUnavailable(null);
            return null;
        }
        URI uri;
        try {
            uri = URI.create(raw);
        } catch (IllegalArgumentException malformed) {
            throw OidcException.providerUnavailable(null);
        }
        String prefix = settings.issuer() + "/";
        if (!uri.isAbsolute()
                || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null
                || !uri.normalize().toString().equals(uri.toString())
                || !uri.toString().startsWith(prefix)) {
            throw OidcException.providerUnavailable(null);
        }
        return uri;
    }

    private Map<String, PublicKey> fetchJwksKeys() {
        Endpoints current = endpoints();
        HttpResponse<byte[]> response = send(HttpRequest.newBuilder(current.jwks())
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .GET()
                .build());
        if (response.statusCode() != 200) throw OidcException.providerUnavailable(null);
        try {
            return EdDsaJwtVerifier.parseJwks(mapper.readTree(response.body()));
        } catch (RuntimeException invalid) {
            throw OidcException.providerUnavailable(invalid);
        }
    }

    private HttpResponse<byte[]> send(HttpRequest request) {
        HttpResponse<byte[]> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw OidcException.providerUnavailable(interrupted);
        } catch (IOException | RuntimeException unavailable) {
            throw OidcException.providerUnavailable(unavailable);
        }
        byte[] body = response.body();
        if (body != null && body.length > MAX_RESPONSE_BYTES) throw OidcException.providerUnavailable(null);
        return response;
    }

    private JsonNode readObject(byte[] body) {
        if (body == null || body.length == 0) throw OidcException.providerUnavailable(null);
        try {
            JsonNode node = mapper.readTree(body);
            if (node == null || !node.isObject()) throw OidcException.providerUnavailable(null);
            return node;
        } catch (RuntimeException malformed) {
            throw OidcException.providerUnavailable(malformed);
        }
    }

    private String basicAuthorization() {
        String credentials = settings.clientId() + ":" + settings.clientSecret();
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static String text(JsonNode object, String field) {
        JsonNode value = object.get(field);
        return value != null && value.isString() ? value.asString() : null;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
