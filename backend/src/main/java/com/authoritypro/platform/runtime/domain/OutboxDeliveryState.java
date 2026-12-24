package com.authoritypro.platform.runtime.domain;

import java.time.Instant;
import java.util.UUID;

public record OutboxDeliveryState(
        OutboxDeliveryStatus status,
        int attemptCount,
        int replayCount,
        Instant nextAttemptAt,
        UUID leaseToken,
        String leaseOwner,
        Instant leaseExpiresAt,
        Instant parkedAt,
        Instant completedAt,
        String lastErrorCode) {}
