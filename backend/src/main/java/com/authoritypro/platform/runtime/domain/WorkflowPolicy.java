package com.authoritypro.platform.runtime.domain;

import java.time.Duration;

public record WorkflowPolicy(
        int maxStepAttempts,
        Duration initialRetryDelay,
        Duration retryDelayCap,
        Duration defaultLease,
        int maxSteps,
        int maxPayloadBytes) {
    public static final WorkflowPolicy PRODUCTION =
            new WorkflowPolicy(8, Duration.ofSeconds(1), Duration.ofMinutes(5), Duration.ofSeconds(30), 64, 65536);
    private static final double MAX_JITTER_FRACTION = 0.25;

    public WorkflowPolicy {
        if (maxStepAttempts < 1
                || maxStepAttempts > 8
                || initialRetryDelay == null
                || retryDelayCap == null
                || defaultLease == null
                || !positive(initialRetryDelay)
                || !positive(retryDelayCap)
                || !positive(defaultLease)
                || initialRetryDelay.compareTo(retryDelayCap) > 0
                || maxSteps < 1
                || maxSteps > 64
                || maxPayloadBytes < 1
                || maxPayloadBytes > 65536) {
            throw WorkflowRules.invalid();
        }
    }

    public long backoffMillis(int attemptCount, double jitterFraction) {
        if (attemptCount < 1 || Double.isNaN(jitterFraction) || jitterFraction < 0 || jitterFraction >= 1) {
            throw WorkflowRules.invalid();
        }
        long cap = retryDelayCap.toMillis();
        long base = initialRetryDelay.toMillis();
        for (int index = 1; index < attemptCount && base < cap; index++) {
            base = base > cap / 2 ? cap : base * 2;
        }
        long jittered = base + (long) Math.floor(base * MAX_JITTER_FRACTION * jitterFraction);
        return Math.min(cap, jittered);
    }

    public Duration leaseFor(int timeoutSeconds) {
        if (timeoutSeconds < 1) {
            throw WorkflowRules.invalid();
        }
        Duration stepTimeout = Duration.ofSeconds(timeoutSeconds);
        return defaultLease.compareTo(stepTimeout) <= 0 ? defaultLease : stepTimeout;
    }

    private static boolean positive(Duration value) {
        return !value.isZero() && !value.isNegative();
    }
}
