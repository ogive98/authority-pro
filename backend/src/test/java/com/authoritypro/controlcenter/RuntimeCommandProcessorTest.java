package com.authoritypro.controlcenter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import java.security.PublicKey;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * In-memory ephemeral keys and a temporary directory only: verifies the inert L28 library
 * (CC-ADR-038) without any Spring bean, scheduler, environment read or OS keystore.
 */
class RuntimeCommandProcessorTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final String CMD_ID = "11111111-1111-4111-8111-111111111111";
    private static final String CMD_ID_2 = "22222222-2222-4222-8222-222222222222";
    private static final String CMD_ID_3 = "33333333-3333-4333-8333-333333333333";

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

    private static ObjectNode objectNode(String key, boolean value) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put(key, value);
        return node;
    }

    private static final class Fixture {
        final KeyPair bundleKeys = keyPair();
        final KeyPair commandKeys = keyPair();
        final KeyPair installationKeys = keyPair();
        final String bundleKeyId = "cc-signing-active";
        final String commandKeyId = "cc-command-active";
        final String assignmentId = "assignment-001";
        final ExpectedBinding expected =
                new ExpectedBinding("inst-001", "instance-001", "customer-001", "PRO", "PRODUCTION");
        final Path cachePath;
        final Path ledgerPath;
        final ObjectNode licensePayload = MAPPER.createObjectNode();
        final ObjectNode entitlementPayload = MAPPER.createObjectNode();
        final ObjectNode bundlePayload = MAPPER.createObjectNode();
        final List<TrustedKey> trustedKeys;
        final ObjectNode body;

        Fixture(Path directory) {
            cachePath = directory.resolve("cache/control-center-cache.json");
            ledgerPath = directory.resolve("cache/commands-ledger.json");
            trustedKeys = List.of(
                    new TrustedKey(bundleKeyId, spki(bundleKeys), "ACTIVE"),
                    new TrustedKey(commandKeyId, spki(commandKeys), "ACTIVE"));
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
            bundlePayload.put("licenseState", "ACTIVE");
            bundlePayload.put("entitlementState", "ACTIVE");
            bundlePayload.put(
                    "licenseDocumentHash",
                    ControlCenterCrypto.sha256Hex(ControlCenterCrypto.canonicalJson(licensePayload)));
            bundlePayload.put(
                    "entitlementDocumentHash",
                    ControlCenterCrypto.sha256Hex(ControlCenterCrypto.canonicalJson(entitlementPayload)));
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
            ObjectNode licenseSection = objectNode("state", "ACTIVE");
            licenseSection.set("document", signedEnvelope(bundleKeyId, licensePayload, bundleKeys.getPrivate()));
            ObjectNode entitlementSection = objectNode("state", "ACTIVE");
            entitlementSection.put("assignmentId", assignmentId);
            entitlementSection.set(
                    "document", signedEnvelope(bundleKeyId, entitlementPayload, bundleKeys.getPrivate()));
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

        CacheStore.Cache cache() {
            return new CacheStore.Cache(
                    ControlCenterProtocol.CACHE_VERSION,
                    NOW.toString(),
                    expected,
                    trustedKeys,
                    bundlePayload.get("issuedAt").asString(),
                    body);
        }

        RuntimeBootstrapClient client(RuntimeBootstrapClient.HttpTransport transport, Supplier<Instant> clock) {
            return new RuntimeBootstrapClient(new RuntimeBootstrapClient.Config(
                    URI.create("https://control.example.test"),
                    expected.installationId(),
                    installationKeys.getPrivate(),
                    cachePath,
                    expected,
                    Duration.ofSeconds(2),
                    clock,
                    transport));
        }

        RuntimeBootstrapClient client(RuntimeBootstrapClient.HttpTransport transport) {
            return client(transport, () -> NOW);
        }

        RuntimeCommandProcessor processor(RuntimeBootstrapClient.HttpTransport transport) {
            return newProcessor(client(transport), "2.3.4", "dpapi");
        }
    }

    private static RuntimeCommandProcessor newProcessor(
            RuntimeBootstrapClient client, String appVersion, String provider) {
        return new RuntimeCommandProcessor(client, appVersion, provider);
    }

    private static RuntimeBootstrapClient.TransportResponse json(JsonNode body) {
        return new RuntimeBootstrapClient.TransportResponse(200, body.toString());
    }

    private static RuntimeBootstrapClient.TransportResponse status(int status, JsonNode body) {
        return new RuntimeBootstrapClient.TransportResponse(status, body == null ? "{}" : body.toString());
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

    private static ObjectNode commandsBody(ObjectNode... delivered) {
        ObjectNode body = MAPPER.createObjectNode();
        ArrayNode commands = body.putArray("commands");
        for (ObjectNode item : delivered) commands.add(item);
        return body;
    }

    private static ObjectNode payload(
            String commandId, String commandType, String agentId, String idempotencyKey, Instant expiresAt) {
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("commandId", commandId);
        payload.put("commandType", commandType);
        payload.put("agentId", agentId);
        payload.put("targetInstanceId", "instance-001");
        payload.put("schemaVersion", 1);
        payload.put("idempotencyKey", idempotencyKey);
        payload.put("expiresAt", expiresAt == null ? null : expiresAt.toString());
        return payload;
    }

    private static ObjectNode delivery(
            Fixture fixture,
            String commandId,
            String commandType,
            String idempotencyKey,
            Instant expiresAt,
            ObjectNode parameters,
            String signingKeyId,
            KeyPair signer) {
        ObjectNode payload = payload(commandId, commandType, "inst-001", idempotencyKey, expiresAt);
        if (parameters != null) payload.set("parameters", parameters);
        ObjectNode delivered = MAPPER.createObjectNode();
        delivered.put("commandId", commandId);
        delivered.put("commandType", commandType);
        delivered.set("document", signedEnvelope(signingKeyId, payload, signer.getPrivate()));
        return delivered;
    }

    private static ObjectNode delivery(final Fixture fixture, String commandId, String commandType) {
        return delivery(
                fixture,
                commandId,
                commandType,
                "idem-" + commandId,
                NOW.plusSeconds(600),
                null,
                fixture.commandKeyId,
                fixture.commandKeys);
    }

    private static void writeCache(Fixture fixture) {
        try {
            CacheStore.writeAtomic(fixture.cachePath, fixture.cache());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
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

    private static void assertSignedRequest(
            HttpRequest request, PublicKey key, String method, String path, String rawBody) throws Exception {
        assertEquals(method, request.method());
        assertEquals(path, request.uri().getPath());
        long timestamp = Long.parseLong(
                request.headers().firstValue("X-Request-Timestamp").orElseThrow());
        String signature = request.headers().firstValue("X-Request-Signature").orElseThrow();
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(key);
        verifier.update((method + "\n" + path + "\n" + timestamp + "\n" + ControlCenterCrypto.sha256Hex(rawBody))
                .getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(signature)));
    }

    private static List<HttpRequest> requestsWithMethod(List<HttpRequest> seen, String method) {
        List<HttpRequest> filtered = new ArrayList<>();
        for (HttpRequest request : seen) {
            if (method.equals(request.method())) filtered.add(request);
        }
        return filtered;
    }

    @Test
    void verifyDeliveredCommandAcceptsValidAndRetiredAnchor() {
        Fixture fixture = new Fixture(tempDir);
        RuntimeBootstrapClient client = fixture.client(request -> status(404, null));
        RuntimeCommandProcessor processor = fixture.processor(request -> status(404, null));
        ObjectNode delivered = delivery(fixture, CMD_ID, "HEALTH_CHECK");
        RuntimeCommandProcessor.CommandVerification valid =
                processor.verifyDeliveredCommand(delivered, fixture.trustedKeys, NOW);
        assertTrue(valid.ok());
        assertNull(valid.code());
        assertEquals(CMD_ID, valid.payload().get("commandId").asString());
        List<TrustedKey> retired = List.of(new TrustedKey(fixture.commandKeyId, spki(fixture.commandKeys), "RETIRED"));
        assertTrue(processor.verifyDeliveredCommand(delivered, retired, NOW).ok());
        assertNotNull(client);
    }

    @Test
    void verifyDeliveredCommandRejectsFormatAnchorSignatureAndBinding() {
        Fixture fixture = new Fixture(tempDir);
        RuntimeCommandProcessor processor = fixture.processor(request -> status(404, null));
        List<TrustedKey> keys = fixture.trustedKeys;

        ObjectNode missingDocument = delivery(fixture, CMD_ID, "HEALTH_CHECK");
        missingDocument.remove("document");
        assertEquals(
                "COMMAND_FORMAT_INVALID",
                processor.verifyDeliveredCommand(missingDocument, keys, NOW).code());

        for (String field : List.of("v", "alg", "keyId", "signature", "payload")) {
            ObjectNode broken = delivery(fixture, CMD_ID, "HEALTH_CHECK");
            ObjectNode envelope = (ObjectNode) broken.get("document");
            if ("v".equals(field)) envelope.put("v", 2);
            else if ("alg".equals(field)) envelope.put("alg", "rsa");
            else if ("payload".equals(field)) envelope.put("payload", "not-an-object");
            else envelope.remove(field);
            assertEquals(
                    "COMMAND_FORMAT_INVALID",
                    processor.verifyDeliveredCommand(broken, keys, NOW).code(),
                    "field " + field);
        }

        ObjectNode unknownKey = delivery(
                fixture, CMD_ID, "HEALTH_CHECK", "idem", NOW.plusSeconds(60), null, "unknown", fixture.commandKeys);
        assertEquals(
                "COMMAND_KEY_UNKNOWN",
                processor.verifyDeliveredCommand(unknownKey, keys, NOW).code());
        List<TrustedKey> revoked = List.of(new TrustedKey(fixture.commandKeyId, spki(fixture.commandKeys), "REVOKED"));
        assertEquals(
                "COMMAND_KEY_UNKNOWN",
                processor
                        .verifyDeliveredCommand(delivery(fixture, CMD_ID, "HEALTH_CHECK"), revoked, NOW)
                        .code());

        ObjectNode tampered = delivery(fixture, CMD_ID, "HEALTH_CHECK");
        ((ObjectNode) tampered.get("document").get("payload"))
                .putObject("parameters")
                .put("scope", "ALL");
        assertEquals(
                "COMMAND_SIGNATURE_INVALID",
                processor.verifyDeliveredCommand(tampered, keys, NOW).code());

        ObjectNode mismatchedId = delivery(fixture, CMD_ID, "HEALTH_CHECK");
        mismatchedId.put("commandId", CMD_ID_2);
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor.verifyDeliveredCommand(mismatchedId, keys, NOW).code());

        ObjectNode badUuidPayload = payload(CMD_ID, "HEALTH_CHECK", "inst-001", "idem", NOW.plusSeconds(60));
        badUuidPayload.put("commandId", "not-a-uuid");
        ObjectNode badUuid = MAPPER.createObjectNode();
        badUuid.put("commandId", "not-a-uuid");
        badUuid.put("commandType", "HEALTH_CHECK");
        badUuid.set("document", signedEnvelope(fixture.commandKeyId, badUuidPayload, fixture.commandKeys.getPrivate()));
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor.verifyDeliveredCommand(badUuid, keys, NOW).code());

        ObjectNode wrongAgent = payload(CMD_ID, "HEALTH_CHECK", "inst-999", "idem", NOW.plusSeconds(60));
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor
                        .verifyDeliveredCommand(
                                envelopeDelivery(badUuid(CMD_ID, "HEALTH_CHECK"), wrongAgent, fixture), keys, NOW)
                        .code());

        ObjectNode wrongInstance = payload(CMD_ID, "HEALTH_CHECK", "inst-001", "idem", NOW.plusSeconds(60));
        wrongInstance.put("targetInstanceId", "instance-999");
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor
                        .verifyDeliveredCommand(
                                envelopeDelivery(badUuid(CMD_ID, "HEALTH_CHECK"), wrongInstance, fixture), keys, NOW)
                        .code());

        ObjectNode wrongType = delivery(fixture, CMD_ID, "HEALTH_CHECK");
        wrongType.put("commandType", "SYNC_NOW");
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor.verifyDeliveredCommand(wrongType, keys, NOW).code());

        ObjectNode wrongSchema = payload(CMD_ID, "HEALTH_CHECK", "inst-001", "idem", NOW.plusSeconds(60));
        wrongSchema.put("schemaVersion", 2);
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor
                        .verifyDeliveredCommand(
                                envelopeDelivery(badUuid(CMD_ID, "HEALTH_CHECK"), wrongSchema, fixture), keys, NOW)
                        .code());

        ObjectNode blankKey = payload(CMD_ID, "HEALTH_CHECK", "inst-001", "   ", NOW.plusSeconds(60));
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor
                        .verifyDeliveredCommand(
                                envelopeDelivery(badUuid(CMD_ID, "HEALTH_CHECK"), blankKey, fixture), keys, NOW)
                        .code());

        ObjectNode arrayParameters = payload(CMD_ID, "HEALTH_CHECK", "inst-001", "idem", NOW.plusSeconds(60));
        arrayParameters.putArray("parameters").add("x");
        assertEquals(
                "COMMAND_BINDING_MISMATCH",
                processor
                        .verifyDeliveredCommand(
                                envelopeDelivery(badUuid(CMD_ID, "HEALTH_CHECK"), arrayParameters, fixture), keys, NOW)
                        .code());

        assertEquals(
                "COMMAND_UNKNOWN_TYPE",
                processor
                        .verifyDeliveredCommand(delivery(fixture, CMD_ID, "REBOOT"), keys, NOW)
                        .code());

        ObjectNode badExpiry = payload(CMD_ID, "HEALTH_CHECK", "inst-001", "idem", NOW.plusSeconds(60));
        badExpiry.put("expiresAt", "not-a-date");
        assertEquals(
                "COMMAND_FORMAT_INVALID",
                processor
                        .verifyDeliveredCommand(
                                envelopeDelivery(badUuid(CMD_ID, "HEALTH_CHECK"), badExpiry, fixture), keys, NOW)
                        .code());

        ObjectNode expired =
                delivery(fixture, CMD_ID, "HEALTH_CHECK", "idem", NOW, null, fixture.commandKeyId, fixture.commandKeys);
        assertEquals(
                "COMMAND_EXPIRED",
                processor.verifyDeliveredCommand(expired, keys, NOW).code());
    }

    private static ObjectNode badUuid(String commandId, String commandType) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("commandId", commandId);
        node.put("commandType", commandType);
        return node;
    }

    private static ObjectNode envelopeDelivery(ObjectNode delivery, ObjectNode payload, Fixture fixture) {
        delivery.set("document", signedEnvelope(fixture.commandKeyId, payload, fixture.commandKeys.getPrivate()));
        return delivery;
    }

    @Test
    void collectTelemetryBuildsClosedPayloadAndTruncatesVersion() {
        Fixture fixture = new Fixture(tempDir);
        RuntimeCommandProcessor processor = fixture.processor(request -> status(404, null));
        RuntimeCommandProcessor.TelemetrySnapshot degraded = processor.collectTelemetry(NOW);
        assertEquals("DEGRADED", degraded.health());
        assertFalse(degraded.usable());
        assertFalse(degraded.cachePresent());
        assertEquals("NO_CACHE", degraded.rights());
        JsonNode payload = degraded.payload();
        assertEquals("2.3.4", payload.get("appVersion").asString());
        assertEquals("DEGRADED", payload.get("health").asString());
        assertEquals(NOW.toString(), payload.get("collectedAt").asString());
        assertEquals("runtime", payload.get("components").get(0).get("name").asString());
        assertEquals("DEGRADED", payload.get("components").get(0).get("status").asString());
        assertEquals(0, payload.get("metrics").get("cache_present").asInt());
        assertEquals(0, payload.get("metrics").get("rights_usable").asInt());
        String serialized = payload.toString();
        assertFalse(serialized.contains("inst-001"));
        assertFalse(serialized.contains("instance-001"));
        assertFalse(serialized.contains("customer-001"));
        assertFalse(serialized.contains("assignment-001"));

        writeCache(fixture);
        RuntimeCommandProcessor.TelemetrySnapshot healthy = processor.collectTelemetry(NOW);
        assertEquals("OK", healthy.health());
        assertTrue(healthy.usable());
        assertTrue(healthy.cachePresent());
        assertEquals("ACTIVE", healthy.rights());
        assertEquals(
                "UP", healthy.payload().get("components").get(0).get("status").asString());
        assertEquals(1, healthy.payload().get("metrics").get("cache_present").asInt());
        assertEquals(1, healthy.payload().get("metrics").get("rights_usable").asInt());

        RuntimeCommandProcessor defaults = newProcessor(fixture.client(request -> status(404, null)), " ", null);
        assertEquals(
                RuntimeCommandProcessor.DEFAULT_APP_VERSION,
                defaults.collectTelemetry(NOW).payload().get("appVersion").asString());
        RuntimeCommandProcessor verbose =
                newProcessor(fixture.client(request -> status(404, null)), "v".repeat(100), "provider".repeat(20));
        assertEquals(
                64,
                verbose.collectTelemetry(NOW)
                        .payload()
                        .get("appVersion")
                        .asString()
                        .length());
        assertEquals(
                "unknown",
                defaults.executeCommand(deliveryPayload(fixture, "HEALTH_CHECK"), NOW)
                        .data()
                        .get("key_protection"));
    }

    private static ObjectNode deliveryPayload(Fixture fixture, String commandType) {
        return (ObjectNode)
                delivery(fixture, CMD_ID, commandType).get("document").get("payload");
    }

    @Test
    void executeHealthCheckReportsUsableAndDegradedStates() {
        Fixture fixture = new Fixture(tempDir);
        RuntimeCommandProcessor processor = fixture.processor(request -> status(404, null));
        RuntimeCommandProcessor.CommandResult degraded =
                processor.executeCommand(deliveryPayload(fixture, "HEALTH_CHECK"), NOW);
        assertEquals("SUCCEEDED", degraded.status());
        assertEquals("Runtime degraded: NO_CACHE", degraded.summary());
        assertEquals(false, degraded.data().get("usable"));
        assertEquals(false, degraded.data().get("cache_present"));
        assertEquals("NO_CACHE", degraded.data().get("rights"));
        assertEquals("dpapi", degraded.data().get("key_protection"));

        writeCache(fixture);
        RuntimeCommandProcessor.CommandResult usable =
                processor.executeCommand(deliveryPayload(fixture, "HEALTH_CHECK"), NOW);
        assertEquals("SUCCEEDED", usable.status());
        assertEquals("Runtime healthy", usable.summary());
        assertEquals(true, usable.data().get("usable"));
        assertEquals(true, usable.data().get("cache_present"));
        assertEquals("ACTIVE", usable.data().get("rights"));
    }

    @Test
    void executeSyncNowHandlesScopesRefusalAndSuccess() {
        AtomicInteger bootstrapCalls = new AtomicInteger();
        Fixture fixture = new Fixture(tempDir);
        RuntimeCommandProcessor noRefresh = fixture.processor(request -> {
            if (ControlCenterProtocol.BOOTSTRAP_PATH.equals(request.uri().getPath())) {
                bootstrapCalls.incrementAndGet();
                return json(fixture.body);
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(request.uri().getPath())) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            return status(404, null);
        });
        ObjectNode invalidPayload = payload(CMD_ID, "SYNC_NOW", "inst-001", "idem", NOW.plusSeconds(60));
        invalidPayload.putObject("parameters").put("scope", "TEAMS");
        RuntimeCommandProcessor.CommandResult invalidScope = noRefresh.executeCommand(invalidPayload, NOW);
        assertEquals("FAILED", invalidScope.status());
        assertEquals("Unsupported sync scope: TEAMS", invalidScope.summary());
        assertNull(invalidScope.data());
        assertEquals(0, bootstrapCalls.get());

        ObjectNode syncPayload = payload(CMD_ID, "SYNC_NOW", "inst-001", "idem", NOW.plusSeconds(60));
        syncPayload.putObject("parameters").put("scope", "LICENSE");
        Fixture successFixture = new Fixture(tempDir.resolve("success"));
        AtomicInteger successBootstraps = new AtomicInteger();
        RuntimeCommandProcessor successProcessor = successFixture.processor(request -> {
            if (ControlCenterProtocol.BOOTSTRAP_PATH.equals(request.uri().getPath())) {
                successBootstraps.incrementAndGet();
                return json(successFixture.body);
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(request.uri().getPath())) {
                return json(keyHistoryJson(successFixture.trustedKeys));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.CommandResult success = successProcessor.executeCommand(syncPayload, NOW);
        assertEquals("SUCCEEDED", success.status());
        assertEquals("Sync completed (scope=LICENSE)", success.summary());
        assertEquals(1, successBootstraps.get());
        assertEquals("LICENSE", success.data().get("scope"));
        assertEquals("ACTIVE", success.data().get("license"));
        assertEquals("ACTIVE", success.data().get("entitlement"));
        assertEquals(true, success.data().get("usable"));

        ObjectNode defaultScope = payload(CMD_ID, "SYNC_NOW", "inst-001", "idem", NOW.plusSeconds(60));
        Fixture defaultFixture = new Fixture(tempDir.resolve("default"));
        RuntimeCommandProcessor defaultProcessor = defaultFixture.processor(request -> {
            if (ControlCenterProtocol.BOOTSTRAP_PATH.equals(request.uri().getPath())) {
                return json(defaultFixture.body);
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(request.uri().getPath())) {
                return json(keyHistoryJson(defaultFixture.trustedKeys));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.CommandResult defaults = defaultProcessor.executeCommand(defaultScope, NOW);
        assertEquals("SUCCEEDED", defaults.status());
        assertEquals("Sync completed (scope=ALL)", defaults.summary());
        assertEquals("ALL", defaults.data().get("scope"));

        Fixture refusedFixture = new Fixture(tempDir.resolve("refused"));
        RuntimeCommandProcessor refused = refusedFixture.processor(request -> {
            if (ControlCenterProtocol.BOOTSTRAP_PATH.equals(request.uri().getPath())) {
                return status(500, null);
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.CommandResult refusal = refused.executeCommand(defaultScope, NOW);
        assertEquals("FAILED", refusal.status());
        assertEquals("Sync refused: HTTP_500", refusal.summary());
        assertEquals("ALL", refusal.data().get("scope"));
    }

    @Test
    void executeCollectTelemetryPostsSnapshotAndHandlesFailures() {
        Fixture fixture = new Fixture(tempDir);
        List<HttpRequest> seen = new ArrayList<>();
        writeCache(fixture);
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            seen.add(request);
            if (ControlCenterProtocol.TELEMETRY_PATH.equals(request.uri().getPath())) return status(200, null);
            return status(404, null);
        });
        ObjectNode payload = payload(CMD_ID, "COLLECT_TELEMETRY", "inst-001", "idem", NOW.plusSeconds(60));
        RuntimeCommandProcessor.CommandResult sent = processor.executeCommand(payload, NOW);
        assertEquals("SUCCEEDED", sent.status());
        assertEquals("Telemetry collected", sent.summary());
        assertEquals("OK", sent.data().get("health"));
        assertEquals(true, sent.data().get("sent"));
        assertEquals(true, sent.data().get("cache_present"));
        assertEquals(1, seen.size());
        String rawBody = requestBodyQuietly(seen.get(0));
        assertEquals("POST", seen.get(0).method());
        assertEquals(ControlCenterProtocol.TELEMETRY_PATH, seen.get(0).uri().getPath());
        assertTrue(rawBody.contains("\"appVersion\":\"2.3.4\""));
        assertTrue(rawBody.contains("\"health\":\"OK\""));
        assertFalse(rawBody.contains("inst-001"));

        RuntimeCommandProcessor refused = fixture.processor(request -> status(500, null));
        RuntimeCommandProcessor.CommandResult rejected = refused.executeCommand(payload, NOW);
        assertEquals("FAILED", rejected.status());
        assertEquals("Telemetry refused", rejected.summary());
        assertEquals(false, rejected.data().get("sent"));

        RuntimeCommandProcessor offline = fixture.processor(request -> {
            throw new IOException("network down");
        });
        RuntimeCommandProcessor.CommandResult network = offline.executeCommand(payload, NOW);
        assertEquals("FAILED", network.status());
        assertEquals(false, network.data().get("sent"));

        RuntimeCommandProcessor interrupted = fixture.processor(request -> {
            throw new InterruptedException("interrupted");
        });
        try {
            RuntimeCommandProcessor.CommandResult cancelled = interrupted.executeCommand(payload, NOW);
            assertEquals("FAILED", cancelled.status());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }

        RuntimeCommandProcessor.CommandResult unknown =
                processor.executeCommand(deliveryPayload(fixture, "REBOOT"), NOW);
        assertEquals("FAILED", unknown.status());
        assertEquals("Unsupported command type", unknown.summary());
    }

    private static String requestBodyQuietly(HttpRequest request) {
        try {
            return requestBody(request);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    @Test
    void processCommandsExecutesReportsAndLedgersSignedResult() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        List<HttpRequest> seen = new ArrayList<>();
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            seen.add(request);
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            if ((ControlCenterProtocol.COMMANDS_PATH + "/" + CMD_ID + "/result").equals(path)) {
                return json(objectNode("replayed", false));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult result = processor.processCommands();
        assertTrue(result.ok());
        assertNull(result.reason());
        assertEquals("inst-001", result.installationId());
        assertEquals(1, result.pulled());
        assertEquals(1, result.reported());
        assertTrue(result.skipped().isEmpty());
        assertEquals(1, result.results().size());
        RuntimeCommandProcessor.CommandOutcome outcome = result.results().get(0);
        assertEquals(CMD_ID, outcome.commandId());
        assertEquals("HEALTH_CHECK", outcome.commandType());
        assertEquals("SUCCEEDED", outcome.status());
        assertTrue(outcome.reported());
        assertFalse(outcome.replayed());
        assertNull(outcome.code());

        List<HttpRequest> posts = requestsWithMethod(seen, "POST");
        assertEquals(1, posts.size());
        HttpRequest post = posts.get(0);
        String resultPath = ControlCenterProtocol.COMMANDS_PATH + "/" + CMD_ID + "/result";
        assertEquals(resultPath, post.uri().getPath());
        assertEquals(
                "application/json", post.headers().firstValue("Content-Type").orElseThrow());
        String rawBody = requestBody(post);
        assertSignedRequest(post, fixture.installationKeys.getPublic(), "POST", resultPath, rawBody);
        JsonNode submitted = MAPPER.readTree(rawBody);
        assertEquals("SUCCEEDED", submitted.get("status").asString());
        assertEquals("Runtime healthy", submitted.get("summary").asString());
        assertEquals("ACTIVE", submitted.get("data").get("rights").asString());
        assertEquals("dpapi", submitted.get("data").get("key_protection").asString());

        HttpRequest get = requestsWithMethod(seen, "GET").get(0);
        assertSignedRequest(get, fixture.installationKeys.getPublic(), "GET", ControlCenterProtocol.COMMANDS_PATH, "");

        Optional<CommandLedger.Ledger> ledger = CommandLedger.read(fixture.ledgerPath);
        assertTrue(ledger.isPresent());
        CommandLedger.Entry entry = ledger.get().entry(CMD_ID);
        assertNotNull(entry);
        assertEquals("idem-" + CMD_ID, entry.idempotencyKey());
        assertEquals(NOW.toString(), entry.executedAt());
        assertEquals(NOW.toString(), entry.reportedAt());
        assertEquals("REPORTED", entry.outcome());
        assertEquals(submitted, entry.result());
    }

    @Test
    void processCommandsHandlesReplayedAndSkipsAlreadyReportedAndMismatched() {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        AtomicInteger resultPosts = new AtomicInteger();
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            if (path.endsWith("/result")) {
                resultPosts.incrementAndGet();
                return json(objectNode("replayed", true));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult first = processor.processCommands();
        assertTrue(first.ok());
        assertEquals(1, first.reported());
        assertTrue(first.results().get(0).replayed());
        assertEquals(
                "REPLAYED",
                CommandLedger.read(fixture.ledgerPath)
                        .orElseThrow()
                        .entry(CMD_ID)
                        .outcome());
        assertNotNull(CommandLedger.read(fixture.ledgerPath)
                .orElseThrow()
                .entry(CMD_ID)
                .reportedAt());

        RuntimeCommandProcessor.ProcessResult second = processor.processCommands();
        assertTrue(second.ok());
        assertEquals(1, second.pulled());
        assertEquals(0, second.reported());
        assertTrue(second.results().isEmpty());
        assertEquals(1, second.skipped().size());
        assertEquals("COMMAND_ALREADY_REPORTED", second.skipped().get(0).code());
        assertEquals(1, resultPosts.get());

        RuntimeCommandProcessor mismatch = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(
                        fixture,
                        CMD_ID,
                        "HEALTH_CHECK",
                        "another-idempotency",
                        NOW.plusSeconds(600),
                        null,
                        fixture.commandKeyId,
                        fixture.commandKeys)));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult third = mismatch.processCommands();
        assertTrue(third.ok());
        assertEquals(1, third.skipped().size());
        assertEquals("COMMAND_IDEMPOTENCY_MISMATCH", third.skipped().get(0).code());
        assertEquals(1, resultPosts.get());
    }

    @Test
    void processCommandsSkipsInvalidCommandsWithoutExecutionOrReport() {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        List<HttpRequest> seen = new ArrayList<>();
        ObjectNode forged = delivery(fixture, CMD_ID, "HEALTH_CHECK");
        ((ObjectNode) forged.get("document").get("payload"))
                .putObject("parameters")
                .put("scope", "CONTROLLED");
        ObjectNode expired = delivery(
                fixture,
                CMD_ID_2,
                "HEALTH_CHECK",
                "idem",
                NOW.minusSeconds(1),
                null,
                fixture.commandKeyId,
                fixture.commandKeys);
        ObjectNode unknownType = delivery(fixture, CMD_ID_3, "REBOOT");
        ObjectNode revoked = delivery(
                fixture,
                "44444444-4444-4444-8444-444444444444",
                "HEALTH_CHECK",
                "idem-revoked",
                NOW.plusSeconds(600),
                null,
                "retired-key",
                keyPair());
        ObjectNode malformed = MAPPER.createObjectNode();
        malformed.put("commandId", "55555555-5555-4555-8555-555555555555");
        malformed.put("commandType", "HEALTH_CHECK");
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            seen.add(request);
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(forged, expired, unknownType, revoked));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult result = processor.processCommands();
        assertTrue(result.ok());
        assertEquals(4, result.pulled());
        assertEquals(0, result.reported());
        assertTrue(result.results().isEmpty());
        assertEquals(4, result.skipped().size());
        assertEquals("COMMAND_SIGNATURE_INVALID", result.skipped().get(0).code());
        assertEquals("COMMAND_EXPIRED", result.skipped().get(1).code());
        assertEquals("COMMAND_UNKNOWN_TYPE", result.skipped().get(2).code());
        assertEquals("COMMAND_KEY_UNKNOWN", result.skipped().get(3).code());
        assertTrue(requestsWithMethod(seen, "POST").isEmpty());
        assertEquals(
                0,
                CommandLedger.read(fixture.ledgerPath).orElseThrow().entries().size());

        RuntimeCommandProcessor malformedProcessor = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) return json(commandsBody(malformed));
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) return json(keyHistoryJson(fixture.trustedKeys));
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult malformedResult = malformedProcessor.processCommands();
        assertTrue(malformedResult.ok());
        assertEquals(1, malformedResult.skipped().size());
        assertEquals("COMMAND_FORMAT_INVALID", malformedResult.skipped().get(0).code());
        assertEquals(
                "55555555-5555-4555-8555-555555555555",
                malformedResult.skipped().get(0).commandId());
    }

    @Test
    void processCommandsRetriesUnreportedEntryWithStoredResultAndRejectsRetryably() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        AtomicInteger postStatus = new AtomicInteger(500);
        List<String> postedBodies = new ArrayList<>();
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            if (path.endsWith("/result")) {
                postedBodies.add(requestBodyQuietly(request));
                return status(postStatus.get(), MAPPER.readTree("{\"code\":\"CC.INTERNAL\"}"));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult rejected = processor.processCommands();
        assertTrue(rejected.ok());
        assertEquals(0, rejected.reported());
        assertEquals(1, rejected.results().size());
        assertEquals("CC.INTERNAL", rejected.results().get(0).code());
        assertFalse(rejected.results().get(0).reported());
        CommandLedger.Entry pending =
                CommandLedger.read(fixture.ledgerPath).orElseThrow().entry(CMD_ID);
        assertNull(pending.reportedAt());
        assertEquals("RESULT_REJECTED", pending.outcome());
        String executedAt = pending.executedAt();

        Files.deleteIfExists(fixture.cachePath);
        postStatus.set(200);
        RuntimeCommandProcessor.ProcessResult retried = processor.processCommands();
        assertTrue(retried.ok());
        assertEquals(1, retried.reported());
        CommandLedger.Entry reported =
                CommandLedger.read(fixture.ledgerPath).orElseThrow().entry(CMD_ID);
        assertEquals(executedAt, reported.executedAt());
        assertEquals(NOW.toString(), reported.reportedAt());
        assertEquals("REPORTED", reported.outcome());
        assertEquals("SUCCEEDED", reported.result().get("status").asString());
        assertEquals("Runtime healthy", reported.result().get("summary").asString());
        assertEquals(2, postedBodies.size());
        assertEquals(postedBodies.get(0), postedBodies.get(1));
    }

    @Test
    void processCommandsHandlesResultNetworkFailureAndTerminalConflict() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        List<HttpRequest> seen = new ArrayList<>();
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            seen.add(request);
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            if (path.endsWith("/result")) throw new IOException("down");
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult network = processor.processCommands();
        assertTrue(network.ok());
        assertEquals(1, network.results().size());
        assertEquals("RESULT_NOT_REPORTED", network.results().get(0).code());
        CommandLedger.Entry pending =
                CommandLedger.read(fixture.ledgerPath).orElseThrow().entry(CMD_ID);
        assertNull(pending.reportedAt());
        assertEquals("PENDING", pending.outcome());

        RuntimeCommandProcessor interrupted = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            if (path.endsWith("/result")) throw new InterruptedException("stop");
            return status(404, null);
        });
        try {
            RuntimeCommandProcessor.ProcessResult cancelled = interrupted.processCommands();
            assertTrue(cancelled.ok());
            assertEquals("RESULT_NOT_REPORTED", cancelled.results().get(0).code());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }

        RuntimeCommandProcessor conflict = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            if (path.endsWith("/result")) return status(409, MAPPER.readTree("{\"code\":\"CC.COMMAND_EXPIRED\"}"));
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult terminal = conflict.processCommands();
        assertTrue(terminal.ok());
        assertEquals(0, terminal.reported());
        assertEquals("CC.COMMAND_EXPIRED", terminal.results().get(0).code());
        assertFalse(terminal.results().get(0).reported());
        CommandLedger.Entry terminalEntry =
                CommandLedger.read(fixture.ledgerPath).orElseThrow().entry(CMD_ID);
        assertNotNull(terminalEntry.reportedAt());
        assertEquals("CC.COMMAND_EXPIRED", terminalEntry.outcome());
        RuntimeCommandProcessor.ProcessResult redelivered = conflict.processCommands();
        assertEquals(1, redelivered.skipped().size());
        assertEquals("COMMAND_ALREADY_REPORTED", redelivered.skipped().get(0).code());
    }

    @Test
    void processCommandsPurgesCacheOnlyForRevocationCodes() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        RuntimeCommandProcessor revoked = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return status(403, MAPPER.readTree("{\"code\":\"CC.INSTALLATION_REVOKED\"}"));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult purged = revoked.processCommands();
        assertFalse(purged.ok());
        assertEquals("CC.INSTALLATION_REVOKED", purged.reason());
        assertEquals(403, purged.status());
        assertTrue(purged.purged());
        assertFalse(Files.exists(fixture.cachePath));

        writeCache(fixture);
        RuntimeCommandProcessor forbidden = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return status(403, MAPPER.readTree("{\"code\":\"CC.FORBIDDEN\"}"));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult kept = forbidden.processCommands();
        assertFalse(kept.ok());
        assertEquals("CC.FORBIDDEN", kept.reason());
        assertFalse(kept.purged());
        assertTrue(Files.exists(fixture.cachePath));

        RuntimeCommandProcessor anonymous = fixture.processor(request -> status(403, null));
        RuntimeCommandProcessor.ProcessResult fallback = anonymous.processCommands();
        assertFalse(fallback.ok());
        assertEquals("FORBIDDEN", fallback.reason());
        assertFalse(fallback.purged());

        RuntimeCommandProcessor serverError = fixture.processor(request -> status(503, null));
        RuntimeCommandProcessor.ProcessResult httpError = serverError.processCommands();
        assertFalse(httpError.ok());
        assertEquals("HTTP_503", httpError.reason());
        assertEquals(503, httpError.status());
        assertFalse(httpError.purged());
    }

    @Test
    void processCommandsReportsNetworkKeyHistoryLedgerAndWriteFailures() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        RuntimeCommandProcessor offline = fixture.processor(request -> {
            throw new IOException("down");
        });
        RuntimeCommandProcessor.ProcessResult network = offline.processCommands();
        assertFalse(network.ok());
        assertEquals("NETWORK_ERROR", network.reason());

        RuntimeCommandProcessor interruptedProcessor = fixture.processor(request -> {
            throw new InterruptedException("stop");
        });
        try {
            RuntimeCommandProcessor.ProcessResult cancelled = interruptedProcessor.processCommands();
            assertEquals("NETWORK_ERROR", cancelled.reason());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }

        RuntimeCommandProcessor keyHistoryDown = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) return status(500, null);
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult missingKeys = keyHistoryDown.processCommands();
        assertFalse(missingKeys.ok());
        assertEquals("KEY_HISTORY_UNAVAILABLE", missingKeys.reason());

        writeCache(fixture);
        RuntimeCommandProcessor validCommands = fixture.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(fixture, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(fixture.trustedKeys));
            }
            return status(404, null);
        });
        Files.createDirectories(fixture.ledgerPath.getParent());
        Files.writeString(fixture.ledgerPath, "{\"v\":2,\"entries\":{}}", StandardCharsets.UTF_8);
        RuntimeCommandProcessor.ProcessResult invalidLedger = validCommands.processCommands();
        assertFalse(invalidLedger.ok());
        assertEquals("LEDGER_INVALID", invalidLedger.reason());

        Files.writeString(fixture.ledgerPath, "{not-json", StandardCharsets.UTF_8);
        RuntimeCommandProcessor.ProcessResult corrupt = validCommands.processCommands();
        assertFalse(corrupt.ok());
        assertEquals("LEDGER_INVALID", corrupt.reason());

        Files.deleteIfExists(fixture.ledgerPath);
        RuntimeCommandProcessor.ProcessResult emptyBatch = fixture.processor(request -> {
                    String path = request.uri().getPath();
                    if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) return json(MAPPER.createObjectNode());
                    if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                        return json(keyHistoryJson(fixture.trustedKeys));
                    }
                    return status(404, null);
                })
                .processCommands();
        assertTrue(emptyBatch.ok());
        assertEquals(0, emptyBatch.pulled());

        Path blockedDir = tempDir.resolve("blocked");
        Files.writeString(blockedDir, "file", StandardCharsets.UTF_8);
        Fixture blocked = new Fixture(blockedDir);
        RuntimeCommandProcessor writeFailure = blocked.processor(request -> {
            String path = request.uri().getPath();
            if (ControlCenterProtocol.COMMANDS_PATH.equals(path)) {
                return json(commandsBody(delivery(blocked, CMD_ID, "HEALTH_CHECK")));
            }
            if (ControlCenterProtocol.KEYS_HISTORY_PATH.equals(path)) {
                return json(keyHistoryJson(blocked.trustedKeys));
            }
            return status(404, null);
        });
        RuntimeCommandProcessor.ProcessResult failedWrite = writeFailure.processCommands();
        assertFalse(failedWrite.ok());
        assertEquals("LEDGER_WRITE_FAILED", failedWrite.reason());
    }

    @Test
    void sendTelemetryPostsClosedPayloadAndHandlesRejectionsAndErrors() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        writeCache(fixture);
        List<HttpRequest> seen = new ArrayList<>();
        RuntimeCommandProcessor processor = fixture.processor(request -> {
            seen.add(request);
            return status(200, null);
        });
        RuntimeCommandProcessor.TelemetryResult sent = processor.sendTelemetry();
        assertTrue(sent.ok());
        assertNull(sent.reason());
        assertEquals("inst-001", sent.installationId());
        assertEquals("OK", sent.health());
        assertEquals(true, sent.usable());
        assertEquals(true, sent.cachePresent());
        assertEquals(NOW.toString(), sent.collectedAt());
        assertEquals(1, seen.size());
        HttpRequest request = seen.get(0);
        String rawBody = requestBody(request);
        assertSignedRequest(
                request, fixture.installationKeys.getPublic(), "POST", ControlCenterProtocol.TELEMETRY_PATH, rawBody);
        JsonNode body = MAPPER.readTree(rawBody);
        assertEquals("2.3.4", body.get("appVersion").asString());
        assertEquals("OK", body.get("health").asString());
        assertEquals(NOW.toString(), body.get("collectedAt").asString());
        assertEquals("runtime", body.get("components").get(0).get("name").asString());
        assertEquals("UP", body.get("components").get(0).get("status").asString());
        assertEquals(1, body.get("metrics").get("cache_present").asInt());
        assertEquals(1, body.get("metrics").get("rights_usable").asInt());
        assertFalse(rawBody.contains("inst-001"));
        assertFalse(rawBody.contains("customer-001"));

        RuntimeCommandProcessor revoked = fixture.processor(request2 -> {
            return status(403, MAPPER.readTree("{\"code\":\"CC.INSTALLATION_UNKNOWN\"}"));
        });
        RuntimeCommandProcessor.TelemetryResult purged = revoked.sendTelemetry();
        assertFalse(purged.ok());
        assertEquals("CC.INSTALLATION_UNKNOWN", purged.reason());
        assertEquals(403, purged.status());
        assertTrue(purged.purged());
        assertFalse(Files.exists(fixture.cachePath));

        writeCache(fixture);
        RuntimeCommandProcessor forbidden =
                fixture.processor(request2 -> status(403, MAPPER.readTree("{\"code\":\"CC.FORBIDDEN\"}")));
        RuntimeCommandProcessor.TelemetryResult kept = forbidden.sendTelemetry();
        assertFalse(kept.ok());
        assertEquals("CC.FORBIDDEN", kept.reason());
        assertFalse(kept.purged());
        assertTrue(Files.exists(fixture.cachePath));

        RuntimeCommandProcessor anonymous = fixture.processor(request2 -> status(403, null));
        RuntimeCommandProcessor.TelemetryResult fallback = anonymous.sendTelemetry();
        assertEquals("FORBIDDEN", fallback.reason());
        assertFalse(fallback.purged());

        RuntimeCommandProcessor serverError = fixture.processor(request2 -> status(500, null));
        RuntimeCommandProcessor.TelemetryResult httpError = serverError.sendTelemetry();
        assertEquals("HTTP_500", httpError.reason());
        assertEquals(500, httpError.status());

        RuntimeCommandProcessor offline = fixture.processor(request2 -> {
            throw new IOException("down");
        });
        RuntimeCommandProcessor.TelemetryResult network = offline.sendTelemetry();
        assertEquals("NETWORK_ERROR", network.reason());

        RuntimeCommandProcessor interrupted = fixture.processor(request2 -> {
            throw new InterruptedException("stop");
        });
        try {
            RuntimeCommandProcessor.TelemetryResult cancelled = interrupted.sendTelemetry();
            assertEquals("NETWORK_ERROR", cancelled.reason());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void commandLedgerRoundTripsValidatesAndWritesAtomically() throws Exception {
        Fixture fixture = new Fixture(tempDir);
        ObjectNode result = MAPPER.createObjectNode();
        result.put("status", "SUCCEEDED");
        result.put("summary", "ok");
        CommandLedger.Ledger ledger = new CommandLedger.Ledger(null);
        assertTrue(ledger.entries().isEmpty());
        assertNull(ledger.entry(CMD_ID));
        CommandLedger.Ledger withEntries = ledger.withEntry(
                        CMD_ID, new CommandLedger.Entry("idem-1", NOW.toString(), result, null, "PENDING"))
                .withEntry(
                        CMD_ID_2,
                        new CommandLedger.Entry(
                                "idem-2",
                                NOW.plusSeconds(1).toString(),
                                result,
                                NOW.plusSeconds(2).toString(),
                                "REPORTED"));
        assertTrue(ledger.entries().isEmpty());
        assertEquals("PENDING", withEntries.entry(CMD_ID).outcome());
        CommandLedger.writeAtomic(fixture.ledgerPath, withEntries);
        Optional<CommandLedger.Ledger> read = CommandLedger.read(fixture.ledgerPath);
        assertTrue(read.isPresent());
        CommandLedger.Entry first = read.get().entry(CMD_ID);
        assertEquals("idem-1", first.idempotencyKey());
        assertNull(first.reportedAt());
        assertEquals("PENDING", first.outcome());
        assertEquals(result, first.result());
        CommandLedger.Entry second = read.get().entry(CMD_ID_2);
        assertEquals(NOW.plusSeconds(2).toString(), second.reportedAt());
        assertEquals("REPORTED", second.outcome());
        JsonNode stored = MAPPER.readTree(Files.readString(fixture.ledgerPath));
        assertEquals(1, stored.get("v").asInt());
        assertTrue(stored.get("entries").get(CMD_ID).get("reportedAt").isNull());
        List<Path> leftovers = new ArrayList<>();
        try (var stream = Files.list(fixture.ledgerPath.getParent())) {
            stream.filter(path -> path.getFileName().toString().endsWith(".tmp"))
                    .forEach(leftovers::add);
        }
        assertTrue(leftovers.isEmpty());

        assertTrue(CommandLedger.read(tempDir.resolve("absent.json")).isEmpty());
        for (String invalid : List.of(
                "not-json",
                "[]",
                "{\"v\":2,\"entries\":{}}",
                "{\"v\":1}",
                "{\"v\":1,\"entries\":[]}",
                "{\"v\":1,\"entries\":{\"x\":{}}}",
                "{\"v\":1,\"entries\":{\"x\":{\"idempotencyKey\":\"k\",\"executedAt\":\"t\",\"result\":{},"
                        + "\"reportedAt\":1,\"outcome\":\"PENDING\"}}}",
                "{\"v\":1,\"entries\":{\"x\":{\"idempotencyKey\":\"k\",\"executedAt\":\"t\",\"result\":\"no\","
                        + "\"reportedAt\":null,\"outcome\":\"PENDING\"}}}")) {
            Path invalidPath = tempDir.resolve("invalid-ledger.json");
            Files.writeString(invalidPath, invalid, StandardCharsets.UTF_8);
            assertTrue(CommandLedger.read(invalidPath).isEmpty(), invalid);
        }
    }
}
