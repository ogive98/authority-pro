package com.authoritypro.platform.runtime.domain;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;

public record CommandIdempotencyPolicy(Duration keyRetention) {
    /** Approved with a 24 h client retry window; after expiry duplicates are no longer detectable. */
    public static final CommandIdempotencyPolicy PRODUCTION = new CommandIdempotencyPolicy(Duration.ofHours(24));

    public CommandIdempotencyPolicy {
        if (keyRetention == null || keyRetention.isZero() || keyRetention.isNegative()) {
            throw CommandIdempotencyRules.invalid();
        }
    }

    public Instant expiresAt(Instant now) {
        CommandIdempotencyRules.requireInstant(now);
        try {
            return now.plus(keyRetention);
        } catch (DateTimeException overflow) {
            throw CommandIdempotencyRules.invalid();
        }
    }
}
