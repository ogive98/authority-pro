package com.authoritypro.platform.identity.infrastructure.session;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.web.http.CookieSerializer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionCookieSerializerTest {

    @Test
    void localProfileKeepsThePlainNonSecureCookie() {
        String cookie = write(SpringSessionConfiguration.sessionCookieSerializer("AUTHORITY_PRO_SESSION", false));
        assertTrue(cookie.startsWith("AUTHORITY_PRO_SESSION="), cookie);
        assertTrue(cookie.contains("Path=/"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Lax"), cookie);
        assertFalse(cookie.contains("Secure"), cookie);
        assertFalse(cookie.contains("Domain="), cookie);
    }

    @Test
    void productionProfileUsesAHostPrefixedSecureCookie() {
        String cookie = write(
                SpringSessionConfiguration.sessionCookieSerializer("__Host-authority_pro_session", true));
        assertTrue(cookie.startsWith("__Host-authority_pro_session="), cookie);
        assertTrue(cookie.contains("Path=/"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Lax"), cookie);
        assertTrue(cookie.contains("Secure"), cookie);
        assertFalse(cookie.contains("Domain="), cookie);
    }

    private static String write(org.springframework.session.web.http.DefaultCookieSerializer serializer) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        serializer.writeCookieValue(new CookieSerializer.CookieValue(request, response, "session-id"));
        String cookie = response.getHeader("Set-Cookie");
        assertTrue(cookie != null && !cookie.isBlank(), "no Set-Cookie was written");
        return cookie;
    }
}
