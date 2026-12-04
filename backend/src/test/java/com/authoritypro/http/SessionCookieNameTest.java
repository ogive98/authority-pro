package com.authoritypro.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.access.infrastructure.http.AccessProblems;
import com.authoritypro.platform.access.infrastructure.http.InventoryProblems;
import com.authoritypro.platform.identity.infrastructure.http.AuthProblems;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

/** Every boundary classifies the configured session cookie, production name included. */
class SessionCookieNameTest {

    private static final String PRODUCTION_COOKIE = "__Host-authority_pro_session";

    @Test
    void authBoundaryRecognizesTheConfiguredCookie() throws Exception {
        assertClassifies(new AuthProblems(MAPPER, PRODUCTION_COOKIE));
    }

    @Test
    void accessBoundaryRecognizesTheConfiguredCookie() throws Exception {
        assertClassifies(new AccessProblems(MAPPER, PRODUCTION_COOKIE));
    }

    @Test
    void inventoryBoundaryRecognizesTheConfiguredCookie() throws Exception {
        assertClassifies(new InventoryProblems(MAPPER, PRODUCTION_COOKIE));
    }

    private static final tools.jackson.databind.json.JsonMapper MAPPER =
            tools.jackson.databind.json.JsonMapper.builder().build();

    private static void assertClassifies(org.springframework.security.web.AuthenticationEntryPoint boundary)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(PRODUCTION_COOKIE, "stale"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        boundary.commence(request, response, new InsufficientAuthenticationException("stale"));
        assertEquals(401, response.getStatus());
        assertTrue(
                response.getContentAsString().contains("\"code\":\"SESSION_EXPIRED\""), response.getContentAsString());
    }
}
