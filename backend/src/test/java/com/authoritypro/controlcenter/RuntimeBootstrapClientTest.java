package com.authoritypro.controlcenter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Key material is ephemeral: every pair is generated in JVM memory per test and never written
 * outside the per-test temporary cache directory. The client library stays outside all Spring
 * beans, environment reads and ADR-0032 gates.
 */
class RuntimeBootstrapClientTest {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();
    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Set<String> DOCUMENT_LICENSE_STATES = Set.of("ACTIVE", "GRACE", "EXPIRED");

    @TempDir
    Path tempDir;

    private static KeyPair keyPair() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static String spki(KeyPair keys) {
        return ControlCenterCrypto.publicKeySpkiBase64(keys.getPublic());
    }

    private static String signUrl(ObjectNode payload, PrivateKey key) {
        try {
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(key);
            signer.update(ControlCenterCrypto.canonicalJson(payload).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static ObjectNode signedEnvelope(String keyId, ObjectNode payload, PrivateKey key) {
        ObjectNode envelope = MAPPER.createObjectNode();
        envelope.put("v", 1);
        envelope.put("alg", "ed25519");
        envelope.put("keyId", keyId);
        envelope.set("payload", payload);
        envelope.put("signature", signUrl(payload, key));
        return envelope;
    }

    private static ObjectNode objectNode(String key, String value) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put(key, value);
        return node;
    }

    private static final class Fixture {
        final KeyPair bundleKeys = keyPair();
        final KeyPair otherKeys = keyPair();
        final KeyPair installationKeys = keyPair();
        final String bundleKeyId = "cc-signing-active";
        final String otherKeyId = "cc-signing-retired";
        final String assignmentId = "assignment-001";
        final ExpectedBinding expected =
                new ExpectedBinding("inst-001", "instance-001", "customer-001", "PRO", "PRODUCTION");
        final URI baseUrl = URI.create("https://control.example.test");
        final Path cachePath;
        final ObjectNode licensePayload = MAPPER.createObjectNode();
        final ObjectNode entitlementPayload = MAPPER.createObjectNode();
        final ObjectNode bundlePayload = MAPPER.createObjectNode();
        List<TrustedKey> trustedKeys;
        String licenseState = "ACTIVE";
        String entitlementState = "ACTIVE";
        boolean includeLicenseDocument = true;
        boolean includeEntitlementDocument = true;
        Instant clock = NOW;
        ObjectNode body;

        Fixture(Path cachePath) {
            this.cachePath = cachePath;
            trustedKeys = List.of(
                    new TrustedKey(bundleKeyId, spki(bundleKeys), "ACTIVE"),
                    new TrustedKey(otherKeyId, spki(otherKeys), "RETIRED"));
            licensePayload.put("customerId", expected.customerId());
            licensePayload.put("edition", expected.edition());
            licensePayload.put("expiresAt", NOW.plus(Duration.ofDays(1)).toString());
            licensePayload.put("graceDays", 2);
            entitlementPayload.put("assignmentId", assignmentId);
            entitlementPayload.put("customerId", expected.customerId());
            entitlementPayload.put("instanceId", expected.instanceId());
            entitlementPayload.put(
                    "effectiveFrom", NOW.minus(Duration.ofDays(1)).toString());
            entitlementPayload.put("expiresAt", NOW.plus(Duration.ofDays(30)).toString());
            entitlementPayload.putArray("modules").add("billing").add("stock");
            entitlementPayload.putObject("limits").put("users", 25);
            bundlePayload.put("bundleVersion", 1);
            bundlePayload.put("issuer", ControlCenterProtocol.ISSUER);
            bundlePayload.put("installationId", expected.installationId());
            bundlePayload.put("instanceId", expected.instanceId());
            bundlePayload.put("customerId", expected.customerId());
            bundlePayload.put("edition", expected.edition());
            bundlePayload.put("environment", expected.environment());
            bundlePayload.put("issuedAt", NOW.minusSeconds(600).toString());
            bundlePayload.put("refreshAfter", NOW.plusSeconds(300).toString());
            bundlePayload.put("offlineCacheUntil", NOW.plus(Duration.ofDays(40)).toString());
            reissue();
        }

        void reissue() {
            boolean licenseNeedsDocument = DOCUMENT_LICENSE_STATES.contains(licenseState);
            if (licenseNeedsDocument) {
                bundlePayload.put(
                        "licenseDocumentHash",
                        ControlCenterCrypto.sha256Hex(ControlCenterCrypto.canonicalJson(licensePayload)));
            } else {
                bundlePayload.remove("licenseDocumentHash");
            }
            if ("ACTIVE".equals(entitlementState)) {
                bundlePayload.put(
                        "entitlementDocumentHash",
                        ControlCenterCrypto.sha256Hex(ControlCenterCrypto.canonicalJson(entitlementPayload)));
            } else {
                bundlePayload.remove("entitlementDocumentHash");
            }
            bundlePayload.put("licenseState", licenseState);
            bundlePayload.put("entitlementState", entitlementState);
            ObjectNode bundle = signedEnvelope(bundleKeyId, bundlePayload, bundleKeys.getPrivate());
            ObjectNode signing = MAPPER.createObjectNode();
            signing.put("algorithm", "ed25519");
            signing.put("keyId", bundleKeyId);
            signing.put("publicKey", spki(bundleKeys));
            ObjectNode installation = objectNode("id", expected.installationId());
            ObjectNode instance = objectNode("id", expected.instanceId());
            instance.put("customerId", expected.customerId());
            instance.put("edition", expected.edition());
            instance.put("environment", expected.environment());
            ObjectNode customer = objectNode("id", expected.customerId());
            ObjectNode licenseSection = objectNode("state", licenseState);
            if (includeLicenseDocument) {
                licenseSection.set("document", signedEnvelope(bundleKeyId, licensePayload, bundleKeys.getPrivate()));
            }
            ObjectNode entitlementSection = objectNode("state", entitlementState);
            entitlementSection.put("assignmentId", assignmentId);
            if (includeEntitlementDocument) {
                entitlementSection.set(
                        "document", signedEnvelope(bundleKeyId, entitlementPayload, bundleKeys.getPrivate()));
            }
            ObjectNode next = MAPPER.createObjectNode();
            next.set("bundle", bundle);
            next.set("signing", signing);
            next.set("installation", installation);
            next.set("instance", instance);
            next.set("customer", customer);
            next.set("license", licenseSection);
            next.set("entitlement", entitlementSection);
            body = next;
        }

        void resignBundle() {
            body.set("bundle", signedEnvelope(bundleKeyId, bundlePayload, bundleKeys.getPrivate()));
        }

        CacheStore.Cache cache() {
            return new CacheStore.Cache(
                    ControlCenterProtocol.CACHE_VERSION,
                    NOW.toString(),
                    expected,
                    trustedKeys,
                    bundlePayload.get("issuedAt").asString(),
                    body);
        }

        RuntimeBootstrapClient client(RuntimeBootstrapClient.HttpTransport transport) {
            return new RuntimeBootstrapClient(new RuntimeBootstrapClient.Config(
                    baseUrl,
                    expected.installationId(),
                    installationKeys.getPrivate(),
                    cachePath,
                    expected,
                    Duration.ofSeconds(2),
                    () -> clock,
                    transport));
        }
    }

    private static void writeCacheQuietly(Path path, CacheStore.Cache cache) {
        try {
            CacheStore.writeAtomic(path, cache);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static ArrayNode keyHistoryJson(List<TrustedKey> keys) {
        ArrayNode array = MAPPER.createArrayNode();
        for (TrustedKey key : keys) {
            ObjectNode entry = MAPPER.createObjectNode();
            entry.put("keyId", key.keyId());
            entry.put("publicKey", key.publicKey());
            if (key.status() != null) entry.put("status", key.status());
            array.add(entry);
        }
        return array;
    }

    private static RuntimeBootstrapClient.TransportResponse json(JsonNode body) {
        return new RuntimeBootstrapClient.TransportResponse(200, body.toString());
    }

    private static RuntimeBootstrapClient.HttpTransport serving(Fixture fixture, List<HttpRequest> seen) {
        return request -> {
            if (seen != null) seen.add(request);
            String path = request.uri().getPath();
            if (ControlCenterProtocol.BOOTSTRAP_PATH.equals(path)) return json(fixture.body);
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) return json(keyHistoryJson(fixture.trustedKeys));
            return new RuntimeBootstrapClient.TransportResponse(404, "{}");
        };
    }

    private static BootstrapVerifier.VerificationResult verify(Fixture fixture) {
        return BootstrapVerifier.verify(fixture.body, fixture.trustedKeys, fixture.expected, NOW, null);
    }

    private static BootstrapVerifier.Rejected assertRejected(
            BootstrapVerifier.VerificationResult result, String reason) {
        assertTrue(result instanceof BootstrapVerifier.Rejected, "expected rejection " + reason + " but got " + result);
        BootstrapVerifier.Rejected rejected = (BootstrapVerifier.Rejected) result;
        assertEquals(reason, rejected.reason());
        return rejected;
    }

    private static OfflineEvaluation assertDenied(OfflineEvaluation evaluation, String reason) {
        assertTrue(
                evaluation instanceof OfflineEvaluation.Denied, "expected denial " + reason + " but got " + evaluation);
        OfflineEvaluation.Denied denied = (OfflineEvaluation.Denied) evaluation;
        assertEquals(reason, denied.reason());
        return evaluation;
    }

    @Test
    void canonicalJsonSortsKeysAndHashesPayload() {
        JsonNode document = MAPPER.readTree("{\"payload\":{\"z\":1,\"a\":{\"y\":[true,null,\"x\"],\"b\":\"v\"}}}");
        assertEquals(
                "{\"a\":{\"b\":\"v\",\"y\":[true,null,\"x\"]},\"z\":1}",
                ControlCenterCrypto.canonicalJson(document.get("payload")));
        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                ControlCenterCrypto.sha256Hex("abc"));
        assertEquals(
                ControlCenterCrypto.sha256Hex(ControlCenterCrypto.canonicalJson(document.get("payload"))),
                ControlCenterCrypto.payloadHash(document));
    }

    @Test
    void envelopeVerificationDetectsTampering() {
        KeyPair keys = keyPair();
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("b", 1);
        payload.put("a", "x");
        ObjectNode envelope = signedEnvelope("key-1", payload, keys.getPrivate());
        assertTrue(ControlCenterCrypto.verifyEnvelope(envelope, spki(keys)));
        payload.put("a", "tampered");
        assertFalse(ControlCenterCrypto.verifyEnvelope(envelope, spki(keys)));
        assertFalse(ControlCenterCrypto.verifyEnvelope(null, spki(keys)));
        ObjectNode badVersion = signedEnvelope("key-1", payload, keys.getPrivate());
        badVersion.put("v", 2);
        assertFalse(ControlCenterCrypto.verifyEnvelope(badVersion, spki(keys)));
        ObjectNode badAlgorithm = signedEnvelope("key-1", payload, keys.getPrivate());
        badAlgorithm.put("alg", "rsa");
        assertFalse(ControlCenterCrypto.verifyEnvelope(badAlgorithm, spki(keys)));
        ObjectNode badSignature = signedEnvelope("key-1", payload, keys.getPrivate());
        badSignature.put("signature", "AAAA");
        assertFalse(ControlCenterCrypto.verifyEnvelope(badSignature, spki(keys)));
        assertFalse(ControlCenterCrypto.verifyEnvelope(envelope, "not-base64"));
    }

    @Test
    void privateKeyLoadingFingerprintAndSignedRequest() throws Exception {
        KeyPair keys = keyPair();
        String publicSpki = spki(keys);
        assertEquals(
                ControlCenterCrypto.sha256Hex(keys.getPublic().getEncoded()),
                ControlCenterCrypto.fingerprint(publicSpki));
        assertNull(ControlCenterCrypto.fingerprint("not-base64"));
        String raw = Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded());
        assertNotNull(ControlCenterCrypto.decodePrivateKey(raw));
        String pem = "-----BEGIN " + "PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[] {'\n'})
                        .encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END " + "PRIVATE KEY-----";
        assertNotNull(ControlCenterCrypto.decodePrivateKey(pem));
        assertNotNull(ControlCenterCrypto.decodePrivateKey(pem.replace("\n", "\\n")));
        assertNull(ControlCenterCrypto.decodePrivateKey("not-a-key"));
        assertNull(ControlCenterCrypto.decodePrivateKey("   "));
        assertNull(ControlCenterCrypto.loadPrivateKey(null));
        Path keyFile = tempDir.resolve("installation-key.pem");
        Files.writeString(keyFile, pem, StandardCharsets.UTF_8);
        assertNotNull(ControlCenterCrypto.loadPrivateKey(keyFile));
        String signature = ControlCenterCrypto.signInstallationRequest(
                keys.getPrivate(), "get", ControlCenterProtocol.BOOTSTRAP_PATH, 1_700_000_000_000L, "");
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(keys.getPublic());
        verifier.update(("GET\n" + ControlCenterProtocol.BOOTSTRAP_PATH + "\n1700000000000\n"
                        + ControlCenterCrypto.sha256Hex(""))
                .getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(signature)));
        assertEquals(Instant.parse("2026-12-25T10:00:00Z"), ControlCenterCrypto.instant("2026-12-25T10:00:00Z"));
        assertNull(ControlCenterCrypto.instant("not-a-timestamp"));
        assertNull(ControlCenterCrypto.instant(null));
    }

