package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.application.OidcSettings;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OidcSettingsTest {
    @TempDir
    Path tempDir;

    private static Map<String, String> valid() {
        Map<String, String> values = new HashMap<>();
        values.put(OidcSettings.ISSUER_ENV, "https://control.example.test/");
        values.put(OidcSettings.CLIENT_ID_ENV, "authority-pro-local");
        values.put(OidcSettings.CLIENT_SECRET_ENV, "client-secret-value");
        values.put(OidcSettings.REDIRECT_URI_ENV, "https://pro.example.test/api/v1/auth/oidc/callback");
        values.put(OidcSettings.WEB_ORIGIN_ENV, "https://pro.example.test/");
        return values;
    }

    @Test
    void staysDisabledWhenNoOidcKeyIsPresent() {
        assertFalse(OidcSettings.from(Map.of()).enabled());
        Map<String, String> blank = new HashMap<>();
        for (String key : OidcSettings.ENVIRONMENT_KEYS) blank.put(key, "  ");
        assertFalse(OidcSettings.from(blank).enabled());
        OidcSettings disabled = OidcSettings.disabled();
        assertFalse(disabled.enabled());
        assertNull(disabled.issuer());
        assertEquals(OidcSettings.DEFAULT_EDITION, disabled.edition());
        assertEquals(OidcSettings.DEFAULT_AUDIENCE, disabled.audience());
    }

    @Test
    void acceptsAFullConfigurationAndAppliesDefaults() {
        OidcSettings settings = OidcSettings.from(valid());
        assertTrue(settings.enabled());
        assertEquals("https://control.example.test", settings.issuer());
        assertEquals("authority-pro-local", settings.clientId());
        assertEquals("client-secret-value", settings.clientSecret());
        assertEquals(URI.create("https://pro.example.test/api/v1/auth/oidc/callback"), settings.redirectUri());
        assertEquals("https://pro.example.test", settings.webOrigin());
        assertEquals("pro", settings.edition());
        assertEquals("authority-control-center", settings.audience());
    }

    @Test
    void acceptsLoopbackHttpForLocalDevelopmentAndExplicitEditionAndAudience() {
        Map<String, String> values = valid();
        values.put(OidcSettings.ISSUER_ENV, "http://127.0.0.1:4310");
        values.put(OidcSettings.REDIRECT_URI_ENV, "http://localhost:8080/api/v1/auth/oidc/callback");
        values.put(OidcSettings.WEB_ORIGIN_ENV, "http://[::1]:4200");
        values.put(OidcSettings.EDITION_ENV, "pro-eu");
        values.put(OidcSettings.AUDIENCE_ENV, "authority-pro-audience");
        OidcSettings settings = OidcSettings.from(values);
        assertTrue(settings.enabled());
        assertEquals("http://127.0.0.1:4310", settings.issuer());
        assertEquals("pro-eu", settings.edition());
        assertEquals("authority-pro-audience", settings.audience());
        assertEquals("http://[::1]:4200", settings.webOrigin());
    }

    @Test
    void refusesAPartialConfiguration() {
        Map<String, String> partial = new HashMap<>();
        partial.put(OidcSettings.ISSUER_ENV, "https://control.example.test");
        assertInvalid(partial);
        Map<String, String> missingSecret = valid();
        missingSecret.remove(OidcSettings.CLIENT_SECRET_ENV);
        assertInvalid(missingSecret);
    }

    @Test
    void refusesUnsafeIssuerRedirectAndOriginValues() {
        for (String issuer : new String[] {
            "http://control.example.test",
            "ftp://control.example.test",
            "https://user:pass@control.example.test",
            "https://control.example.test?x=1",
            "https://control.example.test#frag",
            "https://control.example.test/*",
            "relative/path",
            "https:///missing-host"
        }) {
            Map<String, String> values = valid();
            values.put(OidcSettings.ISSUER_ENV, issuer);
            assertInvalid(values);
        }
        for (String redirect : new String[] {
            "http://pro.example.test/api/v1/auth/oidc/callback",
            "https://pro.example.test",
            "https://pro.example.test/",
            "https://pro.example.test/callback?next=1",
            "https://pro.example.test/callback#frag",
            "https://user@pro.example.test/callback",
            "/api/v1/auth/oidc/callback"
        }) {
            Map<String, String> values = valid();
            values.put(OidcSettings.REDIRECT_URI_ENV, redirect);
            assertInvalid(values);
        }
        for (String origin : new String[] {
            "http://pro.example.test",
            "https://pro.example.test/app",
            "https://pro.example.test?x=1",
            "https://pro.example.test#frag",
            "null"
        }) {
            Map<String, String> values = valid();
            values.put(OidcSettings.WEB_ORIGIN_ENV, origin);
            assertInvalid(values);
        }
    }

    @Test
    void refusesInvalidClientIdentitySecretEditionAndAudience() {
        for (String clientId : new String[] {"ab", "Authority-Pro", "authority_pro", "-authority", "a".repeat(65)}) {
            Map<String, String> values = valid();
            values.put(OidcSettings.CLIENT_ID_ENV, clientId);
            assertInvalid(values);
        }
        for (String secret : new String[] {"has space", "has\ttab", "line\nbreak", "s".repeat(513)}) {
            Map<String, String> values = valid();
            values.put(OidcSettings.CLIENT_SECRET_ENV, secret);
            IllegalArgumentException failure = assertInvalid(values);
            assertFalse(failure.getMessage().contains(secret), "Refusal must never echo the secret");
        }
        for (String edition : new String[] {"PRO", "p", "pro_1", "pro edition", "a".repeat(33)}) {
            Map<String, String> values = valid();
            values.put(OidcSettings.EDITION_ENV, edition);
            assertInvalid(values);
        }
        for (String audience : new String[] {"has space", "a".repeat(129)}) {
            Map<String, String> values = valid();
            values.put(OidcSettings.AUDIENCE_ENV, audience);
            assertInvalid(values);
        }
    }

    @Test
    void trimsSurroundingWhitespaceOnValues() {
        Map<String, String> values = valid();
        values.put(OidcSettings.CLIENT_ID_ENV, "  authority-pro-local  ");
        values.put(OidcSettings.CLIENT_SECRET_ENV, "  client-secret-value  ");
        OidcSettings settings = OidcSettings.from(values);
        assertEquals("authority-pro-local", settings.clientId());
        assertEquals("client-secret-value", settings.clientSecret());
    }

    @Test
    void doesNotEchoConfigurationValuesInRefusals() {
        Map<String, String> values = valid();
        values.put(OidcSettings.ISSUER_ENV, "http://control.example.test");
        IllegalArgumentException failure = assertInvalid(values);
        assertEquals("OIDC_CONFIGURATION_INVALID", failure.getMessage());
        assertFalse(failure.getMessage().contains("control.example.test"));
        assertFalse(failure.getMessage().contains("client-secret-value"));
    }

    @Test
    void acceptsClientSecretFromAnAbsoluteCredentialFileWithOptionalSingleLineEnding() throws Exception {
        int index = 0;
        for (String content : new String[] {"file-secret-value", "file-secret-value\n", "file-secret-value\r\n"}) {
            Path file =
                    Files.writeString(tempDir.resolve("secret-" + (index++) + ".txt"), content, StandardCharsets.UTF_8);
            Map<String, String> values = valid();
            values.remove(OidcSettings.CLIENT_SECRET_ENV);
            values.put(OidcSettings.CLIENT_SECRET_FILE_ENV, file.toString());
            OidcSettings settings = OidcSettings.from(values);
            assertTrue(settings.enabled());
            assertEquals("file-secret-value", settings.clientSecret());
        }
    }

    @Test
    void refusesBothOrNeitherSecretSource() throws Exception {
        Path file = Files.writeString(tempDir.resolve("secret.txt"), "file-secret-value\n", StandardCharsets.UTF_8);
        Map<String, String> both = valid();
        both.put(OidcSettings.CLIENT_SECRET_FILE_ENV, file.toString());
        assertInvalid(both);
        Map<String, String> neither = valid();
        neither.remove(OidcSettings.CLIENT_SECRET_ENV);
        assertInvalid(neither);
    }

    @Test
    void refusesMissingRelativeDirectoryMalformedOversizedOrMultilineCredentialFilesWithoutEcho() throws Exception {
        Path missing = tempDir.resolve("private-path-marker-missing.txt");
        Path directory = Files.createDirectory(tempDir.resolve("private-path-marker-dir"));
        Path badUtf8 = tempDir.resolve("bad-utf8.txt");
        Files.write(badUtf8, new byte[] {(byte) 0xc3, 10});
        Path control = Files.writeString(tempDir.resolve("control.txt"), "secret-value\0", StandardCharsets.UTF_8);
        Path multiline = Files.writeString(tempDir.resolve("multiline.txt"), "secret\nvalue\n", StandardCharsets.UTF_8);
        Path carriage = Files.writeString(tempDir.resolve("carriage.txt"), "secret\rvalue", StandardCharsets.UTF_8);
        Path overlong = Files.writeString(tempDir.resolve("overlong.txt"), "x".repeat(4097), StandardCharsets.UTF_8);
        Path empty = Files.createFile(tempDir.resolve("empty.txt"));
        Path spaced = Files.writeString(tempDir.resolve("spaced.txt"), "secret with space", StandardCharsets.UTF_8);
        Map<String, String> values = valid();
        values.remove(OidcSettings.CLIENT_SECRET_ENV);
        for (Path path : List.of(
                Path.of("private-input-relative"),
                missing,
                directory,
                badUtf8,
                control,
                multiline,
                carriage,
                overlong,
                empty,
                spaced)) {
            values.put(OidcSettings.CLIENT_SECRET_FILE_ENV, path.toString());
            IllegalArgumentException failure = assertInvalid(values);
            assertEquals("OIDC_CONFIGURATION_INVALID", failure.getMessage());
            assertFalse(failure.getMessage().contains("private-input"));
            assertFalse(failure.getMessage().contains(tempDir.toString()));
            assertFalse(failure.getMessage().contains("secret"));
        }
    }

    private static IllegalArgumentException assertInvalid(Map<String, String> values) {
        return assertThrows(IllegalArgumentException.class, () -> OidcSettings.from(values));
    }
}
