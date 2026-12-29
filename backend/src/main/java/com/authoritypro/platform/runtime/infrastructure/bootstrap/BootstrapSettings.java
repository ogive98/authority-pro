package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ExpectedBinding;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Fail-closed configuration of the Control Center runtime bootstrap wiring. Required keys come
 * from one allowlisted family and are all-or-none; a partial configuration refuses startup instead
 * of silently disabling the bootstrap, and the development keystore passphrase is never echoed.
 */
public final class BootstrapSettings {
    public static final String BASE_URL_ENV = "AUTHORITY_PRO_BOOTSTRAP_BASE_URL";
    public static final String INSTALLATION_ID_ENV = "AUTHORITY_PRO_BOOTSTRAP_INSTALLATION_ID";
    public static final String INSTANCE_ID_ENV = "AUTHORITY_PRO_BOOTSTRAP_INSTANCE_ID";
    public static final String CUSTOMER_ID_ENV = "AUTHORITY_PRO_BOOTSTRAP_CUSTOMER_ID";
    public static final String EDITION_ENV = "AUTHORITY_PRO_BOOTSTRAP_EDITION";
    public static final String ENVIRONMENT_ENV = "AUTHORITY_PRO_BOOTSTRAP_ENVIRONMENT";
    public static final String CACHE_PATH_ENV = "AUTHORITY_PRO_BOOTSTRAP_CACHE_PATH";
    public static final String KEY_PROVIDER_ENV = "AUTHORITY_PRO_BOOTSTRAP_KEY_PROVIDER";
    public static final String KEYSTORE_PATH_ENV = "AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PATH";
    public static final String KEYSTORE_PASSWORD_ENV = "AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PASSWORD";
    public static final String KEY_ALIAS_ENV = "AUTHORITY_PRO_BOOTSTRAP_KEY_ALIAS";
    public static final String TIMEOUT_MS_ENV = "AUTHORITY_PRO_BOOTSTRAP_TIMEOUT_MS";
    public static final List<String> REQUIRED_ENVIRONMENT_KEYS = List.of(
            BASE_URL_ENV,
            INSTALLATION_ID_ENV,
            INSTANCE_ID_ENV,
            CUSTOMER_ID_ENV,
            EDITION_ENV,
            ENVIRONMENT_ENV,
            CACHE_PATH_ENV,
            KEY_PROVIDER_ENV,
            KEYSTORE_PATH_ENV,
            KEYSTORE_PASSWORD_ENV);
    public static final List<String> ENVIRONMENT_KEYS = List.of(
            BASE_URL_ENV,
            INSTALLATION_ID_ENV,
            INSTANCE_ID_ENV,
            CUSTOMER_ID_ENV,
            EDITION_ENV,
            ENVIRONMENT_ENV,
            CACHE_PATH_ENV,
            KEY_PROVIDER_ENV,
            KEYSTORE_PATH_ENV,
            KEYSTORE_PASSWORD_ENV,
            KEY_ALIAS_ENV,
            TIMEOUT_MS_ENV);
    public static final String PROVIDER_PKCS12_DEV = "pkcs12-dev";
    public static final String DEFAULT_KEY_ALIAS = "installation";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);
    public static final long MIN_TIMEOUT_MS = 1_000L;
    public static final long MAX_TIMEOUT_MS = 60_000L;

    private static final Pattern IDENTIFIER = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:-]{0,127}$");
    private static final Pattern EDITION = Pattern.compile("^[a-z0-9][a-z0-9-]{0,31}$");
    private static final Pattern ENVIRONMENT = Pattern.compile("^[a-z0-9][a-z0-9-]{0,31}$");
    private static final Pattern KEY_ALIAS = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$");
    private static final Pattern DIGITS = Pattern.compile("^[0-9]{1,6}$");
    private static final int MAX_SECRET_CHARS = 512;
    private static final int MAX_URI_CHARS = 512;
    private static final int MAX_PATH_CHARS = 1024;

    private final boolean enabled;
    private final URI baseUrl;
    private final ExpectedBinding expected;
    private final Path cachePath;
    private final String keyProvider;
    private final Path keystorePath;
    private final char[] keystorePassword;
    private final String keyAlias;
    private final Duration timeout;

    private BootstrapSettings(
            boolean enabled,
            URI baseUrl,
            ExpectedBinding expected,
            Path cachePath,
            String keyProvider,
            Path keystorePath,
            char[] keystorePassword,
            String keyAlias,
            Duration timeout) {
        this.enabled = enabled;
        this.baseUrl = baseUrl;
        this.expected = expected;
        this.cachePath = cachePath;
        this.keyProvider = keyProvider;
        this.keystorePath = keystorePath;
        this.keystorePassword = keystorePassword;
        this.keyAlias = keyAlias;
        this.timeout = timeout;
    }

    public static BootstrapSettings disabled() {
        return new BootstrapSettings(false, null, null, null, null, null, null, null, null);
    }

    public static BootstrapSettings from(Map<String, String> environment) {
        boolean any = ENVIRONMENT_KEYS.stream().anyMatch(key -> value(environment.get(key)) != null);
        if (!any) return disabled();
        URI baseUrl = parseBaseUrl(required(environment, BASE_URL_ENV));
        String installationId = identifier(required(environment, INSTALLATION_ID_ENV));
        String instanceId = identifier(required(environment, INSTANCE_ID_ENV));
        String customerId = identifier(required(environment, CUSTOMER_ID_ENV));
        String edition = bindingValue(required(environment, EDITION_ENV), EDITION);
        String environmentName = bindingValue(required(environment, ENVIRONMENT_ENV), ENVIRONMENT);
        Path cachePath = absolutePath(required(environment, CACHE_PATH_ENV));
        String keyProvider = required(environment, KEY_PROVIDER_ENV);
        if (!PROVIDER_PKCS12_DEV.equals(keyProvider)) throw invalid();
        Path keystorePath = absolutePath(required(environment, KEYSTORE_PATH_ENV));
        char[] keystorePassword = keystorePassword(environment.get(KEYSTORE_PASSWORD_ENV));
        String keyAlias = optional(environment, KEY_ALIAS_ENV, DEFAULT_KEY_ALIAS);
        if (!KEY_ALIAS.matcher(keyAlias).matches()) throw invalid();
        Duration timeout = timeout(environment.get(TIMEOUT_MS_ENV));
        ExpectedBinding expected =
                new ExpectedBinding(installationId, instanceId, customerId, edition, environmentName);
        return new BootstrapSettings(
                true, baseUrl, expected, cachePath, keyProvider, keystorePath, keystorePassword, keyAlias, timeout);
    }

    public boolean enabled() {
        return enabled;
    }

    public URI baseUrl() {
        return baseUrl;
    }

    public String installationId() {
        return expected == null ? null : expected.installationId();
    }

    public ExpectedBinding expected() {
        return expected;
    }

    public Path cachePath() {
        return cachePath;
    }

    public String keyProvider() {
        return keyProvider;
    }

    public Path keystorePath() {
        return keystorePath;
    }

    public char[] keystorePassword() {
        return keystorePassword == null ? null : keystorePassword.clone();
    }

    public String keyAlias() {
        return keyAlias;
    }

    public Duration timeout() {
        return timeout;
    }

    @Override
    public String toString() {
        if (!enabled) return "BootstrapSettings[enabled=false]";
        return "BootstrapSettings[enabled=true, baseUrl=" + baseUrl + ", installationId=" + installationId()
                + ", cachePath=" + cachePath + ", keyProvider=" + keyProvider + ", keyAlias=" + keyAlias
                + ", timeout=" + timeout + "]";
    }

    private static String required(Map<String, String> environment, String key) {
        String text = value(environment.get(key));
        if (text == null) throw invalid();
        return text;
    }

    private static String optional(Map<String, String> environment, String key, String fallback) {
        String text = value(environment.get(key));
        return text == null ? fallback : text;
    }

    private static String value(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String identifier(String text) {
        if (!IDENTIFIER.matcher(text).matches()) throw invalid();
        return text;
    }

    private static String bindingValue(String text, Pattern pattern) {
        if (!pattern.matcher(text).matches()) throw invalid();
        return text;
    }

    private static URI parseBaseUrl(String value) {
        if (value.length() > MAX_URI_CHARS || value.indexOf('*') >= 0) throw invalid();
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException malformed) {
            throw invalid();
        }
        if (!uri.isAbsolute()
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || uri.getPort() == 0) {
            throw invalid();
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme)) {
            if (!"http".equals(scheme) || !isLoopbackHost(uri.getHost().toLowerCase(Locale.ROOT))) {
                throw invalid();
            }
        }
        String normalized = value;
        while (normalized.endsWith("/")) normalized = normalized.substring(0, normalized.length() - 1);
        if (normalized.endsWith(":")) throw invalid();
        try {
            return new URI(normalized);
        } catch (URISyntaxException malformed) {
            throw invalid();
        }
    }

    private static boolean isLoopbackHost(String host) {
        return "localhost".equals(host) || "127.0.0.1".equals(host) || "[::1]".equals(host) || "::1".equals(host);
    }

    private static Path absolutePath(String text) {
        if (text.length() > MAX_PATH_CHARS || text.chars().anyMatch(Character::isISOControl)) throw invalid();
        Path parsed;
        try {
            parsed = Path.of(text);
        } catch (InvalidPathException malformed) {
            throw invalid();
        }
        if (!parsed.isAbsolute()) throw invalid();
        return parsed.normalize();
    }

    private static char[] keystorePassword(String raw) {
        if (raw == null
                || raw.isBlank()
                || raw.length() > MAX_SECRET_CHARS
                || raw.chars().anyMatch(Character::isWhitespace)
                || raw.chars().anyMatch(Character::isISOControl)) {
            throw invalid();
        }
        return raw.toCharArray();
    }

    private static Duration timeout(String raw) {
        String text = value(raw);
        if (text == null) return DEFAULT_TIMEOUT;
        if (!DIGITS.matcher(text).matches()) throw invalid();
        long parsed = Long.parseLong(text);
        if (parsed < MIN_TIMEOUT_MS || parsed > MAX_TIMEOUT_MS) throw invalid();
        return Duration.ofMillis(parsed);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("BOOTSTRAP_CONFIGURATION_INVALID");
    }
}
