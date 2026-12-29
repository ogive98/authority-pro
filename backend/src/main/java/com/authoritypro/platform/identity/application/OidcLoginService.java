package com.authoritypro.platform.identity.application;

import com.authoritypro.platform.identity.domain.OidcTokenRules;
import java.io.Serial;
import java.io.Serializable;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;

/**
 * Authorization Code + PKCE S256 login transaction against the Authority Control Center. The
 * pending transaction is short-lived, single-use and bound to the browser session by the caller.
 */
public final class OidcLoginService {
    public static final Duration PENDING_TTL = Duration.ofMinutes(5);
    public static final String DEFAULT_RETURN_URL = "/app/tenants";
    private static final int MAX_RETURN_URL_CHARS = 512;
    private static final int MAX_CODE_CHARS = 1024;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OidcSettings settings;
    private final OidcProvider provider;
    private final FederatedIdentityStore store;
    private final Clock clock;

    public OidcLoginService(OidcSettings settings, OidcProvider provider, FederatedIdentityStore store, Clock clock) {
        this.settings = Objects.requireNonNull(settings, "SETTINGS_REQUIRED");
        this.provider = Objects.requireNonNull(provider, "PROVIDER_REQUIRED");
        this.store = Objects.requireNonNull(store, "STORE_REQUIRED");
        this.clock = Objects.requireNonNull(clock, "CLOCK_REQUIRED");
    }

    public record PendingLogin(
            String state, String nonce, String codeVerifier, String redirectUri, String returnUrl, Instant createdAt)
            implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public String toString() {
            return "PendingLogin[redacted]";
        }
    }

    public record CompletedLogin(UUID userId, String displayName, String refreshToken) {
        @Override
        public String toString() {
            return "CompletedLogin[redacted]";
        }
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public OidcSettings settings() {
        return settings;
    }

    public PendingLogin begin(String rawReturnUrl) {
        if (!settings.enabled()) throw new IllegalStateException("OIDC_DISABLED");
        String verifier = randomToken(48);
        return new PendingLogin(
                randomToken(32),
                randomToken(24),
                verifier,
                settings.redirectUri().toString(),
                returnUrl(rawReturnUrl),
                clock.instant());
    }

    public URI authorizationUri(PendingLogin pending) {
        return provider.authorizationUri(pending.state(), pending.nonce(), s256(pending.codeVerifier()));
    }

    public static boolean stateMatches(String rawState, PendingLogin pending) {
        return pending != null && OidcTokenRules.constantTimeEquals(rawState, pending.state());
    }

    public CompletedLogin complete(PendingLogin pending, String code) {
        if (pending == null) throw OidcException.pendingExpired();
        if (clock.instant().isAfter(pending.createdAt().plus(PENDING_TTL))) throw OidcException.pendingExpired();
        if (code == null || code.isBlank() || code.length() > MAX_CODE_CHARS) {
            throw OidcException.providerRefused();
        }
        OidcProvider.VerifiedIdentity identity =
                provider.exchangeCode(code, pending.codeVerifier(), pending.redirectUri(), pending.nonce());
        if (identity == null
                || identity.subject() == null
                || identity.subject().isBlank()
                || identity.email() == null) {
            throw OidcException.tokenInvalid();
        }
        FederatedIdentityStore.FederatedUser user =
                store.resolveOrLink(settings.issuer(), identity.subject(), identity.email());
        if (user == null || user.userId() == null) throw OidcException.storeUnavailable(null);
        return new CompletedLogin(user.userId(), user.displayName(), identity.refreshToken());
    }

    public static String returnUrl(String raw) {
        if (raw == null || raw.length() > MAX_RETURN_URL_CHARS) return DEFAULT_RETURN_URL;
        String candidate = raw.trim();
        if (!candidate.equals("/app") && !candidate.startsWith("/app/")) return DEFAULT_RETURN_URL;
        for (int index = 0; index < candidate.length(); index++) {
            char character = candidate.charAt(index);
            if (Character.isISOControl(character) || Character.isWhitespace(character) || character == '\\') {
                return DEFAULT_RETURN_URL;
            }
        }
        return candidate;
    }

    public static String s256(String verifier) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256_UNAVAILABLE", unavailable);
        }
    }

    private static String randomToken(int bytes) {
        byte[] material = new byte[bytes];
        RANDOM.nextBytes(material);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(material);
    }
}
