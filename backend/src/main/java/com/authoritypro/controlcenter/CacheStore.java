package com.authoritypro.controlcenter;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Atomic JSON cache of the last verified bootstrap response; never stores a private key. */
public final class CacheStore {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private CacheStore() {}

    public record Cache(
            int cacheVersion,
            String acceptedAt,
            ExpectedBinding expected,
            List<TrustedKey> trustedKeys,
            String lastIssuedAt,
            JsonNode response) {}

    public static Optional<Cache> read(Path cachePath) {
        try {
            JsonNode root = MAPPER.readTree(Files.readAllBytes(cachePath));
            if (root == null || !root.isObject()) return Optional.empty();
            JsonNode version = root.get("cacheVersion");
            JsonNode response = root.get("response");
            JsonNode trustedKeysNode = root.get("trustedKeys");
            JsonNode lastIssuedAt = root.get("lastIssuedAt");
            if (version == null
                    || !version.isIntegralNumber()
                    || version.asInt() != ControlCenterProtocol.CACHE_VERSION
                    || response == null
                    || !response.isObject()
                    || trustedKeysNode == null
                    || !trustedKeysNode.isArray()
                    || lastIssuedAt == null
                    || !lastIssuedAt.isString()) {
                return Optional.empty();
            }
            List<TrustedKey> trustedKeys = TrustedKey.parseList(trustedKeysNode);
            if (trustedKeys == null) return Optional.empty();
            JsonNode acceptedAt = root.get("acceptedAt");
            return Optional.of(new Cache(
                    ControlCenterProtocol.CACHE_VERSION,
                    acceptedAt != null && acceptedAt.isString() ? acceptedAt.asString() : null,
                    expected(root.get("expected")),
                    trustedKeys,
                    lastIssuedAt.asString(),
                    response));
        } catch (IOException | RuntimeException absentOrInvalid) {
            return Optional.empty();
        }
    }

    public static void writeAtomic(Path cachePath, Cache cache) throws IOException {
        Path parent = cachePath.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = cachePath.resolveSibling(
                cachePath.getFileName() + "." + UUID.randomUUID().toString().replace("-", "") + ".tmp");
        byte[] bytes;
        try {
            bytes = MAPPER.writeValueAsBytes(serialize(cache));
        } catch (RuntimeException invalid) {
            throw new IOException("CACHE_SERIALIZATION_FAILED", invalid);
        }
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, cachePath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(temporary, cachePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException failure) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // The original failure is more useful than a cleanup failure.
            }
            if (failure instanceof IOException io) throw io;
            throw failure;
        }
    }

    private static Map<String, Object> serialize(Cache cache) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("cacheVersion", ControlCenterProtocol.CACHE_VERSION);
        root.put("acceptedAt", cache.acceptedAt());
        root.put("expected", binding(cache.expected()));
        List<Map<String, Object>> keys = new ArrayList<>();
        if (cache.trustedKeys() != null) {
            for (TrustedKey key : cache.trustedKeys()) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("keyId", key.keyId());
                entry.put("publicKey", key.publicKey());
                entry.put("status", key.status());
                keys.add(entry);
            }
        }
        root.put("trustedKeys", keys);
        root.put("lastIssuedAt", cache.lastIssuedAt());
        root.put("response", cache.response());
        return root;
    }

    private static Map<String, Object> binding(ExpectedBinding expected) {
        if (expected == null) return null;
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("installationId", expected.installationId());
        binding.put("instanceId", expected.instanceId());
        binding.put("customerId", expected.customerId());
        binding.put("edition", expected.edition());
        binding.put("environment", expected.environment());
        return binding;
    }

    private static ExpectedBinding expected(JsonNode node) {
        if (node == null || !node.isObject()) return null;
        String installationId = text(node.get("installationId"));
        String instanceId = text(node.get("instanceId"));
        String customerId = text(node.get("customerId"));
        String edition = text(node.get("edition"));
        String environment = text(node.get("environment"));
        if (installationId == null
                || instanceId == null
                || customerId == null
                || edition == null
                || environment == null) {
            return null;
        }
        return new ExpectedBinding(installationId, instanceId, customerId, edition, environment);
    }

    private static String text(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }
}
