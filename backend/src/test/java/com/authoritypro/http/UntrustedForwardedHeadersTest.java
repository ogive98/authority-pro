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
import org.springframework.test.context.ActiveProfiles;

/** Forwarded headers from a source outside the allow-list must not turn the request into HTTPS. */
@SpringBootTest(
        classes = AuthorityProApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.config.location=classpath:/authority-skeleton.properties",
            "spring.config.additional-location=classpath:/authority-skeleton-production.properties",
            "AUTHORITY_PRO_PUBLIC_URL=https://authority.example",
            "AUTHORITY_PRO_TRUSTED_PROXIES=10[.]0[.]0[.]1"
        })
@ActiveProfiles("production")
class UntrustedForwardedHeadersTest {

    @Autowired
    private ConfigurableApplicationContext context;

    @Test
    void ignoresForwardedHttpsFromAnUnlistedSource() throws Exception {
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        HttpResponse<String> response = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .version(HttpClient.Version.HTTP_1_1)
                .build()
                .send(
                        HttpRequest.newBuilder()
                                .uri(URI.create("http://127.0.0.1:" + port + "/actuator/health/liveness"))
                                .header("X-Forwarded-For", "203.0.113.9")
                                .header("X-Forwarded-Proto", "https")
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(
                response.headers().firstValue("Strict-Transport-Security").isEmpty(),
                "An unlisted peer must not be able to declare the request secure");
    }
}
