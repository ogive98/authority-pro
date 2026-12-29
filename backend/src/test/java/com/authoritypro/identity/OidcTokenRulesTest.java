package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.domain.OidcTokenRefusedException;
import com.authoritypro.platform.identity.domain.OidcTokenRules;
import com.authoritypro.platform.identity.domain.OidcTokenRules.VerifiedIdToken;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OidcTokenRulesTest {
    private static final String ISSUER = "https://control.example.test";
    private static final String CLIENT = "authority-pro-local";
    private static final String EDITION = "pro";
    private static final String AUDIENCE = "authority-control-center";
    private static final String NONCE = "nonce-value";
    private static final String SUBJECT = "0c3d4f7a-6a08-4a0f-9e3b-6d2f1b4c5a6e";
    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private static Map<String, Object> idClaims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", ISSUER);
        claims.put("sub", SUBJECT);
        claims.put("aud", CLIENT);
        claims.put("azp", CLIENT);
        claims.put("iat", NOW.minusSeconds(5).getEpochSecond());
        claims.put("exp", NOW.plusSeconds(300).getEpochSecond());
        claims.put("auth_time", NOW.minusSeconds(5).getEpochSecond());
        claims.put("nonce", NONCE);
        claims.put("name", "Ada Operator");
        claims.put("preferred_username", "ada@example.test");
        claims.put("email", "Ada@Example.Test");
        claims.put("email_verified", Boolean.TRUE);
        claims.put("authority_edition", EDITION);
        return claims;
    }

    private static Map<String, Object> accessClaims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", ISSUER);
        claims.put("sub", SUBJECT);
        claims.put("aud", AUDIENCE);
        claims.put("client_id", CLIENT);
        claims.put("scope", "openid profile email offline_access");
        claims.put("iat", NOW.minusSeconds(5).getEpochSecond());
        claims.put("exp", NOW.plusSeconds(300).getEpochSecond());
        claims.put("jti", "token-id");
        claims.put("authority_edition", EDITION);
        return claims;
    }

    private static VerifiedIdToken verifyId(Map<String, Object> claims) {
        return OidcTokenRules.verifyIdToken(claims, ISSUER, CLIENT, NONCE, EDITION, NOW);
    }

    private static void verifyAccess(Map<String, Object> claims) {
        OidcTokenRules.verifyAccessToken(claims, ISSUER, AUDIENCE, CLIENT, SUBJECT, EDITION, NOW);
    }

    private static void refusedId(Map<String, Object> claims) {
        assertThrows(OidcTokenRefusedException.class, () -> verifyId(claims));
    }

    private static void refusedAccess(Map<String, Object> claims) {
        assertThrows(OidcTokenRefusedException.class, () -> verifyAccess(claims));
    }

    @Test
    void acceptsAValidIdTokenAndNormalizesTheEmail() {
        VerifiedIdToken token = verifyId(idClaims());
        assertEquals(SUBJECT, token.subject());
        assertEquals("ada@example.test", token.email());
        assertEquals("Ada Operator", token.name());
    }

    @Test
    void acceptsAnAudienceListContainingOnlyTheClient() {
        Map<String, Object> claims = idClaims();
        claims.put("aud", List.of(CLIENT));
        assertEquals(SUBJECT, verifyId(claims).subject());
    }

    @Test
    void acceptsATokenWithinTheClockSkewAndFallsBackForTheName() {
        Map<String, Object> claims = idClaims();
        claims.put("exp", NOW.minusSeconds(30).getEpochSecond());
        claims.put("iat", NOW.plusSeconds(30).getEpochSecond());
        claims.remove("name");
        VerifiedIdToken token = verifyId(claims);
        assertEquals("ada@example.test", token.name());
        claims.put("name", "   ");
        assertEquals("ada@example.test", verifyId(claims).name());
        claims.put("name", "n".repeat(300));
        assertEquals(128, verifyId(claims).name().length());
        claims.put("name", 42);
        assertEquals("ada@example.test", verifyId(claims).name());
    }

    @Test
    void refusesIdTokensWithWrongIssuerAudienceOrAzp() {
        Map<String, Object> claims = idClaims();
        claims.put("iss", "https://other.example.test");
        refusedId(claims);
        claims = idClaims();
        claims.put("aud", "other-client");
        refusedId(claims);
        claims = idClaims();
        claims.put("aud", List.of(CLIENT, "other-client"));
        refusedId(claims);
        claims = idClaims();
        claims.put("aud", List.of());
        refusedId(claims);
        claims = idClaims();
        claims.remove("aud");
        refusedId(claims);
        claims = idClaims();
        claims.put("azp", "other-client");
        refusedId(claims);
    }

    @Test
    void refusesIdTokensWithInvalidSubjectTimesOrNonce() {
        Map<String, Object> claims = idClaims();
        claims.put("sub", " ");
        refusedId(claims);
        claims = idClaims();
        claims.put("sub", "s".repeat(129));
        refusedId(claims);
        claims = idClaims();
        claims.put("exp", NOW.minusSeconds(61).getEpochSecond());
        refusedId(claims);
        claims = idClaims();
        claims.put("iat", NOW.plusSeconds(61).getEpochSecond());
        refusedId(claims);
        claims = idClaims();
        claims.put("exp", NOW.plusSeconds(300).getEpochSecond() + 0.5);
        refusedId(claims);
        claims = idClaims();
        claims.remove("exp");
        refusedId(claims);
        claims = idClaims();
        claims.put("nonce", "other-nonce");
        refusedId(claims);
        claims = idClaims();
        claims.remove("nonce");
        refusedId(claims);
        assertThrows(
                OidcTokenRefusedException.class,
                () -> OidcTokenRules.verifyIdToken(idClaims(), ISSUER, CLIENT, null, EDITION, NOW));
    }

    @Test
    void refusesUnverifiedInvalidOrForeignEditionIdentities() {
        Map<String, Object> claims = idClaims();
        claims.put("email_verified", Boolean.FALSE);
        refusedId(claims);
        claims = idClaims();
        claims.remove("email_verified");
        refusedId(claims);
        claims = idClaims();
        claims.put("email_verified", "true");
        refusedId(claims);
        claims = idClaims();
        claims.put("email", "not-an-email");
        refusedId(claims);
        claims = idClaims();
        claims.put("email", "ada @example.test");
        refusedId(claims);
        claims = idClaims();
        claims.remove("email");
        refusedId(claims);
        claims = idClaims();
        claims.put("authority_edition", "standard");
        refusedId(claims);
        claims = idClaims();
        claims.remove("authority_edition");
        refusedId(claims);
    }

    @Test
    void acceptsAValidAccessToken() {
        verifyAccess(accessClaims());
        Map<String, Object> claims = accessClaims();
        claims.put("scope", "profile openid");
        verifyAccess(claims);
        claims.put("scope", "  openid  ");
        verifyAccess(claims);
    }

    @Test
    void refusesAccessTokensWithMismatchedBindings() {
        Map<String, Object> claims = accessClaims();
        claims.put("iss", "https://other.example.test");
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("aud", "other-audience");
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("aud", List.of(AUDIENCE));
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("client_id", "other-client");
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("sub", "another-subject");
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("scope", "profile email");
        refusedAccess(claims);
        claims = accessClaims();
        claims.remove("scope");
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("authority_edition", "standard");
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("exp", NOW.minusSeconds(61).getEpochSecond());
        refusedAccess(claims);
        claims = accessClaims();
        claims.put("iat", NOW.plusSeconds(61).getEpochSecond());
        refusedAccess(claims);
        claims = accessClaims();
        claims.remove("sub");
        refusedAccess(claims);
    }

    @Test
    void normalizesAndValidatesEmails() {
        assertEquals("ada@example.test", OidcTokenRules.normalizeEmail("  Ada@Example.TEST "));
        for (String invalid : new String[] {null, "", "a@", "@b", "ab", "@", "a b@c", "no-at-sign"}) {
            assertThrows(OidcTokenRefusedException.class, () -> OidcTokenRules.normalizeEmail(invalid));
        }
        assertThrows(OidcTokenRefusedException.class, () -> OidcTokenRules.normalizeEmail("a".repeat(320) + "@b"));
    }

    @Test
    void comparesSecretsInConstantTime() {
        assertTrue(OidcTokenRules.constantTimeEquals("same", "same"));
        assertFalse(OidcTokenRules.constantTimeEquals("same", "diff"));
        assertFalse(OidcTokenRules.constantTimeEquals("same", null));
        assertFalse(OidcTokenRules.constantTimeEquals(null, "same"));
        assertFalse(OidcTokenRules.constantTimeEquals(null, null));
    }

    @Test
    void keepsTheClockSkewAtSixtySeconds() {
        assertEquals(60, OidcTokenRules.CLOCK_SKEW.getSeconds());
    }
}
