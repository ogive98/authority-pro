package com.authoritypro.platform.identity.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure claim rules for the Authority Control Center id_token and access_token. Every expected
 * value is supplied by the caller; nothing is inferred from the token itself.
 */
public final class OidcTokenRules {
    public static final Duration CLOCK_SKEW = Duration.ofSeconds(60);
    private static final int MAX_SUBJECT_CHARS = 128;
    private static final int MAX_EMAIL_CHARS = 320;
    private static final int MAX_NAME_CHARS = 128;

    private OidcTokenRules() {}

    public record VerifiedIdToken(String subject, String email, String name) {}

    public static VerifiedIdToken verifyIdToken(
            Map<String, Object> claims,
            String issuer,
            String clientId,
            String expectedNonce,
            String expectedEdition,
            Instant now) {
        if (!issuer.equals(claims.get("iss"))) throw refused();
        if (!audienceIsOnly(claims.get("aud"), clientId)) throw refused();
        if (claims.containsKey("azp") && !clientId.equals(claims.get("azp"))) throw refused();
        String subject = requiredString(claims, "sub", MAX_SUBJECT_CHARS);
        checkTimes(claims, now);
        String nonce = requiredString(claims, "nonce", 256);
        if (!constantTimeEquals(nonce, expectedNonce)) throw refused();
        if (!Boolean.TRUE.equals(claims.get("email_verified"))) throw refused();
        String email = normalizeEmail(requiredString(claims, "email", MAX_EMAIL_CHARS));
        if (!expectedEdition.equals(claims.get("authority_edition"))) throw refused();
        String name = optionalName(claims.get("name"), email);
        return new VerifiedIdToken(subject, email, name);
    }

    public static void verifyAccessToken(
            Map<String, Object> claims,
            String issuer,
            String audience,
            String clientId,
            String expectedSubject,
            String expectedEdition,
            Instant now) {
        if (!issuer.equals(claims.get("iss"))) throw refused();
        if (!audience.equals(claims.get("aud"))) throw refused();
        if (!clientId.equals(claims.get("client_id"))) throw refused();
        String subject = requiredString(claims, "sub", MAX_SUBJECT_CHARS);
        if (!constantTimeEquals(subject, expectedSubject)) throw refused();
        String scope = requiredString(claims, "scope", 512);
        if (!List.of(scope.trim().split("\\s+")).contains("openid")) throw refused();
        if (!expectedEdition.equals(claims.get("authority_edition"))) throw refused();
        checkTimes(claims, now);
    }

    public static String normalizeEmail(String raw) {
        if (raw == null) throw refused();
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() < 3
                || trimmed.length() > MAX_EMAIL_CHARS
                || !trimmed.contains("@")
                || trimmed.startsWith("@")
                || trimmed.endsWith("@")
                || trimmed.chars().anyMatch(Character::isWhitespace)) {
            throw refused();
        }
        return trimmed;
    }

    public static boolean constantTimeEquals(String presented, String expected) {
        if (presented == null || expected == null) return false;
        return MessageDigest.isEqual(
                presented.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }

    private static void checkTimes(Map<String, Object> claims, Instant now) {
        long exp = epochSeconds(claims.get("exp"));
        long iat = epochSeconds(claims.get("iat"));
        if (now.isAfter(Instant.ofEpochSecond(exp).plus(CLOCK_SKEW))) throw refused();
        if (Instant.ofEpochSecond(iat).minus(CLOCK_SKEW).isAfter(now)) throw refused();
    }

    private static long epochSeconds(Object value) {
        if (!(value instanceof Number number)) throw refused();
        double asDouble = number.doubleValue();
        long seconds = number.longValue();
        if (asDouble != (double) seconds) throw refused();
        return seconds;
    }

    private static boolean audienceIsOnly(Object aud, String clientId) {
        if (aud instanceof String single) return clientId.equals(single);
        if (aud instanceof Collection<?> values && !values.isEmpty()) {
            return values.stream().allMatch(element -> clientId.equals(element));
        }
        return false;
    }

    private static String requiredString(Map<String, Object> claims, String name, int maxChars) {
        Object value = claims.get(name);
        if (!(value instanceof String text)) throw refused();
        if (text.isBlank() || text.length() > maxChars) throw refused();
        return text;
    }

    private static String optionalName(Object value, String fallback) {
        if (!(value instanceof String text)) return fallback;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return fallback;
        return trimmed.length() <= MAX_NAME_CHARS ? trimmed : trimmed.substring(0, MAX_NAME_CHARS);
    }

    private static OidcTokenRefusedException refused() {
        return new OidcTokenRefusedException();
    }
}
