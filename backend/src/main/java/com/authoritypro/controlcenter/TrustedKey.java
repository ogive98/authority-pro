package com.authoritypro.controlcenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;

public record TrustedKey(String keyId, String publicKey, String status) {
    public TrustedKey {
        Objects.requireNonNull(keyId, "keyId");
        Objects.requireNonNull(publicKey, "publicKey");
    }

    /** Only an explicit ACTIVE or RETIRED signing key is a trust anchor (ADR-0038 section 8). */
    public boolean trustAnchor() {
        return status != null && ControlCenterProtocol.TRUST_ANCHOR_STATUSES.contains(status);
    }

    public static List<TrustedKey> parseList(JsonNode entries) {
        if (entries == null || !entries.isArray()) return null;
        List<TrustedKey> keys = new ArrayList<>();
        for (JsonNode entry : entries) {
            if (entry == null || !entry.isObject()) continue;
            JsonNode keyId = entry.get("keyId");
            JsonNode publicKey = entry.get("publicKey");
            if (keyId == null || !keyId.isString() || publicKey == null || !publicKey.isString()) continue;
            JsonNode status = entry.get("status");
            keys.add(new TrustedKey(
                    keyId.asString(),
                    publicKey.asString(),
                    status != null && status.isString() ? status.asString() : null));
        }
        return keys;
    }
}
