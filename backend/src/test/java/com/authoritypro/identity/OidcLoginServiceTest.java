package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.application.FederatedIdentityStore;
import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.application.OidcLoginService;
import com.authoritypro.platform.identity.application.OidcLoginService.CompletedLogin;
import com.authoritypro.platform.identity.application.OidcLoginService.PendingLogin;
import com.authoritypro.platform.identity.application.OidcProvider;
import com.authoritypro.platform.identity.application.OidcSettings;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OidcLoginServiceTest {
    private static final Instant START = Instant.parse("2026-12-25T10:00:00Z");
    private static final UUID USER = UUID.fromString("11111111-2222-4333-8444-555555555555");

    private static final class MutableClock extends Clock {
        private Instant now = START;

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

    private static final class FakeProvider implements OidcProvider {
        URI authorization = URI.create("https://control.example.test/control/v1/oidc/authorize");
        final List<String> calls = new ArrayList<>();
        VerifiedIdentity identity = new VerifiedIdentity("subject-1", "ada@example.test", "Ada Operator", "refresh-1");
        OidcException failure;

        @Override
        public URI authorizationUri(String state, String nonce, String codeChallenge) {
            calls.add("authorize:" + state + ":" + nonce + ":" + codeChallenge);
            return URI.create(authorization + "?state=" + state + "&nonce=" + nonce + "&challenge=" + codeChallenge);
        }

        @Override
        public VerifiedIdentity exchangeCode(
                String code, String codeVerifier, String redirectUri, String expectedNonce) {
            calls.add("exchange:" + code + ":" + codeVerifier + ":" + redirectUri + ":" + expectedNonce);
            if (failure != null) throw failure;
            return identity;
        }

        @Override
        public void revoke(String refreshToken) {
            calls.add("revoke:" + refreshToken);
        }
    }

    private static final class FakeStore implements FederatedIdentityStore {
        final List<String> calls = new ArrayList<>();
        FederatedUser user = new FederatedUser(USER, "Ada Operator");
        OidcException failure;

        @Override
        public FederatedUser resolveOrLink(String issuer, String subject, String normalizedEmail) {
            calls.add(issuer + "|" + subject + "|" + normalizedEmail);
            if (failure != null) throw failure;
            return user;
        }
    }

    private static OidcSettings settings() {
        return OidcSettings.from(Map.of(
                OidcSettings.ISSUER_ENV,
                "https://control.example.test",
                OidcSettings.CLIENT_ID_ENV,
                "authority-pro-local",
                OidcSettings.CLIENT_SECRET_ENV,
                "client-secret-value",
                OidcSettings.REDIRECT_URI_ENV,
                "https://pro.example.test/api/v1/auth/oidc/callback",
                OidcSettings.WEB_ORIGIN_ENV,
                "https://pro.example.test"));
    }

    @Test
    void refusesToBeginWhenFederationIsDisabled() {
        OidcLoginService service = new OidcLoginService(
                OidcSettings.disabled(), new FakeProvider(), new FakeStore(), Clock.fixed(START, ZoneOffset.UTC));
        assertFalse(service.enabled());
        assertThrows(IllegalStateException.class, () -> service.begin(null));
        assertEquals(
                "OIDC_DISABLED",
                assertThrows(IllegalStateException.class, () -> service.begin(null))
                        .getMessage());
    }

    @Test
    void beginsAHighEntropyPendingTransactionBoundToTheConfiguredRedirect() {
        OidcLoginService service = new OidcLoginService(
                settings(), new FakeProvider(), new FakeStore(), Clock.fixed(START, ZoneOffset.UTC));
        assertTrue(service.enabled());
        PendingLogin first = service.begin(null);
        PendingLogin second = service.begin("/app/tenants");
        assertEquals(43, first.state().length());
        assertEquals(32, first.nonce().length());
        assertEquals(64, first.codeVerifier().length());
        assertTrue(first.codeVerifier().matches("^[A-Za-z0-9\\-._~]{43,128}$"));
        assertEquals("https://pro.example.test/api/v1/auth/oidc/callback", first.redirectUri());
        assertEquals("/app/tenants", first.returnUrl());
        assertEquals(START, first.createdAt());
        assertNotEquals(first.state(), second.state());
        assertNotEquals(first.nonce(), second.nonce());
        assertNotEquals(first.codeVerifier(), second.codeVerifier());
        assertEquals("PendingLogin[redacted]", first.toString());
    }

    @Test
    void buildsTheAuthorizationUriFromThePkceS256Challenge() {
        FakeProvider provider = new FakeProvider();
        OidcLoginService service =
                new OidcLoginService(settings(), provider, new FakeStore(), Clock.fixed(START, ZoneOffset.UTC));
        PendingLogin pending = service.begin("/app/tenants");
        URI uri = service.authorizationUri(pending);
        assertEquals(
                "authorize:" + pending.state() + ":" + pending.nonce() + ":"
                        + OidcLoginService.s256(pending.codeVerifier()),
                provider.calls.get(0));
        assertTrue(uri.toString().contains("challenge=" + OidcLoginService.s256(pending.codeVerifier())));
    }

    @Test
    void matchesTheRfc7636TestVectorForS256() {
        assertEquals(
                "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
                OidcLoginService.s256("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"));
    }

    @Test
    void sanitizesReturnUrlsToTheApplicationAreaOnly() {
        assertEquals("/app/tenants", OidcLoginService.returnUrl(null));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("/admin"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("https://evil.example.test/app"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("//evil.example.test/app"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("/application"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("/app/tenants next"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("/app/tenants\\..\\admin"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("/app/tenants\nX"));
        assertEquals("/app/tenants", OidcLoginService.returnUrl("/app/" + "a".repeat(512)));
        assertEquals("/app", OidcLoginService.returnUrl("/app"));
        assertEquals("/app/tenants?tab=users", OidcLoginService.returnUrl(" /app/tenants?tab=users "));
        assertEquals("/app/tenants", OidcLoginService.returnUrl(""));
    }

    @Test
    void comparesTheCallbackStateInConstantTime() {
        PendingLogin pending = new OidcLoginService(
                        settings(), new FakeProvider(), new FakeStore(), Clock.fixed(START, ZoneOffset.UTC))
                .begin(null);
        assertTrue(OidcLoginService.stateMatches(pending.state(), pending));
        assertFalse(OidcLoginService.stateMatches("other", pending));
        assertFalse(OidcLoginService.stateMatches(null, pending));
        assertFalse(OidcLoginService.stateMatches(pending.state(), null));
    }

    @Test
    void completesALoginAndResolvesTheAccountBySubject() {
        FakeProvider provider = new FakeProvider();
        FakeStore store = new FakeStore();
        OidcLoginService service =
                new OidcLoginService(settings(), provider, store, Clock.fixed(START, ZoneOffset.UTC));
        PendingLogin pending = service.begin("/app/tenants");
        CompletedLogin completed = service.complete(pending, "authorization-code");
        assertEquals(USER, completed.userId());
        assertEquals("Ada Operator", completed.displayName());
        assertEquals("refresh-1", completed.refreshToken());
        assertEquals("CompletedLogin[redacted]", completed.toString());
        assertEquals(
                "exchange:authorization-code:" + pending.codeVerifier() + ":" + pending.redirectUri() + ":"
                        + pending.nonce(),
                provider.calls.get(0));
        assertEquals("https://control.example.test|subject-1|ada@example.test", store.calls.get(0));
    }

    @Test
    void refusesAnExpiredOrMissingPendingTransaction() {
        MutableClock clock = new MutableClock();
        OidcLoginService service = new OidcLoginService(settings(), new FakeProvider(), new FakeStore(), clock);
        PendingLogin pending = service.begin(null);
        clock.advance(OidcLoginService.PENDING_TTL.plusSeconds(1));
        assertEquals(
                OidcException.Kind.PENDING_EXPIRED,
                assertThrows(OidcException.class, () -> service.complete(pending, "code"))
                        .kind());
        assertEquals(
                OidcException.Kind.PENDING_EXPIRED,
                assertThrows(OidcException.class, () -> service.complete(null, "code"))
                        .kind());
    }

    @Test
    void refusesAMissingOversizedOrBlankAuthorizationCodeBeforeCallingTheProvider() {
        FakeProvider provider = new FakeProvider();
        OidcLoginService service =
                new OidcLoginService(settings(), provider, new FakeStore(), Clock.fixed(START, ZoneOffset.UTC));
        PendingLogin pending = service.begin(null);
        for (String code : new String[] {null, " ", "c".repeat(1025)}) {
            OidcException refusal = assertThrows(OidcException.class, () -> service.complete(pending, code));
            assertEquals(OidcException.Kind.PROVIDER_REFUSED, refusal.kind());
        }
        assertTrue(provider.calls.isEmpty());
    }

    @Test
    void propagatesProviderRefusalsAndRejectsIncompleteVerifiedIdentities() {
        FakeProvider provider = new FakeProvider();
        OidcLoginService service =
                new OidcLoginService(settings(), provider, new FakeStore(), Clock.fixed(START, ZoneOffset.UTC));
        PendingLogin pending = service.begin(null);
        provider.failure = OidcException.providerRefused();
        assertEquals(
                OidcException.Kind.PROVIDER_REFUSED,
                assertThrows(OidcException.class, () -> service.complete(pending, "code"))
                        .kind());
        provider.failure = null;
        for (OidcProvider.VerifiedIdentity bad : new OidcProvider.VerifiedIdentity[] {
            null,
            new OidcProvider.VerifiedIdentity(null, "ada@example.test", "Ada", "r"),
            new OidcProvider.VerifiedIdentity(" ", "ada@example.test", "Ada", "r"),
            new OidcProvider.VerifiedIdentity("subject", null, "Ada", "r")
        }) {
            provider.identity = bad;
            assertEquals(
                    OidcException.Kind.TOKEN_INVALID,
                    assertThrows(OidcException.class, () -> service.complete(pending, "code"))
                            .kind());
        }
    }

    @Test
    void propagatesStoreRefusalsAndRefusesAnEmptyResolution() {
        FakeStore store = new FakeStore();
        OidcLoginService service =
                new OidcLoginService(settings(), new FakeProvider(), store, Clock.fixed(START, ZoneOffset.UTC));
        PendingLogin pending = service.begin(null);
        store.failure = OidcException.accountUnlinked();
        assertEquals(
                OidcException.Kind.ACCOUNT_UNLINKED,
                assertThrows(OidcException.class, () -> service.complete(pending, "code"))
                        .kind());
        store.failure = null;
        store.user = null;
        assertEquals(
                OidcException.Kind.STORE_UNAVAILABLE,
                assertThrows(OidcException.class, () -> service.complete(pending, "code"))
                        .kind());
        store.user = new FederatedIdentityStore.FederatedUser(null, "Ada");
        assertEquals(
                OidcException.Kind.STORE_UNAVAILABLE,
                assertThrows(OidcException.class, () -> service.complete(pending, "code"))
                        .kind());
    }

    @Test
    void doesNotKeepTheRefreshTokenInToString() {
        CompletedLogin login = new CompletedLogin(USER, "Ada", "secret-refresh-token");
        assertFalse(login.toString().contains("secret-refresh-token"));
    }
}
