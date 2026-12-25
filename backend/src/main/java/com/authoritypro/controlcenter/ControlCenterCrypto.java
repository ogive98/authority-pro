package com.authoritypro.controlcenter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.EdECPrivateKey;
import java.security.interfaces.EdECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** JDK-only Ed25519, SHA-256 and canonical JSON primitives for the Control Center protocol. */
public final class ControlCenterCrypto {
    public static final String ALGORITHM = "Ed25519";
    private static final int SIGNATURE_BYTES = 64;

    private ControlCenterCrypto() {}

    public static String sha256Hex(String text) {
        return sha256Hex(text.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException("SHA-256_UNAVAILABLE", unavailable);
        }
    }

    public static String canonicalJson(JsonNode value) {
        StringBuilder out = new StringBuilder();
        writeCanonical(value, out);
        return out.toString();
    }

    private static void writeCanonical(JsonNode value, StringBuilder out) {
        if (value == null || value.isNull()) {
            out.append("null");
        } else if (value.isBoolean()) {
            out.append(value.asBoolean());
        } else if (value.isString()) {
            appendJsonString(value.asString(), out);
        } else if (value.isNumber()) {
            out.append(value.toString());
        } else if (value.isArray()) {
            out.append('[');
            for (int index = 0; index < value.size(); index++) {
                if (index > 0) out.append(',');
                writeCanonical(value.get(index), out);
            }
            out.append(']');
        } else if (value.isObject()) {
            List<Map.Entry<String, JsonNode>> properties = new ArrayList<>(value.properties());
            properties.sort(Comparator.comparing(Map.Entry::getKey));
            out.append('{');
            for (int index = 0; index < properties.size(); index++) {
                if (index > 0) out.append(',');
                Map.Entry<String, JsonNode> property = properties.get(index);
                appendJsonString(property.getKey(), out);
                out.append(':');
                writeCanonical(property.getValue(), out);
            }
            out.append('}');
        } else {
            out.append("null");
        }
    }

    private static void appendJsonString(String text, StringBuilder out) {
        out.append('"');
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            switch (character) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (character < 0x20) {
                        out.append(String.format("\\u%04x", (int) character));
                    } else {
                        out.append(character);
                    }
                }
            }
        }
        out.append('"');
    }

    public static String payloadHash(JsonNode document) {
        return sha256Hex(canonicalJson(document.get("payload")));
    }

    public static Instant instant(String value) {
        if (value == null) return null;
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

    public static PublicKey publicKeyFromSpkiBase64(String spkiBase64) {
        if (spkiBase64 == null || spkiBase64.isBlank()) return null;
        try {
            byte[] der = Base64.getDecoder().decode(spkiBase64);
            PublicKey key = KeyFactory.getInstance(ALGORITHM).generatePublic(new X509EncodedKeySpec(der));
            return key instanceof EdECPublicKey ? key : null;
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            return null;
        }
    }

    public static String publicKeySpkiBase64(PublicKey key) {
        return Base64.getEncoder().encodeToString(key.getEncoded());
    }

    /** SHA-256 hex of the SPKI DER bytes; same value as the Control Center keyFingerprint. */
    public static String fingerprint(String spkiBase64) {
        try {
            return sha256Hex(Base64.getDecoder().decode(spkiBase64));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    public static boolean verifyEnvelope(JsonNode envelope, String publicKeySpkiBase64) {
        try {
            if (envelope == null || !envelope.isObject()) return false;
            JsonNode version = envelope.get("v");
            JsonNode algorithm = envelope.get("alg");
            JsonNode keyId = envelope.get("keyId");
            JsonNode signatureNode = envelope.get("signature");
            JsonNode payload = envelope.get("payload");
            if (version == null
                    || !version.isIntegralNumber()
                    || version.asInt() != 1
                    || algorithm == null
                    || !algorithm.isString()
                    || !"ed25519".equals(algorithm.asString())
                    || keyId == null
                    || !keyId.isString()
                    || signatureNode == null
                    || !signatureNode.isString()
                    || payload == null
                    || !payload.isObject()) {
                return false;
            }
            PublicKey publicKey = publicKeyFromSpkiBase64(publicKeySpkiBase64);
            if (publicKey == null) return false;
            byte[] signature = Base64.getUrlDecoder().decode(signatureNode.asString());
            if (signature.length != SIGNATURE_BYTES) return false;
            Signature verifier = Signature.getInstance(ALGORITHM);
            verifier.initVerify(publicKey);
            verifier.update(canonicalJson(payload).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(signature);
        } catch (GeneralSecurityException | RuntimeException invalid) {
            return false;
        }
    }

    public static PrivateKey decodePrivateKey(String raw) {
        if (raw == null) return null;
        try {
            String value = raw.replace("\\n", "\n").trim();
            if (value.isEmpty()) return null;
            String encoded = value.contains("-----BEGIN")
                    ? value.replaceAll("-----[^-]+-----", "").replaceAll("\\s+", "")
                    : value.replaceAll("\\s+", "");
            byte[] der = Base64.getDecoder().decode(encoded);
            PrivateKey key = KeyFactory.getInstance(ALGORITHM).generatePrivate(new PKCS8EncodedKeySpec(der));
            return key instanceof EdECPrivateKey ? key : null;
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            return null;
        }
    }

    public static PrivateKey loadPrivateKey(Path path) throws IOException {
        if (path == null) return null;
        return decodePrivateKey(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static String signInstallationRequest(
            PrivateKey privateKey, String method, String path, long timestampMs, String rawBody) {
        String message = method.toUpperCase() + "\n" + path + "\n" + timestampMs + "\n" + sha256Hex(rawBody);
        try {
            Signature signer = Signature.getInstance(ALGORITHM);
            signer.initSign(privateKey);
            signer.update(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signer.sign());
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("SIGNATURE_UNAVAILABLE", failure);
        }
    }
}
