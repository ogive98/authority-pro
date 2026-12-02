package com.authoritypro.platform.identity.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Bounded per-source admission for authentication attempts: five failures inside a fifteen-minute
 * window block the source until the window ages out. Account-level locking would need a different
 * contract and is deliberately deferred (the approved attempt path is per source).
 */
public interface LoginThrottle {
    int MAX_FAILURES = 5;
    Duration WINDOW = Duration.ofMinutes(15);
    int MAX_SOURCES = 1024;

    boolean blocked(String source, Instant now);

    void failed(String source, Instant now);

    void succeeded(String source);
}
