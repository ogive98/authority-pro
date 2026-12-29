package com.authoritypro.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapSettings;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BootstrapSettingsTest {
    @TempDir
    Path directory;

    private Map<String, String> valid() {
        Map<String, String> values = new HashMap<>();
        values.put(BootstrapSettings.BASE_URL_ENV, "https://control.example.test/");
        values.put(BootstrapSettings.INSTALLATION_ID_ENV, "installation-1");
        values.put(BootstrapSettings.INSTANCE_ID_ENV, "instance-1");
        values.put(BootstrapSettings.CUSTOMER_ID_ENV, "customer-1");
        values.put(BootstrapSettings.EDITION_ENV, "pro");
        values.put(BootstrapSettings.ENVIRONMENT_ENV, "production");
        values.put(
                BootstrapSettings.CACHE_PATH_ENV,
                directory.resolve("cache.json").toString());
        values.put(BootstrapSettings.KEY_PROVIDER_ENV, "pkcs12-dev");
        values.put(
                BootstrapSettings.KEYSTORE_PATH_ENV,
                directory.resolve("installation.p12").toString());
        values.put(BootstrapSettings.KEYSTORE_PASSWORD_ENV, "dev-keystore-pass");
        return values;
    }

    @Test
    void staysDisabledWhenNoBootstrapKeyIsPresent() {
        assertFalse(BootstrapSettings.from(Map.of()).enabled());
        Map<String, String> blank = new HashMap<>();
        for (String key : BootstrapSettings.ENVIRONMENT_KEYS) blank.put(key, "  ");
        assertFalse(BootstrapSettings.from(blank).enabled());
        BootstrapSettings disabled = BootstrapSettings.disabled();
        assertFalse(disabled.enabled());
        assertNull(disabled.baseUrl());
        assertNull(disabled.expected());
        assertNull(disabled.cachePath());
        assertNull(disabled.keystorePassword());
        assertEquals("BootstrapSettings[enabled=false]", disabled.toString());
    }

    @Test
    void acceptsAFullConfigurationAndAppliesDefaults() {
        BootstrapSettings settings = BootstrapSettings.from(valid());
        assertTrue(settings.enabled());
        assertEquals("https://control.example.test", settings.baseUrl().toString());
        assertEquals("installation-1", settings.installationId());
        assertEquals("installation-1", settings.expected().installationId());
        assertEquals("instance-1", settings.expected().instanceId());
        assertEquals("customer-1", settings.expected().customerId());
        assertEquals("pro", settings.expected().edition());
        assertEquals("production", settings.expected().environment());
        assertEquals(directory.resolve("cache.json").normalize(), settings.cachePath());
        assertEquals("pkcs12-dev", settings.keyProvider());
        assertEquals(directory.resolve("installation.p12").normalize(), settings.keystorePath());
        assertEquals("installation", settings.keyAlias());
        assertEquals(Duration.ofSeconds(10), settings.timeout());
        assertEquals("dev-keystore-pass", new String(settings.keystorePassword()));
    }

    @Test
    void acceptsLoopbackHttpAndExplicitAliasAndTimeout() {
        Map<String, String> values = valid();
        values.put(BootstrapSettings.BASE_URL_ENV, "http://127.0.0.1:4300/");
        values.put(BootstrapSettings.KEY_ALIAS_ENV, "custom.alias-1");
        values.put(BootstrapSettings.TIMEOUT_MS_ENV, "2500");
        BootstrapSettings settings = BootstrapSettings.from(values);
        assertTrue(settings.enabled());
        assertEquals("http://127.0.0.1:4300", settings.baseUrl().toString());
        assertEquals("custom.alias-1", settings.keyAlias());
        assertEquals(Duration.ofMillis(2500), settings.timeout());
        Map<String, String> localhost = valid();
        localhost.put(BootstrapSettings.BASE_URL_ENV, "http://localhost:4300");
        assertTrue(BootstrapSettings.from(localhost).enabled());
    }

    @Test
    void refusesAPartialConfiguration() {
        for (String key : BootstrapSettings.REQUIRED_ENVIRONMENT_KEYS) {
            Map<String, String> partial = valid();
            partial.remove(key);
            assertInvalid(partial);
        }
        Map<String, String> optionalOnly = new HashMap<>();
        optionalOnly.put(BootstrapSettings.TIMEOUT_MS_ENV, "5000");
        assertInvalid(optionalOnly);
    }

    @Test
    void refusesUnsafeBaseUrls() {
        for (String baseUrl : new String[] {
            "http://control.example.test",
            "ftp://control.example.test",
            "https://user:pass@control.example.test",
            "https://control.example.test?x=1",
            "https://control.example.test#frag",
            "https://control.example.test/*",
            "https://control.example.test:0",
            "relative/path",
            "https:///missing-host"
        }) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.BASE_URL_ENV, baseUrl);
            assertInvalid(values);
        }
    }

    @Test
    void refusesInvalidIdentifiersAndBindingValues() {
        for (String key : new String[] {
            BootstrapSettings.INSTALLATION_ID_ENV, BootstrapSettings.INSTANCE_ID_ENV, BootstrapSettings.CUSTOMER_ID_ENV
        }) {
            for (String value : new String[] {"has space", "-leading", "line\nbreak", "a".repeat(129)}) {
                Map<String, String> values = valid();
                values.put(key, value);
                assertInvalid(values);
            }
        }
        for (String edition : new String[] {"PRO", "pro_1", "pro edition", "has space", "a".repeat(33)}) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.EDITION_ENV, edition);
            assertInvalid(values);
        }
        for (String environment : new String[] {"Production", "prod_1", "has space", "a".repeat(33)}) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.ENVIRONMENT_ENV, environment);
            assertInvalid(values);
        }
    }

    @Test
    void refusesInvalidPathsAndKeyProvider() {
        for (String key : new String[] {BootstrapSettings.CACHE_PATH_ENV, BootstrapSettings.KEYSTORE_PATH_ENV}) {
            Map<String, String> values = valid();
            values.put(key, "relative/cache.json");
            assertInvalid(values);
            Map<String, String> control = valid();
            control.put(key, "C:\\bad\u0000path");
            assertInvalid(control);
        }
        for (String provider : new String[] {"pkcs11", "plain-file", "PKCS12-DEV"}) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.KEY_PROVIDER_ENV, provider);
            assertInvalid(values);
        }
    }

    @Test
    void refusesInvalidAliasAndTimeout() {
        for (String alias : new String[] {"-leading", "bad alias", "bad/alias", "a".repeat(65)}) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.KEY_ALIAS_ENV, alias);
            assertInvalid(values);
        }
        for (String timeout : new String[] {"999", "60001", "10000ms", "1.5", "-1000", "0000001"}) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.TIMEOUT_MS_ENV, timeout);
            assertInvalid(values);
        }
    }

    @Test
    void refusesInvalidKeystorePasswordWithoutEchoingIt() {
        for (String password : new String[] {"  ", "has space", "has\ttab", "line\nbreak", "p".repeat(513)}) {
            Map<String, String> values = valid();
            values.put(BootstrapSettings.KEYSTORE_PASSWORD_ENV, password);
            IllegalArgumentException failure = assertInvalid(values);
            assertEquals("BOOTSTRAP_CONFIGURATION_INVALID", failure.getMessage());
        }
        Map<String, String> unsafe = valid();
        unsafe.put(BootstrapSettings.BASE_URL_ENV, "http://control.example.test");
        IllegalArgumentException failure = assertInvalid(unsafe);
        assertEquals("BOOTSTRAP_CONFIGURATION_INVALID", failure.getMessage());
        String rendered = BootstrapSettings.from(valid()).toString();
        assertFalse(rendered.contains("dev-keystore-pass"));
        assertFalse(failure.getMessage().contains("dev-keystore-pass"));
    }

    private static IllegalArgumentException assertInvalid(Map<String, String> values) {
        return assertThrows(IllegalArgumentException.class, () -> BootstrapSettings.from(values));
    }
}
