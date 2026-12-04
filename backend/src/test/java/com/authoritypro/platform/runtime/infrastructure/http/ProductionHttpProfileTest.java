package com.authoritypro.platform.runtime.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProductionHttpProfileTest {

    private static final String PROXY = "127[.]0[.]0[.]1";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ProductionHttpProfileConfiguration.class)
            .withPropertyValues(
                    "spring.profiles.active=production",
                    "authority.session.cookie-name=__Host-authority_pro_session",
                    "authority.session.secure=true");

    @Test
    void acceptsAnHttpsUrlAndAnExplicitProxy() {
        ProductionHttpProfile profile = ProductionHttpProfile.validate("https://authority.example", PROXY);
        assertEquals("https://authority.example", profile.publicUrl());
        assertEquals(PROXY, profile.trustedProxies());
    }

    @Test
    void refusesAPlainHttpUrl() {
        IllegalStateException refusal = assertThrows(
                IllegalStateException.class, () -> ProductionHttpProfile.validate("http://authority.example", PROXY));
        assertEquals("PRODUCTION_HTTPS_URL_REQUIRED", refusal.getMessage());
    }

    @Test
    void refusesAMissingUrl() {
        IllegalStateException refusal =
                assertThrows(IllegalStateException.class, () -> ProductionHttpProfile.validate("", PROXY));
        assertEquals("PRODUCTION_HTTPS_URL_REQUIRED", refusal.getMessage());
    }

    @Test
    void refusesABlankProxyAllowList() {
        IllegalStateException refusal = assertThrows(
                IllegalStateException.class, () -> ProductionHttpProfile.validate("https://authority.example", " "));
        assertEquals("PRODUCTION_PROXY_TRUST_REQUIRED", refusal.getMessage());
    }

    @Test
    void refusesAProxyAllowListThatMatchesEverything() {
        IllegalStateException refusal = assertThrows(
                IllegalStateException.class, () -> ProductionHttpProfile.validate("https://authority.example", ".*"));
        assertEquals("PRODUCTION_PROXY_TRUST_TOO_BROAD", refusal.getMessage());
    }

    @Test
    void startupFailsWithoutAConfiguredHttpsUrl() {
        runner.withPropertyValues("authority.http.public-url=", "authority.http.trusted-proxies=" + PROXY)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void startupSucceedsWithCompleteProductionSettings() {
        runner.withPropertyValues(
                        "authority.http.public-url=https://authority.example",
                        "authority.http.trusted-proxies=" + PROXY)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ProductionHttpProfile.class);
                });
    }

    @Test
    void startupRefusesANonSecureSessionCookie() {
        new ApplicationContextRunner()
                .withUserConfiguration(ProductionHttpProfileConfiguration.class)
                .withPropertyValues(
                        "spring.profiles.active=production",
                        "authority.session.cookie-name=__Host-authority_pro_session",
                        "authority.session.secure=false",
                        "authority.http.public-url=https://authority.example",
                        "authority.http.trusted-proxies=" + PROXY)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void startupRefusesASessionCookieWithoutTheHostPrefix() {
        new ApplicationContextRunner()
                .withUserConfiguration(ProductionHttpProfileConfiguration.class)
                .withPropertyValues(
                        "spring.profiles.active=production",
                        "authority.session.cookie-name=AUTHORITY_PRO_SESSION",
                        "authority.session.secure=true",
                        "authority.http.public-url=https://authority.example",
                        "authority.http.trusted-proxies=" + PROXY)
                .run(context -> assertThat(context).hasFailed());
    }
}
