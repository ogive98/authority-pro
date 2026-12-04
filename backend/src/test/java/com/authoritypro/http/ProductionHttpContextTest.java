package com.authoritypro.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.AuthorityProApplication;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.ActiveProfiles;

/** The production profile must emit HSTS only over a trusted HTTPS scheme, and Secure cookies. */
@SpringBootTest(
        classes = AuthorityProApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.config.location=classpath:/authority-skeleton.properties",
            "spring.config.additional-location=classpath:/authority-skeleton-production.properties",
            "AUTHORITY_PRO_PUBLIC_URL=https://authority.example",
            "AUTHORITY_PRO_TRUSTED_PROXIES=127[.]0[.]0[.]1"
        })
@ActiveProfiles("production")
class ProductionHttpContextTest {

    @Autowired
    private ConfigurableApplicationContext context;

    @Autowired
    private CookieCsrfTokenRepository csrfRepository;

    @Autowired
    private Environment environment;

    @Test
    void emitsBoundedHstsBehindTheTrustedProxy() throws Exception {
        HttpResponse<String> response = send(probe().header("X-Forwarded-For", "203.0.113.9")
                .header("X-Forwarded-Proto", "https")
                .GET());
        assertEquals(200, response.statusCode());
        assertEquals(
                "max-age=15768000",
                response.headers().firstValue("Strict-Transport-Security").orElse(""));
        assertEquals("DENY", response.headers().firstValue("X-Frame-Options").orElse(""));
        assertEquals(
                "camera=(), geolocation=(), microphone=(), payment=(), usb=()",
                response.headers().firstValue("Permissions-Policy").orElse(""));
    }

    @Test
    void omitsHstsOnPlainHttp() throws Exception {
        HttpResponse<String> response = send(probe().GET());
        assertEquals(200, response.statusCode());
        assertTrue(
                response.headers().firstValue("Strict-Transport-Security").isEmpty(),
                "HSTS must not be sent on a plain HTTP request");
    }

    @Test
    void csrfCookieIsSecureAndTheSessionNameIsHostPrefixed() throws Exception {
        assertEquals("__Host-authority_pro_session", environment.getProperty("authority.session.cookie-name"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        CsrfToken token = csrfRepository.generateToken(request);
        csrfRepository.saveToken(token, request, response);
        String setCookie = response.getHeader("Set-Cookie");
        assertTrue(setCookie != null && setCookie.startsWith("XSRF-TOKEN="), setCookie);
        assertTrue(setCookie.contains("Secure"), setCookie);
    }

    private HttpRequest.Builder probe() {
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        return HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/actuator/health/liveness"));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .version(HttpClient.Version.HTTP_1_1)
                .build()
                .send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
