package com.authoritypro.platform.identity.application;

import java.util.UUID;

/** Resolves a verified federated subject to an existing active local account, linking on first use. */
public interface FederatedIdentityStore {
    record FederatedUser(UUID userId, String displayName) {}

    FederatedUser resolveOrLink(String issuer, String subject, String normalizedEmail);
}
