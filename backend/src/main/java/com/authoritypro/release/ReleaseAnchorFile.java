package com.authoritypro.release;

import com.authoritypro.platform.runtime.application.ProvenanceVerifier.TrustAnchor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Release-side reader of the platform trust anchor file. It mirrors the offline P2 validator
 * ({@code tools/release-trust-anchors.mjs}) and the Java verifier rules: public material only,
 * closed fields, Ed25519 SubjectPublicKeyInfo keys, one key id per file, one trust level per anchor
 * and continuous per-level rotation windows. It is read-only and adds no anchor source.
 */
public final class ReleaseAnchorFile {
    public static final String ANCHORS_VERSION = "0.1.0";
    public static final String ANCHORS_RELATIVE_PATH = "release/trust-anchors.json";
    public static final List<String> ROOT_FIELDS = List.of("trustAnchorsVersion", "anchors");
    public static final List<String> ANCHOR_FIELDS =
            List.of("keyId", "algorithm", "publicKey", "trustLevel", "status", "notBefore", "notAfter");
    public static final List<String> TRUST_LEVELS = List.of("platform-first-party", "approved-module-package");
    public static final List<String> ANCHOR_STATUSES = List.of("active", "revoked");
    public static final String SIGNATURE_ALGORITHM = "Ed25519";

    private static final int MAX_ANCHORS = 256;
    private static final int MAX_TEXT = 256;
    private static final int MAX_ENCODED = 128;
    private static final int MAX_FILE = 64 * 1024;
    private static final Pattern KEY_ID = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern INSTANT = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$");
    private static final List<String> PROHIBITED = List.of(
            "<script",
            "javascript:",
            "data:text/html",
            "eval(",
            "new function",
            "class:",
            "jar:",
            "password=",
            "secret=",
            "token=",
            "-----begin",
            "bearer ");
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    private ReleaseAnchorFile() {}

    public static List<TrustAnchor> load(Path file) {
        JsonNode root = parse(readBounded(file));
        closed(root, ROOT_FIELDS);
        JsonNode version = root.get("trustAnchorsVersion");
        if (!version.isTextual()) refuse("INVALID_RECORD");
        if (!ANCHORS_VERSION.equals(version.asString())) refuse("ANCHORS_VERSION_UNSUPPORTED");
        JsonNode array = root.get("anchors");
        if (!array.isArray()) refuse("INVALID_RECORD");
        if (array.size() > MAX_ANCHORS) refuse("SIZE_LIMIT_EXCEEDED");
        List<TrustAnchor> anchors = new ArrayList<>();
        Set<String> keyIds = new HashSet<>();
        for (JsonNode item : array) {
            TrustAnchor anchor = anchor(item);
            if (!keyIds.add(anchor.keyId())) refuse("TRUST_ANCHOR_INVALID");
            anchors.add(anchor);
        }
        assertContinuousTimeline(anchors);
        return List.copyOf(anchors);
    }

    private static TrustAnchor anchor(JsonNode item) {
        closed(item, ANCHOR_FIELDS);
        JsonNode notAfterNode = item.get("notAfter");
        String keyId = textual(item.get("keyId"));
        String algorithm = textual(item.get("algorithm"));
        String publicKey = textual(item.get("publicKey"));
        String trustLevel = textual(item.get("trustLevel"));
        String status = textual(item.get("status"));
        String notBefore = textual(item.get("notBefore"));
        String notAfter = notAfterNode == null || notAfterNode.isNull() ? null : textual(notAfterNode);
        for (String value : List.of(algorithm, trustLevel, status, notBefore)) scan(value);
        if (notAfter != null) scan(notAfter);
        if (!KEY_ID.matcher(keyId).matches()) refuse("TRUST_ANCHOR_INVALID");
        if (publicKey.length() > MAX_ENCODED) refuse("SIZE_LIMIT_EXCEEDED");
        byte[] encoded = canonicalBase64(publicKey);
        if (encoded == null || !keyId.equals(HexFormat.of().formatHex(sha256(encoded)))) {
            refuse("TRUST_ANCHOR_INVALID");
        }
        if (publicKey(encoded) == null) refuse("TRUST_ANCHOR_INVALID");
        if (!SIGNATURE_ALGORITHM.equals(algorithm)
                || !TRUST_LEVELS.contains(trustLevel)
                || !ANCHOR_STATUSES.contains(status)) {
            refuse("TRUST_ANCHOR_INVALID");
        }
        Instant start = instant(notBefore);
        Instant end = notAfter == null ? null : instant(notAfter);
        if (start == null || (notAfter != null && (end == null || end.isBefore(start)))) {
            refuse("TRUST_ANCHOR_INVALID");
        }
        return new TrustAnchor(keyId, algorithm, publicKey, trustLevel, status, notBefore, notAfter);
    }

