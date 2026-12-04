package com.authoritypro.platform.identity.application;

import java.time.Instant;
import java.util.List;

/**
 * Read and targeted-revocation surface over the caller's own sessions. Session identifiers are
 * credential material, so callers only ever see a derived reference.
 */
public interface SessionDirectory {
    Inventory list(String userId, String currentSessionId);

    Outcome revoke(String userId, String reference, String currentSessionId);

    record Summary(String reference, Instant created, Instant lastAccessed, boolean current) {}

    record Inventory(List<Summary> sessions) {}

    enum Outcome {
        REVOKED,
        CURRENT,
        UNKNOWN
    }
}
