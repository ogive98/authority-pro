package com.authoritypro.platform.runtime.domain;

import java.time.Instant;
import java.util.UUID;

public record CommandIdempotencyRequest(
        CommandScope scope,
        UUID actorId,
        String commandContract,
        int commandVersion,
        String idempotencyKey,
        String requestFingerprint,
        Instant now) {
    public CommandIdempotencyRequest {
        if (scope == null) {
            throw CommandIdempotencyRules.invalid();
        }
        CommandIdempotencyRules.requireUuid(actorId);
        CommandIdempotencyRules.requireContract(commandContract);
        CommandIdempotencyRules.requirePositiveVersion(commandVersion);
        CommandIdempotencyRules.requireKey(idempotencyKey);
        CommandIdempotencyRules.requireFingerprint(requestFingerprint);
        CommandIdempotencyRules.requireInstant(now);
    }

    public UUID tenantId() {
        return scope.tenantId();
    }
}
