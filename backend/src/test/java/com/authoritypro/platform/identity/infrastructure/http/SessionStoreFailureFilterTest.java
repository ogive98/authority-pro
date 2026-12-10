package com.authoritypro.platform.identity.infrastructure.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.TransactionSystemException;
import tools.jackson.databind.json.JsonMapper;

class SessionStoreFailureFilterTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private final SessionStoreFailureFilter filter = new SessionStoreFailureFilter(new AuthProblems(MAPPER));

    @Test
    void anAuthRequestWithAStoreFailureBecomesANoStoreServiceUnavailable() throws Exception {
        MockHttpServletResponse response = failedAuthRequest(new DataAccessResourceFailureException("down"));

        assertEquals(503, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/problem+json"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("\"code\":\"SESSION_STORE_UNAVAILABLE\""));
        assertTrue(body.contains("session-store-unavailable"));
        assertTrue(body.contains("The session service is unavailable."));
    }

    @Test
    void sqlAndTransactionFailuresBelowACauseChainAreRecognised() throws Exception {
        assertEquals(
                503,
                failedAuthRequest(new DataAccessResourceFailureException("down", new SQLException("wrapped")))
                        .getStatus());
        assertEquals(
                503, failedAuthRequest(new TransactionSystemException("down")).getStatus());
        MockHttpServletResponse servletFailure = new MockHttpServletResponse();
        filter.doFilter(authRequest(), servletFailure, (request, response) -> {
            throw new ServletException(new RuntimeException(new SQLException("down")));
        });
        assertEquals(503, servletFailure.getStatus());
    }

    @Test
    void unrelatedFailuresKeepPropagating() {
        assertThrows(IllegalStateException.class, () -> failedAuthRequest(new IllegalStateException("boom")));
        assertThrows(
                DataAccessResourceFailureException.class,
                () -> failedAuthRequest("/actuator/health/liveness", new DataAccessResourceFailureException("down")));
    }

    @Test
    void aStoreFailureOnANonAuthProtectedRouteIsAlsoTranslated() throws Exception {
        MockHttpServletResponse response =
                failedAuthRequest("/api/v1/platform/inventory", new DataAccessResourceFailureException("down"));

        assertEquals(503, response.getStatus());
        assertTrue(
                response.getContentAsString(StandardCharsets.UTF_8).contains("\"code\":\"SESSION_STORE_UNAVAILABLE\""));
    }

    @Test
    void anAlreadyCommittedResponseIsNeverRewritten() {
        assertThrows(
                DataAccessResourceFailureException.class,
                () -> failedAuthRequest(true, new DataAccessResourceFailureException("down")));
    }

    @Test
    void aFailureDeeperThanTheInspectionBoundKeepsPropagating() {
        RuntimeException deep = new RuntimeException(new SQLException("down"));
        for (int depth = 0; depth < 16; depth++) deep = new IllegalStateException(deep);

        RuntimeException failure = deep;
        assertThrows(
                IllegalStateException.class,
                () -> filter.doFilter(authRequest(), new MockHttpServletResponse(), chain(failure)));
    }

    private MockHttpServletResponse failedAuthRequest(RuntimeException failure) throws Exception {
        return failedAuthRequest(false, failure);
    }

    private MockHttpServletResponse failedAuthRequest(boolean committed, RuntimeException failure) throws Exception {
        return failedAuthRequest("/api/v1/auth/login", committed, failure);
    }

    private MockHttpServletResponse failedAuthRequest(String uri, RuntimeException failure) throws Exception {
        return failedAuthRequest(uri, false, failure);
    }

    private MockHttpServletResponse failedAuthRequest(String uri, boolean committed, RuntimeException failure)
            throws Exception {
        MockHttpServletRequest request = authRequest();
        request.setRequestURI(uri);
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(committed);
        filter.doFilter(request, response, chain(failure));
        return response;
    }

    private static MockHttpServletRequest authRequest() {
        return new MockHttpServletRequest("POST", "/api/v1/auth/login");
    }

    private static FilterChain chain(RuntimeException failure) {
        return (request, response) -> {
            throw failure;
        };
    }
}
