package com.authoritypro.platform.runtime.domain;

import java.time.Duration;
import java.time.Instant;

public record SchedulerPolicy(Duration tickInterval, SchedulerMisfirePolicy misfirePolicy) {
    public static final SchedulerPolicy PRODUCTION =
            new SchedulerPolicy(Duration.ofSeconds(1), SchedulerMisfirePolicy.COALESCE_RUN_ONCE_ON_RECOVERY);

    public SchedulerPolicy {
        if (tickInterval == null || tickInterval.isZero() || tickInterval.isNegative() || misfirePolicy == null) {
            throw OutboxRules.invalid();
        }
    }

    public boolean misfired(Instant scheduledDueAt, Instant now) {
        OutboxRules.requireInstant(scheduledDueAt);
        OutboxRules.requireInstant(now);
        return scheduledDueAt.plus(tickInterval).isBefore(now);
    }
}
