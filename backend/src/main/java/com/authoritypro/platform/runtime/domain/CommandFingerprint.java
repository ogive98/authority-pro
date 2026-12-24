package com.authoritypro.platform.runtime.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 fingerprint over the canonical logical identity and canonical request input. */
public final class CommandFingerprint {
    private static final String DOMAIN_TAG = "authority-pro.command.v1";

    private CommandFingerprint() {}

    public static String compute(
            CommandScope scope, String commandContract, int commandVersion, String canonicalInput) {
        if (scope == null) {
            throw CommandIdempotencyRules.invalid();
        }
        String contract = CommandIdempotencyRules.requireContract(commandContract);
        CommandIdempotencyRules.requirePositiveVersion(commandVersion);
        String input = CommandIdempotencyRules.requireCanonicalInput(canonicalInput);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            update(digest, DOMAIN_TAG);
            update(digest, scope.tenantId().toString());
            update(digest, scope.companyId() == null ? "" : scope.companyId().toString());
            update(digest, scope.siteId() == null ? "" : scope.siteId().toString());
            update(digest, contract);
            update(digest, Integer.toString(commandVersion));
            update(digest, input);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 unavailable", failure);
        }
    }

    private static void update(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update((byte) (bytes.length >>> 24));
        digest.update((byte) (bytes.length >>> 16));
        digest.update((byte) (bytes.length >>> 8));
        digest.update((byte) bytes.length);
        digest.update(bytes);
    }
}
