package com.authoritypro.platform.runtime.infrastructure.http;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Refuses to start the production profile unless the HTTPS URL, the proxy allow-list
 * and the __Host- Secure session cookie are all explicitly configured (ADR-0013).
 */
@Configuration(proxyBeanMethods = false)
@Profile("production")
class ProductionHttpProfileConfiguration {

    @Bean
    ProductionHttpProfile productionHttpProfile(
            @Value("${authority.http.public-url:}") String publicUrl,
            @Value("${authority.http.trusted-proxies:}") String trustedProxies,
            @Value("${authority.session.cookie-name}") String sessionCookieName,
            @Value("${authority.session.secure}") boolean secureCookie) {
        if (!secureCookie) {
            throw new IllegalStateException("PRODUCTION_SECURE_COOKIE_REQUIRED");
        }
        if (!sessionCookieName.startsWith("__Host-")) {
            throw new IllegalStateException("PRODUCTION_HOST_COOKIE_REQUIRED");
        }
        return ProductionHttpProfile.validate(publicUrl, trustedProxies);
    }
}
