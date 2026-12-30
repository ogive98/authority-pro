package com.authoritypro.platform.identity.application;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Fail-closed configuration of the Authority Pro confidential OIDC client. All required keys
 * come from one allowlisted family; a partial configuration refuses startup instead of silently
 * disabling federation, and secret values are never echoed in a refusal.
 */
public record OidcSettings(
        boolean enabled,
        String issuer,
        String clientId,
        String clientSecret,
        URI redirectUri,
        String webOrigin,
        String edition,
        String audience) {
    public static final String ISSUER_ENV = "AUTHORITY_PRO_OIDC_ISSUER";
    public static final String CLIENT_ID_ENV = "AUTHORITY_PRO_OIDC_CLIENT_ID";
    public static final String CLIENT_SECRET_ENV = "AUTHORITY_PRO_OIDC_CLIENT_SECRET";
    public static final String CLIENT_SECRET_FILE_ENV = "AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE";
    public static final String REDIRECT_URI_ENV = "AUTHORITY_PRO_OIDC_REDIRECT_URI";
    public static final String WEB_ORIGIN_ENV = "AUTHORITY_PRO_OIDC_WEB_ORIGIN";
    public static final String EDITION_ENV = "AUTHORITY_PRO_OIDC_EDITION";
    public static final String AUDIENCE_ENV = "AUTHORITY_PRO_OIDC_AUDIENCE";
    public static final List<String> ENVIRONMENT_KEYS = List.of(
            ISSUER_ENV,
            CLIENT_ID_ENV,
            CLIENT_SECRET_ENV,
            CLIENT_SECRET_FILE_ENV,
            REDIRECT_URI_ENV,
            WEB_ORIGIN_ENV,
            EDITION_ENV,
            AUDIENCE_ENV);
    public static final String DEFAULT_EDITION = "pro";
    public static final String DEFAULT_AUDIENCE = "authority-control-center";
    public static final String SCOPE = "openid profile email offline_access";

    private static final Pattern CLIENT_ID = Pattern.compile("^[a-z0-9][a-z0-9-]{2,63}$");
    private static final Pattern EDITION = Pattern.compile("^[a-z0-9][a-z0-9-]{1,31}$");
    private static final int MAX_SECRET_CHARS = 512;
    private static final int MAX_SECRET_FILE_BYTES = 4096;
    private static final int MAX_URI_CHARS = 512;

    public static OidcSettings disabled() {
        return new OidcSettings(false, null, null, null, null, null, DEFAULT_EDITION, DEFAULT_AUDIENCE);
    }

    public static OidcSettings from(Map<String, String> environment) {
        boolean any = ENVIRONMENT_KEYS.stream().anyMatch(key -> value(environment.get(key)) != null);
        if (!any) return disabled();
        String issuer = stripTrailingSlash(required(environment, ISSUER_ENV));
        if (!isAllowedAbsolute(issuer, false)) throw invalid();
        String clientId = required(environment, CLIENT_ID_ENV);
        if (!CLIENT_ID.matcher(clientId).matches()) throw invalid();
        String secretValue = value(environment.get(CLIENT_SECRET_ENV));
        String secretFile = value(environment.get(CLIENT_SECRET_FILE_ENV));
        if ((secretValue == null) == (secretFile == null)) throw invalid();
        String clientSecret = secretValue != null ? secretValue : readSecretFile(secretFile);
        if (clientSecret.length() > MAX_SECRET_CHARS
                || clientSecret.chars().anyMatch(Character::isWhitespace)
                || clientSecret.chars().anyMatch(Character::isISOControl)) {
            throw invalid();
        }
        URI redirectUri;
        String rawRedirect = required(environment, REDIRECT_URI_ENV);
        if (!isAllowedAbsolute(rawRedirect, true)) throw invalid();
        URI parsedRedirect = parse(rawRedirect);
        if (parsedRedirect.getRawQuery() != null
                || parsedRedirect.getRawPath() == null
                || parsedRedirect.getRawPath().isEmpty()
                || parsedRedirect.getRawPath().equals("/")) {
            throw invalid();
        }
        redirectUri = parsedRedirect;
        String webOrigin = stripTrailingSlash(required(environment, WEB_ORIGIN_ENV));
        URI parsedOrigin = parse(webOrigin);
        if (!isAllowedAbsolute(webOrigin, false)
                || (parsedOrigin.getRawPath() != null
                        && !parsedOrigin.getRawPath().isEmpty())) {
            throw invalid();
        }
        String edition = optional(environment, EDITION_ENV, DEFAULT_EDITION);
        if (!EDITION.matcher(edition).matches()) throw invalid();
        String audience = optional(environment, AUDIENCE_ENV, DEFAULT_AUDIENCE);
        if (audience.length() > 128 || audience.chars().anyMatch(Character::isWhitespace)) throw invalid();
        return new OidcSettings(
                true, issuer, clientId, clientSecret, redirectUri, parsedOrigin.toString(), edition, audience);
    }

    private static String readSecretFile(String rawPath) {
        byte[] bytes = null;
        try {
            Path path = Path.of(rawPath);
            if (!path.isAbsolute()) throw invalid();
            BasicFileAttributes attributes =
                    Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (attributes.isSymbolicLink()
                    || !attributes.isRegularFile()
                    || attributes.size() <= 0
                    || attributes.size() > MAX_SECRET_FILE_BYTES) {
                throw invalid();
            }
            try (InputStream input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
                bytes = input.readNBytes(MAX_SECRET_FILE_BYTES + 1);
            }
            if (bytes.length == 0 || bytes.length > MAX_SECRET_FILE_BYTES) throw invalid();
            int length = bytes.length;
            if (bytes[length - 1] == '\n') {
                length--;
                if (length > 0 && bytes[length - 1] == '\r') length--;
            }
            if (length == 0) throw invalid();
            for (int index = 0; index < length; index++) {
                if (bytes[index] == 0 || bytes[index] == '\r' || bytes[index] == '\n') throw invalid();
            }
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, 0, length))
                    .toString();
        } catch (IOException | RuntimeException exception) {
            throw invalid();
        } finally {
            if (bytes != null) Arrays.fill(bytes, (byte) 0);
        }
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

    private static String stripTrailingSlash(String value) {
        String out = value;
        while (out.endsWith("/")) out = out.substring(0, out.length() - 1);
        if (out.isEmpty()) throw invalid();
        return out;
    }

    private static URI parse(String value) {
        if (value.length() > MAX_URI_CHARS || value.indexOf('*') >= 0) throw invalid();
        try {
            return new URI(value);
        } catch (URISyntaxException malformed) {
            throw invalid();
        }
    }

    private static boolean isAllowedAbsolute(String value, boolean allowQuery) {
        URI uri = parse(value);
        if (!uri.isAbsolute()
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null) {
            return false;
        }
        if (!allowQuery && uri.getRawQuery() != null) return false;
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if ("https".equals(scheme)) return true;
        if (!"http".equals(scheme)) return false;
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        return "localhost".equals(host) || "127.0.0.1".equals(host) || "[::1]".equals(host) || "::1".equals(host);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("OIDC_CONFIGURATION_INVALID");
    }
}
