package com.authoritypro.platform.runtime.infrastructure.bootstrap;

import com.authoritypro.controlcenter.ControlCenterProtocol;
import com.authoritypro.controlcenter.RefreshResult;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Pure refresh scheduling rules of ADR-0038 section 7: minimum delay, bounded jitter, bounded
 * backoff capped before the offline window, revocation stop and clock-skew pause. It reads no
 * clock, network or storage and grants no licence or entitlement.
 */
public final class BootstrapRefreshPolicy {
    public static final Duration MINIMUM_DELAY = Duration.ofSeconds(60);
    public static final int MAXIMUM_JITTER_SECONDS = 60;
    public static final String CLOCK_SKEW_REASON = "CC.SIGNATURE_TIMESTAMP_SKEW";
    public static final List<Duration> FAILURE_BACKOFF =
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15), Duration.ofMinutes(60));

    public enum Decision {
        SCHEDULE,
        STOP_REVOKED,
        PAUSE_CLOCK_SKEW
    }

    private BootstrapRefreshPolicy() {}

    public static Decision classify(RefreshResult result) {
        if (result != null && !result.ok()) {
            String reason = result.reason();
            if (reason != null && ControlCenterProtocol.PURGE_CODES.contains(reason)) return Decision.STOP_REVOKED;
            if (CLOCK_SKEW_REASON.equals(reason)) return Decision.PAUSE_CLOCK_SKEW;
        }
        return Decision.SCHEDULE;
    }

    /**
     * Next attempt after an accepted bundle: at {@code refreshAfter} with a 60 s floor and 0–60 s
     * jitter. A missing or past {@code refreshAfter} falls back to the floor plus jitter.
     */
    public static Duration successDelay(Instant refreshAfter, Instant now, int jitterSeconds) {
        Duration base = MINIMUM_DELAY;
        if (refreshAfter != null && now != null) {
            Duration untilRefresh = Duration.between(now, refreshAfter);
            if (untilRefresh.compareTo(base) > 0) base = untilRefresh;
        }
        return base.plusSeconds(clampJitter(jitterSeconds));
    }

    /**
     * Next attempt after a retryable failure: 1 min, 5 min, 15 min, then 60 min, capped before the
     * cached offline window when it is still open.
     */
    public static Duration failureDelay(int consecutiveFailures, Instant now, Instant offlineCacheUntil) {
        int index = Math.min(Math.max(consecutiveFailures, 1), FAILURE_BACKOFF.size()) - 1;
        Duration delay = FAILURE_BACKOFF.get(index);
        if (offlineCacheUntil != null && now != null && now.isBefore(offlineCacheUntil)) {
            Duration remaining = Duration.between(now, offlineCacheUntil);
            if (remaining.compareTo(delay) < 0) delay = remaining;
        }
        return delay;
    }

    public static int clampJitter(int jitterSeconds) {
        return Math.min(Math.max(jitterSeconds, 0), MAXIMUM_JITTER_SECONDS);
    }
}
