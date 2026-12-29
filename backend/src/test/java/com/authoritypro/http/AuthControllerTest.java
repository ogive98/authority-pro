package com.authoritypro.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.authoritypro.platform.identity.application.AuthenticationService;
import com.authoritypro.platform.identity.application.CredentialReader;
import com.authoritypro.platform.identity.application.FederatedSessionRevoker;
import com.authoritypro.platform.identity.application.IdentityAccessException;
import com.authoritypro.platform.identity.application.OwnProfile;
import com.authoritypro.platform.identity.application.OwnProfileReader;
import com.authoritypro.platform.identity.application.SessionDirectory;
import com.authoritypro.platform.identity.application.SessionDirectory.Inventory;
import com.authoritypro.platform.identity.application.SessionDirectory.Outcome;
import com.authoritypro.platform.identity.application.SessionDirectory.Summary;
import com.authoritypro.platform.identity.application.SessionLimiter;
import com.authoritypro.platform.identity.application.SessionRevocation;
import com.authoritypro.platform.identity.domain.InMemoryLoginThrottle;
import com.authoritypro.platform.identity.domain.LoginThrottle;
import com.authoritypro.platform.identity.domain.PasswordVerifier;
import com.authoritypro.platform.identity.infrastructure.http.AuthController;
import com.authoritypro.platform.identity.infrastructure.http.AuthProblems;
import com.authoritypro.platform.identity.infrastructure.http.OidcSessionAttributes;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class AuthControllerTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final String PASSWORD = "correct-password";
    private static final Instant NOW = Instant.parse("2026-11-23T10:00:00Z");
    private static final UUID USER = UUID.randomUUID();
    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID COMPANY = UUID.randomUUID();

    private final PasswordVerifier verifier = (raw, encoded) -> encoded != null && PASSWORD.equals(new String(raw));
    private final HttpSessionSecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();
    private final CookieCsrfTokenRepository csrfRepository = csrfRepository();
    private final AuthProblems problems = new AuthProblems(MAPPER);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private static CookieCsrfTokenRepository csrfRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> cookie.httpOnly(false).sameSite("Lax"));
        return repository;
    }

    private MockMvc mvc() {
        return mvc(userId -> userId.equals(USER)
                ? Optional.of(new OwnProfile(
                        USER,
                        "Operator",
                        "operator",
                        List.of(new OwnProfile.Membership(
                                TENANT,
                                "Tenant A",
                                List.of("TENANT_OWNER"),
                                List.of(new OwnProfile.Company(COMPANY, "Company A"))))))
                : Optional.empty());
    }

    private MockMvc mvc(OwnProfileReader profiles) {
        return mvc(profiles, (userId, currentSessionId) -> 0);
    }

    private MockMvc mvc(OwnProfileReader profiles, SessionRevocation revocations) {
        return mvc(profiles, revocations, emptyDirectory());
    }

    private MockMvc mvc(OwnProfileReader profiles, SessionRevocation revocations, SessionDirectory directory) {
        return mvc(profiles, revocations, directory, token -> {});
    }

    private MockMvc mvc(
            OwnProfileReader profiles,
            SessionRevocation revocations,
            SessionDirectory directory,
            FederatedSessionRevoker federatedRevoker) {
        CredentialReader credentials = login -> "operator".equals(login)
                ? Optional.of(new CredentialReader.Credential(USER, "Operator", true, "stored-hash", "bcrypt"))
                : Optional.empty();
        SessionLimiter sessions = userId -> {};
        AuthController controller = new AuthController(
                new AuthenticationService(
                        credentials, verifier, new InMemoryLoginThrottle(), Clock.fixed(NOW, ZoneOffset.UTC)),
                profiles,
                sessions,
                revocations,
                directory,
                contextRepository,
                csrfRepository,
                problems,
                Clock.fixed(NOW, ZoneOffset.UTC),
                federatedRevoker);
        return MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new JacksonJsonHttpMessageConverter(MAPPER))
                .build();
    }

    private MockMvc mvcWithRevoker(FederatedSessionRevoker federatedRevoker) {
        return mvc(
                userId -> Optional.of(new OwnProfile(
                        USER,
                        "Operator",
                        "operator",
                        List.of(new OwnProfile.Membership(
                                TENANT,
                                "Tenant A",
                                List.of("TENANT_OWNER"),
                                List.of(new OwnProfile.Company(COMPANY, "Company A")))))),
                (userId, currentSessionId) -> 0,
                emptyDirectory(),
                federatedRevoker);
    }

    private static String body(String login, String password) {
        return "{\"login\":\"" + login + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void csrfEndpointReturns204WithAReadableCookieAndNoSession() throws Exception {
        MvcResult result = mvc().perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie);
        assertFalse(cookie.isHttpOnly());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
        assertEquals("/", cookie.getPath());
        assertNull(result.getRequest().getSession(false));
    }

    @Test
    void loginRotatesTheSessionAndStoresOnlyTheInternalUser() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();
        mvc().perform(post("/api/v1/auth/login")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Operator", PASSWORD)))
                .andExpect(status().isNoContent());
        assertNotEquals(before, session.getId());
        SecurityContext saved = (SecurityContext)
                session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertNotNull(saved);
        assertEquals(USER.toString(), saved.getAuthentication().getName());
        assertEquals(USER.toString(), session.getAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME));
    }

    @Test
    void invalidLoginIsAGeneric401AndCreatesNoSession() throws Exception {
        MvcResult result = mvc().perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("operator", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertProblem(result, "AUTHENTICATION_REQUIRED");
        assertTrue(result.getResponse().getHeaders("Set-Cookie").stream()
                .noneMatch(value -> value.startsWith(AuthProblems.SESSION_COOKIE)));
        assertNull(result.getRequest().getSession(false));
    }

    @Test
    void repeatedFailuresAreThrottled() throws Exception {
        MockMvc mvc = mvc();
        for (int attempt = 0; attempt < LoginThrottle.MAX_FAILURES; attempt++) {
            mvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("operator", "wrong-password")))
                    .andExpect(status().isUnauthorized());
        }
        MvcResult throttled = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("operator", PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andReturn();
        assertProblem(throttled, "AUTHENTICATION_THROTTLED");
    }

    @Test
    void ownProfileIsReturnedForTheAuthenticatedUserOnly() throws Exception {
        authenticate();
        MvcResult result = mvc().perform(get("/api/v1/auth/me").session(new MockHttpSession()))
                .andExpect(status().isOk())
                .andReturn();
        String json = result.getResponse().getContentAsString();
        assertTrue(json.contains("\"displayName\":\"Operator\""), json);
        assertTrue(json.contains("\"tenantName\":\"Tenant A\""), json);
        assertTrue(json.contains("\"roles\":[\"TENANT_OWNER\"]"), json);
        assertFalse(result.getResponse().getHeaders("Cache-Control").isEmpty());
    }

    @Test
    void revokedAccountEndsTheSessionAtTheProfileBoundary() throws Exception {
        authenticate();
        MockHttpSession session = new MockHttpSession();
        MvcResult result = mvc(userId -> Optional.empty())
                .perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertProblem(result, "SESSION_EXPIRED");
        assertTrue(session.isInvalid());
    }

    @Test
    void ownProfileRequiresAuthentication() throws Exception {
        MvcResult result = mvc().perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertProblem(result, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void logoutInvalidatesTheSession() throws Exception {
        authenticate();
        MockHttpSession session = new MockHttpSession();
        mvc().perform(post("/api/v1/auth/logout").session(session)).andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
    }

    @Test
    void logoutRevokesTheFederatedGrantWhenTheSessionCarriesOne() throws Exception {
        authenticate();
        List<String> revoked = new ArrayList<>();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(OidcSessionAttributes.REFRESH_TOKEN, "refresh-token-value");
        mvcWithRevoker(revoked::add)
                .perform(post("/api/v1/auth/logout").session(session))
                .andExpect(status().isNoContent());
        assertEquals(List.of("refresh-token-value"), revoked);
        assertTrue(session.isInvalid());
    }

    @Test
    void logoutStaysLocalWhenNoGrantIsStoredOrRevocationFails() throws Exception {
        authenticate();
        List<String> revoked = new ArrayList<>();
        MockHttpSession plain = new MockHttpSession();
        mvcWithRevoker(revoked::add)
                .perform(post("/api/v1/auth/logout").session(plain))
                .andExpect(status().isNoContent());
        assertTrue(revoked.isEmpty());
        assertTrue(plain.isInvalid());
        MockHttpSession blank = new MockHttpSession();
        blank.setAttribute(OidcSessionAttributes.REFRESH_TOKEN, " ");
        mvcWithRevoker(revoked::add)
                .perform(post("/api/v1/auth/logout").session(blank))
                .andExpect(status().isNoContent());
        assertTrue(revoked.isEmpty());
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(OidcSessionAttributes.REFRESH_TOKEN, "refresh-token-value");
        mvcWithRevoker(token -> {
                    revoked.add(token);
                    throw new IllegalStateException("provider down");
                })
                .perform(post("/api/v1/auth/logout").session(session))
                .andExpect(status().isNoContent());
        assertEquals(List.of("refresh-token-value"), revoked);
        assertTrue(session.isInvalid());
    }

    @Test
    void revokingOtherSessionsKeepsTheCallerSession() throws Exception {
        authenticate();
        MockHttpSession session = new MockHttpSession();
        List<String> calls = new java.util.ArrayList<>();
        MvcResult result = mvc(userId -> Optional.empty(), (userId, currentSessionId) -> {
                    calls.add(userId + "/" + currentSessionId);
                    return 2;
                })
                .perform(post("/api/v1/auth/sessions/revoke-others").session(session))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(List.of(USER + "/" + session.getId()), calls);
        assertTrue(result.getResponse().getContentAsString().contains("\"revoked\":2"));
        assertFalse(session.isInvalid());
    }

    @Test
    void revokingOtherSessionsRequiresAuthentication() throws Exception {
        MvcResult result = mvc().perform(post("/api/v1/auth/sessions/revoke-others"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertProblem(result, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void revokingOtherSessionsRequiresTheCallerSession() throws Exception {
        authenticate();
        MvcResult result = mvc().perform(post("/api/v1/auth/sessions/revoke-others"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertProblem(result, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void revokingOtherSessionsFailsClosedWhenTheStoreIsUnavailable() throws Exception {
        authenticate();
        MvcResult result = mvc(userId -> Optional.empty(), (userId, currentSessionId) -> {
                    throw IdentityAccessException.storeUnavailable(new IllegalStateException("store down"));
                })
                .perform(post("/api/v1/auth/sessions/revoke-others").session(new MockHttpSession()))
                .andExpect(status().isServiceUnavailable())
                .andReturn();
        assertProblem(result, "SESSION_STORE_UNAVAILABLE");
    }

    @Test
    void listsOwnSessionsWithOpaqueReferencesAndTheCurrentMarker() throws Exception {
        authenticate();
        MockHttpSession session = new MockHttpSession();
        List<String> calls = new java.util.ArrayList<>();
        String reference = "a".repeat(64);
        MvcResult result = mvc(
                        userId -> Optional.empty(),
                        (userId, currentSessionId) -> 0,
                        directory(
                                (userId, currentId) -> {
                                    calls.add(userId + "/" + currentId);
                                    return new Inventory(List.of(
                                            new Summary(reference, NOW, NOW.plusSeconds(30), true),
                                            new Summary("b".repeat(64), NOW.minusSeconds(60), NOW, false)));
                                },
                                (userId, ref, currentId) -> Outcome.UNKNOWN))
                .perform(get("/api/v1/auth/sessions").session(session))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(List.of(USER + "/" + session.getId()), calls);
        String json = result.getResponse().getContentAsString();
        assertTrue(json.contains("\"reference\":\"" + reference + "\""), json);
        assertTrue(json.contains("\"current\":true"), json);
        assertTrue(json.contains("\"reference\":\"" + "b".repeat(64) + "\""), json);
        assertFalse(result.getResponse().getHeaders("Cache-Control").isEmpty());
    }

    @Test
    void listingSessionsRequiresAuthentication() throws Exception {
        MvcResult result = mvc().perform(get("/api/v1/auth/sessions"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertProblem(result, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void revokingOneSessionUsesTheOpaqueReference() throws Exception {
        authenticate();
        MockHttpSession session = new MockHttpSession();
        String reference = "c".repeat(64);
        List<String> calls = new java.util.ArrayList<>();
        MvcResult result = mvc(
                        userId -> Optional.empty(),
                        (userId, currentSessionId) -> 0,
                        directory((userId, currentId) -> new Inventory(List.of()), (userId, ref, currentId) -> {
                            calls.add(userId + "/" + ref + "/" + currentId);
                            return Outcome.REVOKED;
                        }))
                .perform(post("/api/v1/auth/sessions/revoke")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"" + reference + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(List.of(USER + "/" + reference + "/" + session.getId()), calls);
        assertTrue(result.getResponse().getContentAsString().contains("\"revoked\":1"));
    }

    @Test
    void revokingTheCurrentSessionIsRefused() throws Exception {
        authenticate();
        MvcResult result = mvc(
                        userId -> Optional.empty(),
                        (userId, currentSessionId) -> 0,
                        directory(
                                (userId, currentId) -> new Inventory(List.of()),
                                (userId, ref, currentId) -> Outcome.CURRENT))
                .perform(post("/api/v1/auth/sessions/revoke")
                        .session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"" + "d".repeat(64) + "\"}"))
                .andExpect(status().isConflict())
                .andReturn();
        assertProblem(result, "SESSION_CURRENT");
    }

    @Test
    void revokingAnUnknownSessionIsNotFound() throws Exception {
        authenticate();
        MvcResult result = mvc(
                        userId -> Optional.empty(),
                        (userId, currentSessionId) -> 0,
                        directory(
                                (userId, currentId) -> new Inventory(List.of()),
                                (userId, ref, currentId) -> Outcome.UNKNOWN))
                .perform(post("/api/v1/auth/sessions/revoke")
                        .session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"" + "e".repeat(64) + "\"}"))
                .andExpect(status().isNotFound())
                .andReturn();
        assertProblem(result, "SESSION_NOT_FOUND");
    }

    @Test
    void listingSessionsFailsClosedWhenTheStoreIsUnavailable() throws Exception {
        authenticate();
        MvcResult result = mvc(
                        userId -> Optional.empty(),
                        (userId, currentSessionId) -> 0,
                        directory(
                                (userId, currentId) -> {
                                    throw IdentityAccessException.storeUnavailable(
                                            new IllegalStateException("store down"));
                                },
                                (userId, ref, currentId) -> Outcome.UNKNOWN))
                .perform(get("/api/v1/auth/sessions").session(new MockHttpSession()))
                .andExpect(status().isServiceUnavailable())
                .andReturn();
        assertProblem(result, "SESSION_STORE_UNAVAILABLE");
    }

    private static SessionDirectory emptyDirectory() {
        return directory((userId, currentId) -> new Inventory(List.of()), (userId, ref, currentId) -> Outcome.UNKNOWN);
    }

    private static SessionDirectory directory(
            java.util.function.BiFunction<String, String, Inventory> list, Revoke revoke) {
        return new SessionDirectory() {
            @Override
            public Inventory list(String userId, String currentSessionId) {
                return list.apply(userId, currentSessionId);
            }

            @Override
            public Outcome revoke(String userId, String reference, String currentSessionId) {
                return revoke.apply(userId, reference, currentSessionId);
            }
        };
    }

    @FunctionalInterface
    private interface Revoke {
        Outcome apply(String userId, String reference, String currentSessionId);
    }

    private static void authenticate() {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(USER.toString(), null, List.of()));
        SecurityContextHolder.setContext(context);
    }

    private static void assertProblem(MvcResult result, String code) throws Exception {
        assertTrue(result.getResponse().getContentType().startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE));
        String body = result.getResponse().getContentAsString();
        assertTrue(body.contains(code), body);
        assertTrue(body.contains("traceId"), body);
    }
}