    private static void assertContinuousTimeline(List<TrustAnchor> anchors) {
        for (String level : TRUST_LEVELS) {
            List<TrustAnchor> timeline = anchors.stream()
                    .filter(anchor -> level.equals(anchor.trustLevel()))
                    .sorted(Comparator.comparing((TrustAnchor anchor) -> instant(anchor.notBefore()))
                            .thenComparing(TrustAnchor::keyId))
                    .toList();
            Instant coveredUntil = null;
            boolean started = false;
            for (TrustAnchor entry : timeline) {
                Instant start = instant(entry.notBefore());
                if (started && coveredUntil != null && start.isAfter(coveredUntil)) refuse("ROTATION_GAP");
                if (!started || coveredUntil != null) {
                    coveredUntil = entry.notAfter() == null
                            ? null
                            : max(coveredUntil == null ? start : coveredUntil, instant(entry.notAfter()));
                }
                started = true;
            }
        }
    }

    private static Instant max(Instant left, Instant right) {
        return left.isAfter(right) ? left : right;
    }

    private static byte[] readBounded(Path file) {
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) refuse("ANCHORS_FILE_MISSING");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) refuse("ANCHORS_FILE_NOT_A_FILE");
        try {
            long size = Files.size(file);
            if (size <= 0 || size > MAX_FILE) refuse("ANCHORS_FILE_BOUNDS");
            return Files.readAllBytes(file);
        } catch (IOException unreadable) {
            refuse("ANCHORS_FILE_MISSING");
            return new byte[0];
        }
    }

    private static JsonNode parse(byte[] bytes) {
        JsonNode root;
        try {
            root = MAPPER.readTree(bytes);
        } catch (RuntimeException invalid) {
            refuse("ANCHORS_INVALID_JSON");
            return null;
        }
        if (root == null || !root.isObject()) refuse("INVALID_RECORD");
        return root;
    }

    private static void closed(JsonNode object, List<String> fields) {
        if (object == null || !object.isObject()) refuse("INVALID_RECORD");
        for (Map.Entry<String, JsonNode> property : object.properties()) {
            if (!fields.contains(property.getKey())) refuse("UNKNOWN_FIELD");
        }
        for (String field : fields) {
            if (object.get(field) == null) refuse("MISSING_FIELD");
        }
    }

    private static String textual(JsonNode value) {
        if (value == null || !value.isTextual()) refuse("TRUST_ANCHOR_INVALID");
        return value.asString();
    }

    private static void scan(String value) {
        if (value.length() > MAX_TEXT) refuse("SIZE_LIMIT_EXCEEDED");
        String lower = value.toLowerCase(Locale.ROOT);
        for (String marker : PROHIBITED) {
            if (lower.contains(marker)) refuse("UNSUPPORTED_PACKAGE_CONTENT");
        }
    }

    private static byte[] canonicalBase64(String value) {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return Base64.getEncoder().encodeToString(decoded).equals(value) ? decoded : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static java.security.PublicKey publicKey(byte[] encoded) {
        try {
            return KeyFactory.getInstance(SIGNATURE_ALGORITHM).generatePublic(new X509EncodedKeySpec(encoded));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            return null;
        }
    }

    private static Instant instant(String value) {
        if (value == null || !INSTANT.matcher(value).matches()) return null;
        try {
            Instant parsed = Instant.parse(value);
            return parsed.toString().equals(value) ? parsed : null;
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

    private static byte[] sha256(byte[] content) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(content);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", unavailable);
        }
    }

    private static void refuse(String code) {
        throw new ReleaseGateException(code);
    }
}
