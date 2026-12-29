package com.authoritypro.platform.identity.infrastructure.oidc;

import com.authoritypro.platform.identity.application.OidcException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Verifies EdDSA (Ed25519) compact JWTs against a cached JWKS. Only the JDK crypto stack is used;
 * the cache refreshes lazily on expiry or on an unknown key id, never on every request.
 */
public final class EdDsaJwtVerifier {
    public interface JwksFetcher {
        Map<String, PublicKey> fetch();
    }

    private static final String ED25519_SPKI_PREFIX = "302a300506032b6570032100";
    private static final Set<String> FORBIDDEN_HEADERS = Set.of("jwk", "jku", "x5u", "x5c", "crit");
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration REFRESH_FLOOR = Duration.ofSeconds(30);
    private static final int MAX_TOKEN_CHARS = 16384;

    private final JwksFetcher fetcher;
    private final JsonMapper mapper;
    private final Clock clock;
    private volatile Map<String, PublicKey> keys = Map.of();
    private volatile Instant fetchedAt = Instant.EPOCH;

    public EdDsaJwtVerifier(JwksFetcher fetcher, JsonMapper mapper, Clock clock) {
        this.fetcher = fetcher;
        this.mapper = mapper;
        this.clock = clock;
    }

    public Map<String, Object> verify(String jwt) {
        if (jwt == null || jwt.length() > MAX_TOKEN_CHARS) throw OidcException.tokenInvalid();
        String[] parts = jwt.split("\\.", -1);
        if (parts.length != 3) throw OidcException.tokenInvalid();
        JsonNode header;
        JsonNode payload;
        byte[] signature;
        try {
            header = mapper.readTree(java.util.Base64.getUrlDecoder().decode(parts[0]));
            payload = mapper.readTree(java.util.Base64.getUrlDecoder().decode(parts[1]));
            signature = java.util.Base64.getUrlDecoder().decode(parts[2]);
        } catch (RuntimeException malformed) {
            throw OidcException.tokenInvalid();
        }
        if (header == null || !header.isObject() || header.size() > 16) throw OidcException.tokenInvalid();
        for (String forbidden : FORBIDDEN_HEADERS) {
            if (header.has(forbidden)) throw OidcException.tokenInvalid();
        }
        JsonNode alg = header.get("alg");
        JsonNode kid = header.get("kid");
        if (alg == null || !alg.isString() || !"EdDSA".equals(alg.asString())) throw OidcException.tokenInvalid();
        if (kid == null
                || !kid.isString()
                || kid.asString().isBlank()
                || kid.asString().length() > 128) {
            throw OidcException.tokenInvalid();
        }
        PublicKey key = lookup(kid.asString());
        boolean valid;
        try {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(key);
            verifier.update((parts[0] + "." + parts[1]).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            valid = verifier.verify(signature);
        } catch (GeneralSecurityException | RuntimeException failure) {
            throw OidcException.tokenInvalid();
        }
        if (!valid) throw OidcException.tokenInvalid();
        if (payload == null || !payload.isObject()) throw OidcException.tokenInvalid();
        Object claims = toJava(payload, 0);
        if (!(claims instanceof Map<?, ?> map)) throw OidcException.tokenInvalid();
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            result.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return result;
    }

    private PublicKey lookup(String kid) {
        Instant now = clock.instant();
        Map<String, PublicKey> snapshot = keys;
        PublicKey cached = snapshot.get(kid);
        boolean expired = Duration.between(fetchedAt, now).compareTo(CACHE_TTL) > 0;
        boolean unknownAndRefreshable = cached == null
                && !snapshot.isEmpty()
                && Duration.between(fetchedAt, now).compareTo(REFRESH_FLOOR) >= 0;
        if (cached != null && !expired) return cached;
        if (cached == null && !snapshot.isEmpty() && !unknownAndRefreshable) throw OidcException.tokenInvalid();
        synchronized (this) {
            Instant current = clock.instant();
            Map<String, PublicKey> latest = keys;
            boolean needsFetch = latest.isEmpty()
                    || Duration.between(fetchedAt, current).compareTo(CACHE_TTL) > 0
                    || (cached == null && Duration.between(fetchedAt, current).compareTo(REFRESH_FLOOR) >= 0);
            if (needsFetch) {
                Map<String, PublicKey> fresh;
                try {
                    fresh = fetcher.fetch();
                } catch (OidcException refusal) {
                    throw refusal;
                } catch (RuntimeException failure) {
                    throw OidcException.providerUnavailable(failure);
                }
                if (fresh == null || fresh.isEmpty()) throw OidcException.providerUnavailable(null);
                keys = Map.copyOf(fresh);
                fetchedAt = current;
            }
        }
        PublicKey resolved = keys.get(kid);
        if (resolved == null) throw OidcException.tokenInvalid();
        return resolved;
    }

    /** Parses {@code {"keys":[...]}} into usable Ed25519 keys; unsupported entries are skipped. */
    public static Map<String, PublicKey> parseJwks(JsonNode document) {
        if (document == null || !document.isObject()) throw new IllegalArgumentException("JWKS_INVALID");
        JsonNode list = document.get("keys");
        if (list == null || !list.isArray() || list.size() > 32) throw new IllegalArgumentException("JWKS_INVALID");
        Map<String, PublicKey> parsed = new LinkedHashMap<>();
        for (int index = 0; index < list.size(); index++) {
            PublicKey key = parseKey(list.get(index));
            if (key != null) parsed.putIfAbsent(keyId(list.get(index)), key);
        }
        if (parsed.isEmpty()) throw new IllegalArgumentException("JWKS_INVALID");
        return parsed;
    }

    private static PublicKey parseKey(JsonNode jwk) {
        if (jwk == null || !jwk.isObject()) return null;
        if (!textEquals(jwk, "kty", "OKP") || !textEquals(jwk, "crv", "Ed25519")) return null;
        if (jwk.has("use") && !textEquals(jwk, "use", "sig")) return null;
        if (jwk.has("alg") && !textEquals(jwk, "alg", "EdDSA")) return null;
        String x = text(jwk, "x");
        String kid = text(jwk, "kid");
        if (x == null || kid == null || x.length() > 128) return null;
        try {
            byte[] raw = java.util.Base64.getUrlDecoder().decode(x);
            if (raw.length != 32) return null;
            byte[] prefix = HexFormat.of().parseHex(ED25519_SPKI_PREFIX);
            byte[] encoded = new byte[prefix.length + raw.length];
            System.arraycopy(prefix, 0, encoded, 0, prefix.length);
            System.arraycopy(raw, 0, encoded, prefix.length, raw.length);
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encoded));
        } catch (GeneralSecurityException | RuntimeException unsupported) {
            return null;
        }
    }

    private static String keyId(JsonNode jwk) {
        return text(jwk, "kid");
    }

    private static boolean textEquals(JsonNode object, String field, String expected) {
        return expected.equals(text(object, field));
    }

    private static String text(JsonNode object, String field) {
        JsonNode value = object.get(field);
        return value != null && value.isString() ? value.asString() : null;
    }

    private static Object toJava(JsonNode node, int depth) {
        if (depth > 6 || node == null) throw OidcException.tokenInvalid();
        if (node.isString()) return node.asString();
        if (node.isBoolean()) return node.asBoolean();
        if (node.isIntegralNumber()) return node.asLong();
        if (node.isNumber()) throw OidcException.tokenInvalid();
        if (node.isNull()) return null;
        if (node.isArray()) {
            if (node.size() > 32) throw OidcException.tokenInvalid();
            List<Object> values = new ArrayList<>(node.size());
            for (int index = 0; index < node.size(); index++) {
                values.add(toJava(node.get(index), depth + 1));
            }
            return values;
        }
        if (node.isObject()) {
            if (node.size() > 64) throw OidcException.tokenInvalid();
            Map<String, Object> values = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> property : node.properties()) {
                values.put(property.getKey(), toJava(property.getValue(), depth + 1));
            }
            return values;
        }
        throw OidcException.tokenInvalid();
    }
}
