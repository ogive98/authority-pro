package com.authoritypro.platform.runtime.domain;

import java.time.Duration;

public record OutboxPolicy(
        int maxAttempts,
        Duration initialDelay,
        Duration delayCap,
        Duration defaultLease,
        Duration publicationRetention,
        Duration inboxRetention,
        Duration replayWindow) {
    public static final OutboxPolicy PRODUCTION = new OutboxPolicy(
            8,
            Duration.ofSeconds(1),
            Duration.ofMinutes(5),
            Duration.ofSeconds(30),
            Duration.ofHours(1),
            Duration.ofHours(24),
            Duration.ofHours(1));
    private static final double MAX_JITTER_FRACTION = 0.25;

    public OutboxPolicy {
        if (maxAttempts < 1
                || initialDelay == null
                || delayCap == null
                || defaultLease == null
                || !positive(initialDelay)
                || !positive(delayCap)
                || !positive(defaultLease)
                || initialDelay.compareTo(delayCap) > 0) {
            throw OutboxRules.invalid();
        }
        validateRetentionWindows(publicationRetention, inboxRetention, replayWindow);
    }

    public static void validateRetentionWindows(
            Duration publicationRetention, Duration inboxRetention, Duration replayWindow) {
        if (publicationRetention == null
                || inboxRetention == null
                || replayWindow == null
                || !positive(publicationRetention)
                || !positive(inboxRetention)
                || !positive(replayWindow)) {
            throw OutboxRules.invalid();
        }
        if (inboxRetention.compareTo(replayWindow) <= 0) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_INBOX_RETENTION_NOT_BEYOND_REPLAY_WINDOW);
        }
        if (publicationRetention.compareTo(inboxRetention) > 0) {
            throw new OutboxRejectedException(OutboxErrorCode.OUTBOX_PUBLICATION_RETENTION_OUTRUNS_INBOX);
        }
    }

    public long attemptBudget(int replayCount) {
        if (replayCount < 0) {
            throw OutboxRules.invalid();
        }
        return (long) maxAttempts * (replayCount + 1L);
    }

    public long backoffMillis(int attemptCount, double jitterFraction) {
        if (attemptCount < 1 || Double.isNaN(jitterFraction) || jitterFraction < 0 || jitterFraction >= 1) {
            throw OutboxRules.invalid();
        }
        long cap = delayCap.toMillis();
        long base = initialDelay.toMillis();
        for (int index = 1; index < attemptCount && base < cap; index++) {
            base = Math.min(cap, base * 2);
        }
        long jittered = base + (long) Math.floor(base * MAX_JITTER_FRACTION * jitterFraction);
        return Math.min(cap, jittered);
    }

    private static boolean positive(Duration value) {
        return !value.isZero() && !value.isNegative();
    }
}
