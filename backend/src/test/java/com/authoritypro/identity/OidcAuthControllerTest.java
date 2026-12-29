package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.authoritypro.platform.identity.application.FederatedIdentityStore;
import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.application.OidcLoginService;
import com.authoritypro.platform.identity.application.OidcLoginService.PendingLogin;
import com.authoritypro.platform.identity.application.OidcProvider;
import com.authoritypro.platform.identity.application.OidcSettings;
import com.authoritypro.platform.identity.application.SessionLimiter;
import com.authoritypro.platform.identity.infrastructure.http.AuthProblems;
import com.authoritypro.platform.identity.infrastructure.http.OidcAuthController;
import com.authoritypro.platform.identity.infrastructure.http.OidcSessionAttributes;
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
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class OidcAuthControllerTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Instant START = Instant.parse("2026-12-25T10:00:00Z");
    private static final UUID USER = UUID.fromString("11111111-2222-4333-8444-555555555555");
    private static final String WEB_ORIGIN = "https://pro.example.test";

    private static final class TestClock extends Clock {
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
        final List<String> calls = new ArrayList<>();
        RuntimeException failure;
        boolean authorizationFailure;
        VerifiedIdentity identity = new VerifiedIdentity("subject-1", "ada@example.test", "Ada Operator", "refresh-1");

        @Override
        public URI authorizationUri(String state, String nonce, String codeChallenge) {
            calls.add(state + "|" + nonce + "|" + codeChallenge);
            if (authorizationFailure) throw OidcException.providerUnavailable(null);
            return URI.create("https://control.example.test/control/v1/oidc/authorize?state=" + state);
        }

        @Override
        public VerifiedIdentity exchangeCode(
                String code, String codeVerifier, String redirectUri, String expectedNonce) {
            calls.add(code + "|" + codeVerifier + "|" + redirectUri + "|" + expectedNonce);
            if (failure != null) throw failure;
            return identity;
        }

        @Override
        public void revoke(String refreshToken) {}
    }

    private static final class FakeStore implements FederatedIdentityStore {
        RuntimeException failure;
        FederatedUser user = new FederatedUser(USER, "Ada Operator");

        @Override
        public FederatedUser resolveOrLink(String issuer, String subject, String normalizedEmail) {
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
                WEB_ORIGIN));
    }

    private static final class Fixture {
        final TestClock clock = new TestClock();
        final FakeProvider provider = new FakeProvider();
        final FakeStore store = new FakeStore();
        final List<String> limited = new ArrayList<>();
        RuntimeException limiterFailure;
        OidcSettings settings = settings();
        OidcLoginService service;

        Fixture() {
            build();
        }

        void build() {
            service = new OidcLoginService(settings, provider, store, clock);
        }

        MockMvc mvc() {
            SessionLimiter limiter = userId -> {
                if (limiterFailure != null) throw limiterFailure;
                limited.add(userId);
            };
            OidcAuthController controller = new OidcAuthController(
                    service, limiter, new HttpSessionSecurityContextRepository(), new AuthProblems(MAPPER));
            return MockMvcBuilders.standaloneSetup(controller)
                    .setMessageConverters(new JacksonJsonHttpMessageConverter(MAPPER))
                    .build();
        }

        PendingLogin pendingIn(MockHttpSession session, String returnUrl) {
            PendingLogin pending = service.begin(returnUrl);
            session.setAttribute(OidcSessionAttributes.PENDING, pending);
            return pending;
        }
    }

    @Test
    void reportsAvailabilityWithNoStore() throws Exception {
        Fixture fixture = new Fixture();
        MvcResult enabled = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/availability"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(enabled.getResponse().getContentAsString().contains("\"enabled\":true"));
        assertFalse(enabled.getResponse().getHeaders("Cache-Control").isEmpty());
        Fixture disabled = new Fixture();
        disabled.settings = OidcSettings.disabled();
        disabled.build();
        MvcResult result = disabled.mvc()
                .perform(get("/api/v1/auth/oidc/availability"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(result.getResponse().getContentAsString().contains("\"enabled\":false"));
    }

    @Test
    void startRedirectsToTheProviderAndStoresTheSinglePendingTransaction() throws Exception {
        Fixture fixture = new Fixture();
        MvcResult result = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/start").param("returnUrl", "/app/tenants?tab=users"))
                .andExpect(status().isFound())
                .andReturn();
        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        assertTrue(location.startsWith("https://control.example.test/control/v1/oidc/authorize?state="), location);
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        Object pending = session.getAttribute(OidcSessionAttributes.PENDING);
        assertTrue(pending instanceof PendingLogin);
        assertEquals("/app/tenants?tab=users", ((PendingLogin) pending).returnUrl());
        assertTrue(location.endsWith("state=" + ((PendingLogin) pending).state()));
        assertTrue(result.getResponse().getHeader("Cache-Control").contains("no-store"));
    }

    @Test
    void startRefusesUnavailableOrDisabledFederation() throws Exception {
        Fixture disabled = new Fixture();
        disabled.settings = OidcSettings.disabled();
        disabled.build();
        assertProblem(disabled.mvc(), "/api/v1/auth/oidc/start", 503, "OIDC_UNAVAILABLE");
        Fixture failing = new Fixture();
        failing.provider.authorizationFailure = true;
        assertProblem(failing.mvc(), "/api/v1/auth/oidc/start", 503, "OIDC_UNAVAILABLE");
        assertNull(failing.mvc()
                .perform(get("/api/v1/auth/oidc/start"))
                .andReturn()
                .getRequest()
                .getSession(false));
    }

    @Test
    void callbackCompletesTheLoginStartsTheSessionAndRedirectsToTheWebOrigin() throws Exception {
        Fixture fixture = new Fixture();
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();
        PendingLogin pending = fixture.pendingIn(session, "/app/tenants?tab=users");
        MvcResult result = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "authorization-code")
                        .param("state", pending.state()))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(WEB_ORIGIN + "/app/tenants?tab=users", result.getResponse().getHeader("Location"));
        assertTrue(result.getResponse().getHeader("Cache-Control").contains("no-store"));
        assertNotEquals(before, session.getId());
        assertNull(session.getAttribute(OidcSessionAttributes.PENDING));
        assertEquals("refresh-1", session.getAttribute(OidcSessionAttributes.REFRESH_TOKEN));
        SecurityContext saved = (SecurityContext)
                session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertNotNull(saved);
        assertEquals(USER.toString(), saved.getAuthentication().getName());
        assertTrue(saved.getAuthentication().isAuthenticated());
        assertEquals(USER.toString(), session.getAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME));
        assertEquals(List.of(USER.toString()), fixture.limited);
        assertEquals(1, fixture.provider.calls.size());
        assertTrue(fixture.provider.calls.get(0).startsWith("authorization-code|"));
    }

    @Test
    void callbackConsumesThePendingTransactionOnlyOnce() throws Exception {
        Fixture fixture = new Fixture();
        MockHttpSession session = new MockHttpSession();
        PendingLogin pending = fixture.pendingIn(session, null);
        fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "authorization-code")
                        .param("state", pending.state()))
                .andExpect(status().isFound());
        MvcResult replay = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "authorization-code")
                        .param("state", pending.state()))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(
                WEB_ORIGIN + "/login?oidcError=expired", replay.getResponse().getHeader("Location"));
        assertEquals(1, fixture.provider.calls.size());
    }

    @Test
    void callbackWithoutPendingOrWithMismatchedStateRedirectsToTheLoginError() throws Exception {
        Fixture fixture = new Fixture();
        MvcResult noPending = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback").param("code", "code").param("state", "state"))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(
                WEB_ORIGIN + "/login?oidcError=expired", noPending.getResponse().getHeader("Location"));
        MockHttpSession session = new MockHttpSession();
        PendingLogin pending = fixture.pendingIn(session, "/app/tenants");
        MvcResult mismatch = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "code")
                        .param("state", "wrong-state"))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(
                WEB_ORIGIN + "/login?oidcError=state", mismatch.getResponse().getHeader("Location"));
        assertNull(session.getAttribute(OidcSessionAttributes.PENDING));
        assertEquals(List.of(), fixture.provider.calls);
    }

    @Test
    void callbackMapsAProviderErrorParameterAndKeepsTheReturnUrl() throws Exception {
        Fixture fixture = new Fixture();
        MockHttpSession session = new MockHttpSession();
        fixture.pendingIn(session, "/app/tenants?tab=users");
        MvcResult result = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("error", "access_denied")
                        .param("state", "ignored"))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(
                WEB_ORIGIN + "/login?oidcError=provider&returnUrl=%2Fapp%2Ftenants%3Ftab%3Dusers",
                result.getResponse().getHeader("Location"));
        assertNull(session.getAttribute(OidcSessionAttributes.PENDING));
        assertEquals(List.of(), fixture.provider.calls);
    }

    @Test
    void callbackMapsExpiredPendingTransactions() throws Exception {
        Fixture fixture = new Fixture();
        MockHttpSession session = new MockHttpSession();
        PendingLogin pending = fixture.pendingIn(session, null);
        fixture.clock.advance(OidcLoginService.PENDING_TTL.plusSeconds(1));
        MvcResult result = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "code")
                        .param("state", pending.state()))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(
                WEB_ORIGIN + "/login?oidcError=expired&returnUrl=%2Fapp%2Ftenants",
                result.getResponse().getHeader("Location"));
    }

    @Test
    void callbackMapsEveryProviderAndAccountRefusalWithoutLeakingDetails() throws Exception {
        assertMapped(OidcException.providerRefused(), true, "provider");
        assertMapped(OidcException.tokenInvalid(), true, "provider");
        assertMapped(OidcException.accountUnlinked(), false, "unlinked");
        assertMapped(OidcException.accountDisabled(), false, "locked");
        assertMapped(OidcException.accountConflict(), false, "conflict");
        assertMapped(OidcException.providerUnavailable(null), true, "unavailable");
        assertMapped(OidcException.storeUnavailable(null), false, "unavailable");
    }

    @Test
    void callbackMapsUnexpectedRuntimeFailuresToUnavailable() throws Exception {
        Fixture fixture = new Fixture();
        fixture.store.failure = new IllegalStateException("private-provider-payload");
        MockHttpSession session = new MockHttpSession();
        PendingLogin pending = fixture.pendingIn(session, "/app/tenants");
        MvcResult result = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "code")
                        .param("state", pending.state()))
                .andExpect(status().isFound())
                .andReturn();
        String location = result.getResponse().getHeader("Location");
        assertEquals(WEB_ORIGIN + "/login?oidcError=unavailable&returnUrl=%2Fapp%2Ftenants", location);
        assertFalse(location.contains("private-provider-payload"));
        Fixture limiter = new Fixture();
        limiter.limiterFailure = new IllegalStateException("store down");
        MockHttpSession second = new MockHttpSession();
        PendingLogin secondPending = limiter.pendingIn(second, null);
        MvcResult limited = limiter.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(second)
                        .param("code", "code")
                        .param("state", secondPending.state()))
                .andExpect(status().isFound())
                .andReturn();
        assertEquals(
                WEB_ORIGIN + "/login?oidcError=unavailable&returnUrl=%2Fapp%2Ftenants",
                limited.getResponse().getHeader("Location"));
    }

    @Test
    void callbackRefusesWhenFederationIsDisabled() throws Exception {
        Fixture fixture = new Fixture();
        fixture.settings = OidcSettings.disabled();
        fixture.build();
        assertProblem(fixture.mvc(), "/api/v1/auth/oidc/callback", 503, "OIDC_UNAVAILABLE");
    }

    private void assertMapped(OidcException failure, boolean fromProvider, String expectedCode) throws Exception {
        Fixture fixture = new Fixture();
        if (fromProvider) fixture.provider.failure = failure;
        else fixture.store.failure = failure;
        MockHttpSession session = new MockHttpSession();
        PendingLogin pending = fixture.pendingIn(session, "/app/tenants");
        MvcResult result = fixture.mvc()
                .perform(get("/api/v1/auth/oidc/callback")
                        .session(session)
                        .param("code", "code")
                        .param("state", pending.state()))
                .andExpect(status().isFound())
                .andReturn();
        String location = result.getResponse().getHeader("Location");
        assertTrue(location.startsWith(WEB_ORIGIN + "/login?oidcError=" + expectedCode), location);
        assertFalse(location.contains(failure.kind().name()), location);
    }

    private static void assertProblem(MockMvc mvc, String path, int expectedStatus, String code) throws Exception {
        MvcResult result = mvc.perform(get(path)).andReturn();
        assertEquals(expectedStatus, result.getResponse().getStatus());
        assertTrue(result.getResponse().getContentType().startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE));
        String body = result.getResponse().getContentAsString();
        assertTrue(body.contains(code), body);
    }
}
