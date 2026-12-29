package com.authoritypro.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.infrastructure.oidc.EdDsaJwtVerifier;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class EdDsaJwtVerifierTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Instant START = Instant.parse("2026-12-25T10:00:00Z");

    private static final class TestClock extends Clock {
        private Instant now = START;

        void advance(Duration amount) {
            now = now.plus(amount);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static KeyPair keyPair() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String base64Url(String text) {
        return base64Url(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String rawPublicKey(PublicKey key) {
        byte[] encoded = key.getEncoded();
        byte[] raw = new byte[32];
        System.arraycopy(encoded, encoded.length - 32, raw, 0, 32);
        return base64Url(raw);
    }

    private static String jwks(String kid, PublicKey key) {
        return "{\"keys\":[{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"x\":\"" + rawPublicKey(key) + "\",\"kid\":\"" + kid
                + "\",\"use\":\"sig\",\"alg\":\"EdDSA\"}]}";
    }

    private static Map<String, PublicKey> keys(String kid, KeyPair pair) {
        return Map.of(kid, pair.getPublic());
    }

    private static String sign(String headerJson, String payloadJson, KeyPair pair) throws Exception {
        String signingInput = base64Url(headerJson) + "." + base64Url(payloadJson);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        return signingInput + "." + base64Url(signer.sign());
    }

    private static String token(String kid, String payloadJson, KeyPair pair) throws Exception {
        return sign("{\"alg\":\"EdDSA\",\"typ\":\"JWT\",\"kid\":\"" + kid + "\"}", payloadJson, pair);
    }

    private static final String PAYLOAD = "{\"iss\":\"https://control.example.test\",\"sub\":\"subject-1\"}";

    @Test
    void verifiesASignedEdDsaTokenAndReturnsFlatClaims() throws Exception {
        KeyPair pair = keyPair();
        EdDsaJwtVerifier verifier = new EdDsaJwtVerifier(() -> keys("k1", pair), MAPPER, new TestClock());
        Map<String, Object> claims = verifier.verify(token("k1", PAYLOAD, pair));
        assertEquals("https://control.example.test", claims.get("iss"));
        assertEquals("subject-1", claims.get("sub"));
    }

    @Test
    void convertsNestedClaimsAndRejectsNonIntegralNumbers() throws Exception {
        KeyPair pair = keyPair();
        EdDsaJwtVerifier verifier = new EdDsaJwtVerifier(() -> keys("k1", pair), MAPPER, new TestClock());
        String payload =
                "{\"sub\":\"s\",\"n\":42,\"ok\":true,\"nothing\":null,\"list\":[\"a\",1],\"obj\":{\"inner\":\"v\"}}";
        Map<String, Object> claims = verifier.verify(token("k1", payload, pair));
        assertEquals(42L, claims.get("n"));
        assertEquals(Boolean.TRUE, claims.get("ok"));
        assertTrue(claims.containsKey("nothing"));
        assertEquals(List.of("a", 1L), claims.get("list"));
        assertEquals(Map.of("inner", "v"), claims.get("obj"));
        OidcException fractional =
                assertThrows(OidcException.class, () -> verifier.verify(token("k1", "{\"n\":1.5}", pair)));
        assertEquals(OidcException.Kind.TOKEN_INVALID, fractional.kind());
    }

    @Test
    void refusesATokenSignedByAnotherKeyOrWithATamperedPayload() throws Exception {
        KeyPair trusted = keyPair();
        KeyPair attacker = keyPair();
        EdDsaJwtVerifier verifier = new EdDsaJwtVerifier(() -> keys("k1", trusted), MAPPER, new TestClock());
        String forged = token("k1", PAYLOAD, attacker);
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> verifier.verify(forged)).kind());
        String genuine = token("k1", PAYLOAD, trusted);
        String[] parts = genuine.split("\\.");
        String tampered = parts[0] + "." + base64Url("{\"iss\":\"https://evil.example.test\"}") + "." + parts[2];
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> verifier.verify(tampered))
                        .kind());
        String badSignature = parts[0] + "." + parts[1] + "." + base64Url(new byte[64]);
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> verifier.verify(badSignature))
                        .kind());
    }

    @Test
    void refusesMalformedTokensAndForbiddenHeaders() throws Exception {
        KeyPair pair = keyPair();
        EdDsaJwtVerifier verifier = new EdDsaJwtVerifier(() -> keys("k1", pair), MAPPER, new TestClock());
        for (String malformed : new String[] {null, "", "a.b", "a.b.c.d", "!!!.@@@.###", "x".repeat(16385)}) {
            assertEquals(
                    OidcException.Kind.TOKEN_INVALID,
                    assertThrows(OidcException.class, () -> verifier.verify(malformed))
                            .kind());
        }
        for (String header : new String[] {
            "{\"alg\":\"none\",\"kid\":\"k1\"}",
            "{\"alg\":\"ES256\",\"kid\":\"k1\"}",
            "{\"alg\":\"EdDSA\",\"kid\":\"\"}",
            "{\"alg\":\"EdDSA\",\"kid\":\"k1\",\"jku\":\"https://evil.example.test/jwks\"}",
            "{\"alg\":\"EdDSA\",\"kid\":\"k1\",\"jwk\":{}}",
            "{\"alg\":\"EdDSA\",\"kid\":\"k1\",\"x5u\":\"https://evil.example.test/cert\"}",
            "{\"alg\":\"EdDSA\",\"kid\":\"k1\",\"crit\":[\"exp\"]}",
            "[]"
        }) {
            String jwt = sign(header, PAYLOAD, pair);
            assertEquals(
                    OidcException.Kind.TOKEN_INVALID,
                    assertThrows(OidcException.class, () -> verifier.verify(jwt))
                            .kind(),
                    header);
        }
        StringBuilder oversized = new StringBuilder("{\"alg\":\"EdDSA\",\"kid\":\"k1\"");
        for (int index = 0; index < 20; index++)
            oversized.append(",\"x").append(index).append("\":1");
        String oversizedHeader = oversized.append("}").toString();
        String jwt = sign(oversizedHeader, PAYLOAD, pair);
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> verifier.verify(jwt)).kind());
    }

    @Test
    void cachesKeysAndRefreshesAfterTheTtl() throws Exception {
        KeyPair pair = keyPair();
        TestClock clock = new TestClock();
        AtomicInteger fetches = new AtomicInteger();
        EdDsaJwtVerifier verifier = new EdDsaJwtVerifier(
                () -> {
                    fetches.incrementAndGet();
                    return keys("k1", pair);
                },
                MAPPER,
                clock);
        String jwt = token("k1", PAYLOAD, pair);
        assertNotNull(verifier.verify(jwt));
        assertNotNull(verifier.verify(jwt));
        assertEquals(1, fetches.get());
        clock.advance(Duration.ofMinutes(5));
        assertNotNull(verifier.verify(jwt));
        assertEquals(1, fetches.get());
        clock.advance(Duration.ofSeconds(1));
        assertNotNull(verifier.verify(jwt));
        assertEquals(2, fetches.get());
    }

    @Test
    void refreshesForAnUnknownKidOnlyAfterTheRefreshFloor() throws Exception {
        KeyPair first = keyPair();
        KeyPair second = keyPair();
        TestClock clock = new TestClock();
        AtomicInteger fetches = new AtomicInteger();
        List<Map<String, PublicKey>> responses = new ArrayList<>();
        responses.add(keys("k1", first));
        Map<String, PublicKey> rotated = new HashMap<>(keys("k1", first));
        rotated.put("k2", second.getPublic());
        responses.add(rotated);
        EdDsaJwtVerifier verifier = new EdDsaJwtVerifier(
                () -> responses.get(Math.min(fetches.getAndIncrement(), responses.size() - 1)), MAPPER, clock);
        assertNotNull(verifier.verify(token("k1", PAYLOAD, first)));
        assertEquals(1, fetches.get());
        String rotatedToken = token("k2", PAYLOAD, second);
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> verifier.verify(rotatedToken))
                        .kind());
        assertEquals(1, fetches.get());
        clock.advance(Duration.ofSeconds(30));
        assertNotNull(verifier.verify(rotatedToken));
        assertEquals(2, fetches.get());
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> verifier.verify(token("unknown", PAYLOAD, first)))
                        .kind());
    }

    @Test
    void reportsProviderUnavailabilityWhenTheJwksCannotBeLoaded() throws Exception {
        KeyPair pair = keyPair();
        String jwt = token("k1", PAYLOAD, pair);
        EdDsaJwtVerifier failing = new EdDsaJwtVerifier(
                () -> {
                    throw new IllegalStateException("network down");
                },
                MAPPER,
                new TestClock());
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> failing.verify(jwt)).kind());
        EdDsaJwtVerifier empty = new EdDsaJwtVerifier(() -> Map.of(), MAPPER, new TestClock());
        assertEquals(
                OidcException.Kind.PROVIDER_UNAVAILABLE,
                assertThrows(OidcException.class, () -> empty.verify(jwt)).kind());
        EdDsaJwtVerifier propagating = new EdDsaJwtVerifier(
                () -> {
                    throw OidcException.tokenInvalid();
                },
                MAPPER,
                new TestClock());
        assertEquals(
                OidcException.Kind.TOKEN_INVALID,
                assertThrows(OidcException.class, () -> propagating.verify(jwt)).kind());
    }

    @Test
    void parsesJwksAndSkipsUnsupportedEntries() throws Exception {
        KeyPair pair = keyPair();
        JsonNode document = MAPPER.readTree(("{\"keys\":["
                        + "{\"kty\":\"RSA\",\"kid\":\"ignored\",\"n\":\"x\",\"e\":\"AQAB\"},"
                        + "{\"kty\":\"OKP\",\"crv\":\"X25519\",\"kid\":\"ignored2\",\"x\":\""
                        + rawPublicKey(pair.getPublic()) + "\"},"
                        + "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"kid\":\"k1\",\"x\":\""
                        + rawPublicKey(pair.getPublic()) + "\",\"use\":\"enc\"},"
                        + "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"kid\":\"k1\",\"x\":\""
                        + rawPublicKey(pair.getPublic()) + "\",\"use\":\"sig\",\"alg\":\"EdDSA\"},"
                        + "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"kid\":\"short\",\"x\":\"AAAA\"},"
                        + "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"kid\":\"k1\",\"x\":\""
                        + rawPublicKey(pair.getPublic()) + "\"}"
                        + "]}")
                .getBytes(StandardCharsets.UTF_8));
        Map<String, PublicKey> parsed = EdDsaJwtVerifier.parseJwks(document);
        assertEquals(1, parsed.size());
        assertNotNull(parsed.get("k1"));
    }

    @Test
    void refusesMalformedJwksDocuments() throws Exception {
        for (String invalid : new String[] {
            "[]",
            "{}",
            "{\"keys\":{}}",
            "{\"keys\":[]}",
            "{\"keys\":[{\"kty\":\"RSA\"}]}",
            "{\"keys\":[{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"kid\":\"k1\",\"x\":\"AAAA\"}]}"
        }) {
            JsonNode document = MAPPER.readTree(invalid.getBytes(StandardCharsets.UTF_8));
            IllegalArgumentException failure =
                    assertThrows(IllegalArgumentException.class, () -> EdDsaJwtVerifier.parseJwks(document), invalid);
            assertEquals("JWKS_INVALID", failure.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> EdDsaJwtVerifier.parseJwks(null));
        StringBuilder many = new StringBuilder("{\"keys\":[");
        for (int index = 0; index < 33; index++) {
            if (index > 0) many.append(',');
            many.append("{\"kty\":\"RSA\"}");
        }
        many.append("]}");
        JsonNode tooMany = MAPPER.readTree(many.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals(
                "JWKS_INVALID",
                assertThrows(IllegalArgumentException.class, () -> EdDsaJwtVerifier.parseJwks(tooMany))
                        .getMessage());
        assertFalse(jwks("k1", keyPair().getPublic()).isEmpty());
    }
}
