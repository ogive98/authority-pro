package com.authoritypro.platform.runtime.domain;

import java.util.UUID;

/** Reserved technical actor context for background lease operations, not a user identity. */
public final class OutboxContext {
    public static final UUID SCHEDULER_ACTOR_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private OutboxContext() {}
}