    @Test
    void verifierAcceptsValidBootstrapAndReportsDocumentSummary() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        BootstrapVerifier.VerificationResult result = BootstrapVerifier.verify(
                fixture.body, fixture.trustedKeys, fixture.expected, NOW, NOW.minusSeconds(3600));
        assertTrue(result instanceof BootstrapVerifier.Verified);
        BootstrapVerifier.Verified verified = (BootstrapVerifier.Verified) result;
        assertEquals("ACTIVE", verified.licenseState());
        assertEquals("ACTIVE", verified.entitlementState());
        assertEquals("assignment-001", verified.assignmentId());
        assertEquals("customer-001", verified.licensePayload().get("customerId").asString());
        assertEquals(
                "instance-001", verified.entitlementPayload().get("instanceId").asString());
    }

    @Test
    void verifierEnforcesSigningKeyStatusPolicy() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.trustedKeys = List.of(new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), null));
        assertRejected(verify(fixture), "BUNDLE_KEY_UNKNOWN");
        fixture.trustedKeys = List.of(new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), "DISABLED"));
        assertRejected(verify(fixture), "BUNDLE_KEY_UNKNOWN");
        fixture.trustedKeys = List.of(new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), "active"));
        assertRejected(verify(fixture), "BUNDLE_KEY_UNKNOWN");
        fixture.trustedKeys = List.of(
                new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), "RETIRED"),
                new TrustedKey(fixture.otherKeyId, spki(fixture.otherKeys), "DISABLED"));
        assertTrue(verify(fixture) instanceof BootstrapVerifier.Verified);
        fixture.trustedKeys = List.of(new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), "ACTIVE"));
        OfflineEvaluation cacheWithUnknownStatus = OfflineEvaluator.evaluate(
                new CacheStore.Cache(
                        ControlCenterProtocol.CACHE_VERSION,
                        NOW.toString(),
                        fixture.expected,
                        List.of(new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), "REVOKED")),
                        fixture.bundlePayload.get("issuedAt").asString(),
                        fixture.body),
                fixture.expected,
                NOW);
        assertDenied(cacheWithUnknownStatus, "BUNDLE_KEY_UNKNOWN");
    }

    @Test
    void verifierRejectsMissingOrMalformedBundle() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        assertRejected(
                BootstrapVerifier.verify(null, fixture.trustedKeys, fixture.expected, NOW, null), "BUNDLE_MISSING");
        assertRejected(
                BootstrapVerifier.verify(MAPPER.createObjectNode(), fixture.trustedKeys, fixture.expected, NOW, null),
                "BUNDLE_MISSING");
        fixture.body.remove("bundle");
        assertRejected(verify(fixture), "BUNDLE_MISSING");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("bundle")).put("v", 2);
        assertRejected(verify(fixture), "BUNDLE_FORMAT_INVALID");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("bundle")).remove("payload");
        assertRejected(verify(fixture), "BUNDLE_FORMAT_INVALID");
    }

    @Test
    void verifierRejectsUnknownSigningKeyAndSignature() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        ((ObjectNode) fixture.body.get("bundle")).put("keyId", "unknown-key");
        assertRejected(verify(fixture), "BUNDLE_KEY_UNKNOWN");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("bundle")).put("signature", "AAAA");
        assertRejected(verify(fixture), "BUNDLE_SIGNATURE_INVALID");
    }

    @Test
    void verifierRejectsSigningKeyMismatch() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        ((ObjectNode) fixture.body.get("signing")).put("publicKey", spki(fixture.otherKeys));
        assertRejected(verify(fixture), "BUNDLE_SIGNING_KEY_MISMATCH");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("signing")).put("algorithm", "rsa");
        assertRejected(verify(fixture), "BUNDLE_SIGNING_KEY_MISMATCH");
        fixture.reissue();
        fixture.body.remove("signing");
        assertRejected(verify(fixture), "BUNDLE_SIGNING_KEY_MISMATCH");
    }

    @Test
    void verifierRejectsWrongIssuerAndResponseConsistency() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.bundlePayload.put("issuer", "someone-else");
        fixture.reissue();
        assertRejected(verify(fixture), "BUNDLE_FORMAT_INVALID");
        fixture.bundlePayload.put("issuer", ControlCenterProtocol.ISSUER);
        fixture.bundlePayload.put("bundleVersion", 2);
        fixture.reissue();
        assertRejected(verify(fixture), "BUNDLE_FORMAT_INVALID");
        fixture.bundlePayload.put("bundleVersion", 1);
        fixture.reissue();
        ((ObjectNode) fixture.body.get("instance")).put("edition", "STARTER");
        assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("installation")).put("id", "other-installation");
        assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("customer")).put("id", "other-customer");
        assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH");
    }

    @Test
    void verifierRejectsPayloadBindingMismatch() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.bundlePayload.put("edition", "STARTER");
        fixture.reissue();
        assertEquals(
                "edition",
                assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH").detail());
        fixture.bundlePayload.put("edition", fixture.expected.edition());
        fixture.bundlePayload.put("installationId", "other-installation");
        fixture.reissue();
        assertEquals(
                "installationId",
                assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH").detail());
        fixture.bundlePayload.put("installationId", fixture.expected.installationId());
        fixture.bundlePayload.put("instanceId", "other-instance");
        fixture.reissue();
        assertEquals(
                "instanceId",
                assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH").detail());
        fixture.bundlePayload.put("instanceId", fixture.expected.instanceId());
        fixture.bundlePayload.put("customerId", "other-customer");
        fixture.reissue();
        assertEquals(
                "customerId",
                assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH").detail());
        fixture.bundlePayload.put("customerId", fixture.expected.customerId());
        fixture.bundlePayload.put("environment", "STAGING");
        fixture.reissue();
        assertEquals(
                "environment",
                assertRejected(verify(fixture), "BUNDLE_BINDING_MISMATCH").detail());
        assertRejected(
                BootstrapVerifier.verify(fixture.body, fixture.trustedKeys, null, NOW, null),
                "BUNDLE_BINDING_MISMATCH");
    }

    @Test
    void verifierRejectsInvalidStaleAndReplayedTimestamps() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.bundlePayload.put("issuedAt", "not-a-timestamp");
        fixture.reissue();
        assertRejected(verify(fixture), "BUNDLE_TIMESTAMP_INVALID");
        fixture.bundlePayload.put("issuedAt", NOW.minusSeconds(600).toString());
        fixture.reissue();
        assertRejected(
                BootstrapVerifier.verify(
                        fixture.body, fixture.trustedKeys, fixture.expected, NOW.plus(Duration.ofDays(41)), null),
                "BUNDLE_STALE");
        assertRejected(
                BootstrapVerifier.verify(
                        fixture.body,
                        fixture.trustedKeys,
                        fixture.expected,
                        NOW,
                        ControlCenterCrypto.instant(
                                fixture.bundlePayload.get("issuedAt").asString())),
                "BUNDLE_REPLAYED");
    }

    @Test
    void verifierRejectsInconsistentLicenseDocumentState() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.bundlePayload.put("licenseState", "GRACE");
        fixture.resignBundle();
        assertRejected(verify(fixture), "BUNDLE_DOCUMENT_INCONSISTENT");
        fixture.reissue();
        fixture.includeLicenseDocument = false;
        fixture.reissue();
        assertRejected(verify(fixture), "BUNDLE_DOCUMENT_INCONSISTENT");
    }

    @Test
    void verifierRejectsNonDocumentStatesWithUnexpectedHashOrDocument() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.licenseState = "NONE";
        fixture.includeLicenseDocument = false;
        fixture.reissue();
        assertTrue(verify(fixture) instanceof BootstrapVerifier.Verified);
        fixture.includeLicenseDocument = true;
        fixture.reissue();
        assertRejected(verify(fixture), "BUNDLE_DOCUMENT_INCONSISTENT");
        fixture.reissue();
        fixture.licenseState = "REVOKED";
        fixture.includeLicenseDocument = false;
        fixture.reissue();
        assertTrue(verify(fixture) instanceof BootstrapVerifier.Verified);
        fixture.bundlePayload.put("licenseDocumentHash", "00".repeat(32));
        fixture.resignBundle();
        assertRejected(verify(fixture), "BUNDLE_DOCUMENT_INCONSISTENT");
    }

    @Test
    void verifierRejectsLicenseDocumentFailures() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        ((ObjectNode) fixture.body.get("license").get("document")).put("v", 2);
        assertRejected(verify(fixture), "LICENSE_FORMAT_INVALID");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("license").get("document")).put("keyId", "unknown-key");
        assertRejected(verify(fixture), "LICENSE_KEY_UNKNOWN");
        fixture.reissue();
        ObjectNode licenseDocument = (ObjectNode) fixture.body.get("license").get("document");
        licenseDocument.set("payload", fixture.licensePayload);
        licenseDocument.put("signature", signUrl(fixture.licensePayload, fixture.otherKeys.getPrivate()));
        assertRejected(verify(fixture), "LICENSE_SIGNATURE_INVALID");
        fixture.reissue();
        fixture.bundlePayload.put("licenseDocumentHash", "00".repeat(32));
        fixture.resignBundle();
        assertRejected(verify(fixture), "LICENSE_HASH_MISMATCH");
        fixture.reissue();
        fixture.licensePayload.put("customerId", "other-customer");
        fixture.reissue();
        assertRejected(verify(fixture), "LICENSE_BINDING_MISMATCH");
    }

    @Test
    void verifierRejectsEntitlementDocumentFailures() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        ((ObjectNode) fixture.body.get("entitlement").get("document")).put("v", 2);
        assertRejected(verify(fixture), "ENTITLEMENT_FORMAT_INVALID");
        fixture.reissue();
        ((ObjectNode) fixture.body.get("entitlement").get("document")).put("keyId", "unknown-key");
        assertRejected(verify(fixture), "ENTITLEMENT_KEY_UNKNOWN");
        fixture.reissue();
        ObjectNode entitlementDocument =
                (ObjectNode) fixture.body.get("entitlement").get("document");
        entitlementDocument.set("payload", fixture.entitlementPayload);
        entitlementDocument.put("signature", signUrl(fixture.entitlementPayload, fixture.otherKeys.getPrivate()));
        assertRejected(verify(fixture), "ENTITLEMENT_SIGNATURE_INVALID");
        fixture.reissue();
        fixture.bundlePayload.put("entitlementDocumentHash", "00".repeat(32));
        fixture.resignBundle();
        assertRejected(verify(fixture), "ENTITLEMENT_HASH_MISMATCH");
        fixture.reissue();
        fixture.entitlementPayload.put("assignmentId", "other-assignment");
        fixture.reissue();
        assertRejected(verify(fixture), "ENTITLEMENT_BINDING_MISMATCH");
        fixture.entitlementPayload.put("assignmentId", fixture.assignmentId);
        fixture.reissue();
        ((ObjectNode) fixture.body.get("entitlement")).put("assignmentId", "other-assignment");
        assertRejected(verify(fixture), "ENTITLEMENT_BINDING_MISMATCH");
    }

    @Test
    void offlineAcceptsActiveLicenseAndEntitlement() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.bundlePayload.put("issuedAt", NOW.minusSeconds(600).toString());
        fixture.reissue();
        OfflineEvaluation evaluation = OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW);
        assertTrue(evaluation instanceof OfflineEvaluation.Usable);
        OfflineEvaluation.Usable usable = (OfflineEvaluation.Usable) evaluation;
        assertEquals("ACTIVE", usable.licenseState());
        assertEquals(List.of("billing", "stock"), usable.modules());
        assertEquals(25, usable.limits().get("users").asInt());
        assertEquals(fixture.bundlePayload.get("issuedAt").asString(), usable.issuedAt());
        assertEquals(fixture.bundlePayload.get("refreshAfter").asString(), usable.refreshAfter());
        assertEquals(fixture.bundlePayload.get("offlineCacheUntil").asString(), usable.offlineCacheUntil());
    }

    @Test
    void offlineReturnsGraceThenLicenseExpired() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        OfflineEvaluation.Usable atExpiry = (OfflineEvaluation.Usable)
                OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW.plus(Duration.ofDays(1)));
        assertEquals("ACTIVE", atExpiry.licenseState());
        OfflineEvaluation.Usable inGrace = (OfflineEvaluation.Usable) OfflineEvaluator.evaluate(
                fixture.cache(), fixture.expected, NOW.plus(Duration.ofDays(1)).plusSeconds(3600));
        assertEquals("GRACE", inGrace.licenseState());
        OfflineEvaluation.Usable atGraceEnd = (OfflineEvaluation.Usable)
                OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW.plus(Duration.ofDays(3)));
        assertEquals("GRACE", atGraceEnd.licenseState());
        assertDenied(
                OfflineEvaluator.evaluate(
                        fixture.cache(),
                        fixture.expected,
                        NOW.plus(Duration.ofDays(3)).plusSeconds(1)),
                "LICENSE_EXPIRED");
    }

    @Test
    void offlineRejectsRevokedRequiredAndInvalidLicense() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.licenseState = "REVOKED";
        fixture.includeLicenseDocument = false;
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "LICENSE_REVOKED");
        fixture.licenseState = "NONE";
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "LICENSE_REQUIRED");
        fixture.licenseState = "ACTIVE";
        fixture.includeLicenseDocument = true;
        fixture.licensePayload.put("expiresAt", "not-a-timestamp");
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "LICENSE_DOCUMENT_INVALID");
    }

    @Test
    void offlineRejectsInactiveEntitlement() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.entitlementState = "NONE";
        fixture.includeEntitlementDocument = false;
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "ENTITLEMENT_INACTIVE");
        fixture.entitlementState = "ACTIVE";
        fixture.includeEntitlementDocument = true;
        fixture.entitlementPayload.remove("expiresAt");
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "ENTITLEMENT_DOCUMENT_INVALID");
    }

    @Test
    void offlineRejectsNotEffectiveAndExpiredEntitlement() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.entitlementPayload.put(
                "effectiveFrom", NOW.plus(Duration.ofDays(2)).toString());
        fixture.entitlementPayload.put(
                "expiresAt", NOW.plus(Duration.ofDays(20)).toString());
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "ENTITLEMENT_NOT_EFFECTIVE");
        fixture.entitlementPayload.put(
                "effectiveFrom", NOW.minus(Duration.ofDays(2)).toString());
        fixture.entitlementPayload.put(
                "expiresAt", NOW.minus(Duration.ofDays(1)).toString());
        fixture.reissue();
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "ENTITLEMENT_EXPIRED");
    }

    @Test
    void offlineDefaultsEmptyModulesAndLimits() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.entitlementPayload.remove("modules");
        fixture.entitlementPayload.remove("limits");
        fixture.reissue();
        OfflineEvaluation.Usable usable =
                (OfflineEvaluation.Usable) OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW);
        assertEquals(List.of(), usable.modules());
        assertTrue(usable.limits().isObject());
        assertTrue(usable.limits().isEmpty());
    }

    @Test
    void offlineReportsCacheExpiredNoCacheAndTamperedCache() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        assertDenied(OfflineEvaluator.evaluate(null, fixture.expected, NOW), "NO_CACHE");
        CacheStore.Cache wrongVersion = new CacheStore.Cache(
                0,
                NOW.toString(),
                fixture.expected,
                fixture.trustedKeys,
                fixture.bundlePayload.get("issuedAt").asString(),
                fixture.body);
        assertDenied(OfflineEvaluator.evaluate(wrongVersion, fixture.expected, NOW), "NO_CACHE");
        assertDenied(
                OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW.plus(Duration.ofDays(41))),
                "CACHE_EXPIRED");
        fixture.body.set(
                "bundle", signedEnvelope(fixture.bundleKeyId, fixture.bundlePayload, fixture.otherKeys.getPrivate()));
        assertDenied(OfflineEvaluator.evaluate(fixture.cache(), fixture.expected, NOW), "BUNDLE_SIGNATURE_INVALID");
    }

    @Test
    void cacheStoreWritesAtomicallyRoundTripsAndOmitsPrivateKey() throws Exception {
        Fixture fixture = new Fixture(tempDir.resolve("nested").resolve("cache.json"));
        CacheStore.writeAtomic(fixture.cachePath, fixture.cache());
        assertTrue(Files.exists(fixture.cachePath));
        CacheStore.Cache loaded = CacheStore.read(fixture.cachePath).orElseThrow();
        assertEquals(ControlCenterProtocol.CACHE_VERSION, loaded.cacheVersion());
        assertEquals(fixture.expected, loaded.expected());
        assertEquals(fixture.bundlePayload.get("issuedAt").asString(), loaded.lastIssuedAt());
        assertEquals(2, loaded.trustedKeys().size());
        assertEquals(fixture.body, loaded.response());
        String cacheText = Files.readString(fixture.cachePath, StandardCharsets.UTF_8);
        assertFalse(cacheText.contains("PRIVATE KEY"));
        assertFalse(cacheText.contains(Base64.getEncoder()
                .encodeToString(fixture.installationKeys.getPrivate().getEncoded())));
        try (var list = Files.list(fixture.cachePath.getParent())) {
            assertEquals(1, list.count());
        }
        fixture.licensePayload.put("customerId", fixture.expected.customerId());
        CacheStore.writeAtomic(fixture.cachePath, fixture.cache());
        assertTrue(CacheStore.read(fixture.cachePath).isPresent());
    }

    @Test
    void cacheStoreReturnsEmptyForAbsentOrInvalidCache() throws Exception {
        Path missing = tempDir.resolve("missing.json");
        assertTrue(CacheStore.read(missing).isEmpty());
        Path invalidJson = tempDir.resolve("invalid.json");
        Files.writeString(invalidJson, "not json", StandardCharsets.UTF_8);
        assertTrue(CacheStore.read(invalidJson).isEmpty());
        Path wrongVersion = tempDir.resolve("wrong-version.json");
        Files.writeString(
                wrongVersion, "{\"cacheVersion\":2,\"trustedKeys\":[],\"lastIssuedAt\":\"x\",\"response\":{}}");
        assertTrue(CacheStore.read(wrongVersion).isEmpty());
        Path badKeys = tempDir.resolve("bad-keys.json");
        Files.writeString(badKeys, "{\"cacheVersion\":1,\"trustedKeys\":{},\"lastIssuedAt\":\"x\",\"response\":{}}");
        assertTrue(CacheStore.read(badKeys).isEmpty());
        Path badLastIssuedAt = tempDir.resolve("bad-issued.json");
        Files.writeString(
                badLastIssuedAt, "{\"cacheVersion\":1,\"trustedKeys\":[],\"lastIssuedAt\":1,\"response\":{}}");
        assertTrue(CacheStore.read(badLastIssuedAt).isEmpty());
        Fixture fixture = new Fixture(tempDir.resolve("tolerated.json"));
        ObjectNode root = (ObjectNode)
                MAPPER.readTree(
                        "{\"cacheVersion\":1,\"acceptedAt\":5,\"expected\":{},\"trustedKeys\":[],\"lastIssuedAt\":\"x\",\"response\":{}}");
        Files.writeString(tempDir.resolve("tolerated.json"), root.toString());
        CacheStore.Cache tolerated =
                CacheStore.read(tempDir.resolve("tolerated.json")).orElseThrow();
        assertNull(tolerated.acceptedAt());
        assertNull(tolerated.expected());
        assertNotNull(fixture);
    }

    @Test
    void clientRefreshRejectsKeyHistoryWithInvalidStatusAndKeepsCache() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client = fixture.client(serving(fixture, null));
        assertTrue(client.refresh().ok());
        String cachedIssuedAt = client.readCache().orElseThrow().lastIssuedAt();
        fixture.trustedKeys = List.of(
                new TrustedKey(fixture.bundleKeyId, spki(fixture.bundleKeys), "ACTIVE"),
                new TrustedKey("cc-signing-revoked", spki(fixture.otherKeys), "REVOKED"));
        fixture.clock = NOW.plusSeconds(600);
        fixture.bundlePayload.put("issuedAt", NOW.plusSeconds(590).toString());
        fixture.reissue();
        RefreshResult refused = client.refresh();
        assertFalse(refused.ok());
        assertEquals("KEY_HISTORY_INVALID", refused.reason());
        assertEquals("cc-signing-revoked", refused.detail());
        assertFalse(refused.purged());
        assertTrue(client.cacheExists());
        assertEquals(cachedIssuedAt, client.readCache().orElseThrow().lastIssuedAt());
    }

    @Test
    void clientRefreshSignsRequestVerifiesAndCaches() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        List<HttpRequest> seen = new ArrayList<>();
        RuntimeBootstrapClient client = fixture.client(serving(fixture, seen));
        RefreshResult result = client.refresh();
        assertTrue(result.ok());
        assertEquals(200, result.status());
        assertFalse(result.purged());
        assertEquals("ACTIVE", result.verified().licenseState());
        assertEquals(2, seen.size());
        HttpRequest bootstrap = seen.get(0);
        assertEquals("GET", bootstrap.method());
        assertEquals(
                "https://control.example.test" + ControlCenterProtocol.BOOTSTRAP_PATH,
                bootstrap.uri().toString());
        assertEquals(
                fixture.expected.installationId(),
                bootstrap.headers().firstValue("X-Installation-Id").orElseThrow());
        assertEquals(
                Long.toString(NOW.toEpochMilli()),
                bootstrap.headers().firstValue("X-Request-Timestamp").orElseThrow());
        String requestSignature =
                bootstrap.headers().firstValue("X-Request-Signature").orElseThrow();
        assertTrue(verifyRequestSignature(fixture, requestSignature, NOW.toEpochMilli()));
        assertTrue(client.cacheExists());
        CacheStore.Cache cached = client.readCache().orElseThrow();
        assertEquals(fixture.bundlePayload.get("issuedAt").asString(), cached.lastIssuedAt());
        assertEquals(ControlCenterProtocol.KEYS_HISTORY_PATH, seen.get(1).uri().getPath());
        assertTrue(client.evaluateOffline(NOW) instanceof OfflineEvaluation.Usable);
    }

    private static boolean verifyRequestSignature(Fixture fixture, String signature, long timestampMs) {
        try {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(fixture.installationKeys.getPublic());
            verifier.update(("GET\n" + ControlCenterProtocol.BOOTSTRAP_PATH + "\n" + timestampMs + "\n"
                            + ControlCenterCrypto.sha256Hex(""))
                    .getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    @Test
    void clientRefreshRejectsReplayAgainstCachedIssuedAt() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client = fixture.client(serving(fixture, null));
        assertTrue(client.refresh().ok());
        RefreshResult replay = client.refresh();
        assertFalse(replay.ok());
        assertEquals("BUNDLE_REPLAYED", replay.reason());
        assertEquals(200, replay.status());
        fixture.bundlePayload.put("issuedAt", NOW.minusSeconds(601).toString());
        fixture.reissue();
        assertEquals("BUNDLE_REPLAYED", client.refresh().reason());
        fixture.bundlePayload.put("issuedAt", NOW.minusSeconds(300).toString());
        fixture.reissue();
        fixture.clock = NOW.plusSeconds(10);
        assertTrue(client.refresh().ok());
    }

    @Test
    void clientRefreshPurgesCacheForRevocationCodes() {
        for (String code : ControlCenterProtocol.PURGE_CODES) {
            Fixture fixture = new Fixture(tempDir.resolve("purge-" + code.replace('.', '-') + ".json"));
            writeCacheQuietly(fixture.cachePath, fixture.cache());
            List<HttpRequest> seen = new ArrayList<>();
            RuntimeBootstrapClient client = fixture.client(request -> {
                seen.add(request);
                return new RuntimeBootstrapClient.TransportResponse(403, "{\"code\":\"" + code + "\"}");
            });
            RefreshResult result = client.refresh();
            assertFalse(result.ok());
            assertEquals(code, result.reason());
            assertEquals(403, result.status());
            assertTrue(result.purged());
            assertFalse(client.cacheExists());
            assertEquals(1, seen.size());
        }
    }

    @Test
    void clientRefreshKeepsCacheForNonPurge403AndOtherStatuses() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        writeCacheQuietly(fixture.cachePath, fixture.cache());
        AtomicInteger index = new AtomicInteger();
        List<HttpRequest> seen = new ArrayList<>();
        RuntimeBootstrapClient.HttpTransport transport = request -> {
            seen.add(request);
            return switch (index.getAndIncrement()) {
                case 0 -> new RuntimeBootstrapClient.TransportResponse(403, "{\"code\":\"CC.PERMISSION_DENIED\"}");
                case 1 -> new RuntimeBootstrapClient.TransportResponse(403, "{}");
                case 2 -> new RuntimeBootstrapClient.TransportResponse(403, "not-json");
                case 3 -> new RuntimeBootstrapClient.TransportResponse(503, "{\"code\":\"CC.UNAVAILABLE\"}");
                default -> new RuntimeBootstrapClient.TransportResponse(201, "{}");
            };
        };
        RuntimeBootstrapClient client = fixture.client(transport);
        RefreshResult denied = client.refresh();
        assertEquals("CC.PERMISSION_DENIED", denied.reason());
        assertFalse(denied.purged());
        assertTrue(client.cacheExists());
        assertEquals("FORBIDDEN", client.refresh().reason());
        assertEquals("FORBIDDEN", client.refresh().reason());
        RefreshResult unavailable = client.refresh();
        assertEquals("HTTP_503", unavailable.reason());
        assertEquals(503, unavailable.status());
        assertFalse(unavailable.purged());
        RefreshResult unexpected = client.refresh();
        assertEquals("HTTP_201", unexpected.reason());
        assertEquals(201, unexpected.status());
        assertTrue(client.cacheExists());
        assertTrue(seen.stream()
                .allMatch(request -> request.uri().getPath().equals(ControlCenterProtocol.BOOTSTRAP_PATH)));
    }

    @Test
    void clientRefreshReportsNetworkFailure() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client = fixture.client(request -> {
            throw new IOException("offline");
        });
        RefreshResult result = client.refresh();
        assertFalse(result.ok());
        assertEquals("NETWORK_ERROR", result.reason());
        assertEquals("offline", result.detail());
        assertNull(result.status());
    }

    @Test
    void clientRefreshReportsInterruptedNetworkFailure() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client = fixture.client(request -> {
            throw new InterruptedException("stopped");
        });
        RefreshResult result = client.refresh();
        assertEquals("NETWORK_ERROR", result.reason());
        assertEquals("interrupted", result.detail());
        assertTrue(Thread.interrupted());
    }

    @Test
    void clientRefreshReportsKeyHistoryUnavailable() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        AtomicInteger index = new AtomicInteger();
        RuntimeBootstrapClient.HttpTransport transport = request -> {
            if (index.getAndIncrement() == 0) return json(fixture.body);
            return new RuntimeBootstrapClient.TransportResponse(503, "{}");
        };
        RefreshResult result = fixture.client(transport).refresh();
        assertEquals("KEY_HISTORY_UNAVAILABLE", result.reason());
        assertFalse(result.purged());
        assertFalse(Files.exists(fixture.cachePath));
        RuntimeBootstrapClient.HttpTransport invalidBody = request -> {
            if (request.uri().getPath().equals(ControlCenterProtocol.BOOTSTRAP_PATH)) return json(fixture.body);
            return new RuntimeBootstrapClient.TransportResponse(200, "{}");
        };
        assertEquals(
                "KEY_HISTORY_UNAVAILABLE", fixture.client(invalidBody).refresh().reason());
        RuntimeBootstrapClient.HttpTransport throwsOnKeys = request -> {
            if (request.uri().getPath().equals(ControlCenterProtocol.BOOTSTRAP_PATH)) return json(fixture.body);
            throw new IOException("key history down");
        };
        assertEquals(
                "KEY_HISTORY_UNAVAILABLE",
                fixture.client(throwsOnKeys).refresh().reason());
        RuntimeBootstrapClient.HttpTransport interruptedOnKeys = request -> {
            if (request.uri().getPath().equals(ControlCenterProtocol.BOOTSTRAP_PATH)) return json(fixture.body);
            throw new InterruptedException("key history interrupted");
        };
        assertEquals(
                "KEY_HISTORY_UNAVAILABLE",
                fixture.client(interruptedOnKeys).refresh().reason());
        assertTrue(Thread.interrupted());
    }

    @Test
    void clientRefreshRejectsInvalidBootstrapWithoutWritingCache() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        fixture.body.set(
                "bundle", signedEnvelope(fixture.bundleKeyId, fixture.bundlePayload, fixture.otherKeys.getPrivate()));
        RefreshResult result = fixture.client(serving(fixture, null)).refresh();
        assertFalse(result.ok());
        assertEquals("BUNDLE_SIGNATURE_INVALID", result.reason());
        assertEquals(200, result.status());
        assertFalse(result.purged());
        assertFalse(Files.exists(fixture.cachePath));
    }

    @Test
    void clientRefreshReturnsCacheWriteFailedWhenTargetIsNotWritable() {
        Path directoryTarget = tempDir.resolve("cache-directory");
        try {
            Files.createDirectories(directoryTarget);
            Files.writeString(directoryTarget.resolve("marker.txt"), "keep");
        } catch (IOException unavailable) {
            throw new IllegalStateException(unavailable);
        }
        Fixture fixture = new Fixture(directoryTarget);
        RefreshResult result = fixture.client(serving(fixture, null)).refresh();
        assertFalse(result.ok());
        assertEquals("CACHE_WRITE_FAILED", result.reason());
        assertEquals(200, result.status());
    }

    @Test
    void clientFetchKeyHistoryFiltersEntriesAndHandlesFailures() throws Exception {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client = fixture.client(request -> new RuntimeBootstrapClient.TransportResponse(
                200,
                "[{\"keyId\":\"k1\",\"publicKey\":\"" + spki(fixture.bundleKeys) + "\",\"status\":\"ACTIVE\"},"
                        + "{\"keyId\":\"k2\",\"publicKey\":\"" + spki(fixture.otherKeys) + "\"},"
                        + "{\"keyId\":\"missing-public-key\"},{}]"));
        List<TrustedKey> keys = client.fetchKeyHistory();
        assertNotNull(keys);
        assertEquals(2, keys.size());
        assertNull(keys.get(1).status());
        RuntimeBootstrapClient notArray =
                fixture.client(request -> new RuntimeBootstrapClient.TransportResponse(200, "{}"));
        assertNull(notArray.fetchKeyHistory());
        RuntimeBootstrapClient invalidJson =
                fixture.client(request -> new RuntimeBootstrapClient.TransportResponse(200, "not-json"));
        assertNull(invalidJson.fetchKeyHistory());
        RuntimeBootstrapClient failing = fixture.client(request -> {
            throw new IOException("unreachable");
        });
        assertNull(failing.fetchKeyHistory());
        RuntimeBootstrapClient interrupted = fixture.client(request -> {
            throw new InterruptedException("stop");
        });
        assertNull(interrupted.fetchKeyHistory());
        assertTrue(Thread.interrupted());
        RuntimeBootstrapClient.SignedResponse signed = notArray.signedGet(ControlCenterProtocol.BOOTSTRAP_PATH);
        assertEquals(200, signed.status());
        assertTrue(signed.body().isObject());
        assertTrue(signed.body().isEmpty());
    }

    @Test
    void clientSignedGetReturnsEmptyBodyForNonJsonBody() throws Exception {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client =
                fixture.client(request -> new RuntimeBootstrapClient.TransportResponse(200, "not-json"));
        RuntimeBootstrapClient.SignedResponse signed = client.signedGet(ControlCenterProtocol.BOOTSTRAP_PATH);
        assertEquals(200, signed.status());
        assertTrue(signed.body().isObject());
        assertTrue(signed.body().isEmpty());
    }

    @Test
    void clientEvaluateOfflinePurgeAndNeedsRefresh() {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        RuntimeBootstrapClient client = fixture.client(serving(fixture, null));
        assertTrue(client.refresh().ok());
        assertTrue(client.evaluateOffline() instanceof OfflineEvaluation.Usable);
        assertTrue(client.evaluateOffline(NOW) instanceof OfflineEvaluation.Usable);
        JsonNode payload = fixture.bundlePayload;
        Instant refreshAfter =
                ControlCenterCrypto.instant(payload.get("refreshAfter").asString());
        assertFalse(RuntimeBootstrapClient.needsRefresh(payload, refreshAfter.minusSeconds(1)));
        assertTrue(RuntimeBootstrapClient.needsRefresh(payload, refreshAfter));
        assertTrue(RuntimeBootstrapClient.needsRefresh(MAPPER.createObjectNode(), NOW));
        assertTrue(RuntimeBootstrapClient.needsRefresh(null, NOW));
        client.purgeCache();
        assertFalse(client.cacheExists());
        assertTrue(client.readCache().isEmpty());
        assertDenied(client.evaluateOffline(NOW), "NO_CACHE");
        client.purgeCache();
    }

    @Test
    void clientConfigValidatesBaseUrlAndNormalizes() {
        KeyPair keys = keyPair();
        ExpectedBinding expected = new ExpectedBinding("i", "in", "c", "PRO", "PRODUCTION");
        Path cache = tempDir.resolve("cache.json");
        RuntimeBootstrapClient.Config https = new RuntimeBootstrapClient.Config(
                URI.create("https://control.example.test///"),
                "installation-1",
                keys.getPrivate(),
                cache,
                expected,
                null,
                null,
                null);
        assertEquals("https://control.example.test", https.baseUrl().toString());
        assertEquals(Duration.ofSeconds(10), https.timeout());
        assertNotNull(https.clock());
        assertNotNull(https.transport());
        RuntimeBootstrapClient.Config httpLocalhost = RuntimeBootstrapClient.Config.of(
                URI.create("http://localhost:8080/"), "installation-1", keys.getPrivate(), cache, expected);
        assertEquals("http://localhost:8080", httpLocalhost.baseUrl().toString());
        assertEquals(
                "http://127.0.0.1:8080",
                RuntimeBootstrapClient.Config.of(
                                URI.create("http://127.0.0.1:8080"), "i", keys.getPrivate(), cache, expected)
                        .baseUrl()
                        .toString());
        assertEquals(
                "https://[::1]:8443",
                RuntimeBootstrapClient.Config.of(
                                URI.create("https://[::1]:8443"), "i", keys.getPrivate(), cache, expected)
                        .baseUrl()
                        .toString());
        assertEquals(
                "http://[::1]",
                RuntimeBootstrapClient.Config.of(URI.create("http://[::1]"), "i", keys.getPrivate(), cache, expected)
                        .baseUrl()
                        .toString());
        RuntimeBootstrapClient client = new RuntimeBootstrapClient(https);
        assertEquals(https, client.config());
        Throwable insecure = assertThrows(
                IllegalArgumentException.class,
                () -> RuntimeBootstrapClient.Config.of(
                        URI.create("http://control.example.test"), "i", keys.getPrivate(), cache, expected));
        assertEquals("BASE_URL_INSECURE", insecure.getMessage());
        for (String invalid : List.of(
                "ftp://control.example.test",
                "https://user:pass@control.example.test",
                "https://control.example.test?x=1",
                "https://control.example.test#frag",
                "not-a-uri")) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> RuntimeBootstrapClient.Config.of(
                            URI.create(invalid), "i", keys.getPrivate(), cache, expected));
        }
    }

    @Test
    void clientConfigRejectsInvalidOptions() {
        KeyPair keys = keyPair();
        ExpectedBinding expected = new ExpectedBinding("i", "in", "c", "PRO", "PRODUCTION");
        Path cache = tempDir.resolve("cache.json");
        URI baseUrl = URI.create("https://control.example.test");
        assertThrows(
                NullPointerException.class,
                () -> RuntimeBootstrapClient.Config.of(null, "i", keys.getPrivate(), cache, expected));
        assertThrows(
                IllegalArgumentException.class,
                () -> RuntimeBootstrapClient.Config.of(baseUrl, " ", keys.getPrivate(), cache, expected));
        assertThrows(
                IllegalArgumentException.class,
                () -> RuntimeBootstrapClient.Config.of(baseUrl, null, keys.getPrivate(), cache, expected));
        assertThrows(
                NullPointerException.class,
                () -> RuntimeBootstrapClient.Config.of(baseUrl, "i", null, cache, expected));
        assertThrows(
                NullPointerException.class,
                () -> RuntimeBootstrapClient.Config.of(baseUrl, "i", keys.getPrivate(), null, expected));
        assertThrows(
                NullPointerException.class,
                () -> RuntimeBootstrapClient.Config.of(baseUrl, "i", keys.getPrivate(), cache, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuntimeBootstrapClient.Config(
                        baseUrl, "i", keys.getPrivate(), cache, expected, Duration.ZERO, null, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuntimeBootstrapClient.Config(
                        baseUrl, "i", keys.getPrivate(), cache, expected, Duration.ofSeconds(-1), null, null));
        assertThrows(NullPointerException.class, () -> new RuntimeBootstrapClient(null));
    }

    private static String requestBody(HttpRequest request) throws Exception {
        HttpRequest.BodyPublisher publisher = request.bodyPublisher().orElse(null);
        if (publisher == null || publisher.contentLength() == 0) return "";
        ByteArrayOutputStream collected = new ByteArrayOutputStream();
        CountDownLatch done = new CountDownLatch(1);
        publisher.subscribe(new Flow.Subscriber<>() {
            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(ByteBuffer buffer) {
                byte[] chunk = new byte[buffer.remaining()];
                buffer.get(chunk);
                collected.writeBytes(chunk);
            }

            @Override
            public void onError(Throwable failure) {
                done.countDown();
            }

            @Override
            public void onComplete() {
                done.countDown();
            }
        });
        assertTrue(done.await(1, TimeUnit.SECONDS));
        return collected.toString(StandardCharsets.UTF_8);
    }

    @Test
    void clientSignedPostSignsMethodPathTimestampAndRawBody() throws Exception {
        Fixture fixture = new Fixture(tempDir.resolve("cache.json"));
        List<HttpRequest> seen = new ArrayList<>();
        RuntimeBootstrapClient client = fixture.client(request -> {
            seen.add(request);
            return json(objectNode("replayed", "false"));
        });
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("status", "SUCCEEDED");
        String rawBody = payload.toString();
        RuntimeBootstrapClient.SignedResponse response =
                client.signedPost(ControlCenterProtocol.TELEMETRY_PATH, rawBody);
        assertEquals(200, response.status());
        assertEquals(1, seen.size());
        HttpRequest request = seen.get(0);
        assertEquals("POST", request.method());
        assertEquals(
                "https://control.example.test" + ControlCenterProtocol.TELEMETRY_PATH,
                request.uri().toString());
        assertEquals(
                fixture.expected.installationId(),
                request.headers().firstValue("X-Installation-Id").orElseThrow());
        assertEquals(
                Long.toString(NOW.toEpochMilli()),
                request.headers().firstValue("X-Request-Timestamp").orElseThrow());
        assertEquals(
                "application/json", request.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(rawBody, requestBody(request));
        String signature = request.headers().firstValue("X-Request-Signature").orElseThrow();
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(fixture.installationKeys.getPublic());
        verifier.update(("POST\n" + ControlCenterProtocol.TELEMETRY_PATH + "\n" + NOW.toEpochMilli() + "\n"
                        + ControlCenterCrypto.sha256Hex(rawBody))
                .getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(signature)));
        RuntimeBootstrapClient.SignedResponse nullBody = client.signedPost(ControlCenterProtocol.TELEMETRY_PATH, null);
        assertEquals(200, nullBody.status());
        HttpRequest second = seen.get(1);
        assertEquals("", requestBody(second));
        Signature emptyVerifier = Signature.getInstance("Ed25519");
        emptyVerifier.initVerify(fixture.installationKeys.getPublic());
        emptyVerifier.update(("POST\n" + ControlCenterProtocol.TELEMETRY_PATH + "\n" + NOW.toEpochMilli() + "\n"
                        + ControlCenterCrypto.sha256Hex(""))
                .getBytes(StandardCharsets.UTF_8));
        assertTrue(emptyVerifier.verify(Base64.getDecoder()
                .decode(second.headers().firstValue("X-Request-Signature").orElseThrow())));
    }
}
