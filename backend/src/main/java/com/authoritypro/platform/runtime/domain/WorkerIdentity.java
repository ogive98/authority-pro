package com.authoritypro.platform.runtime.domain;

import java.util.UUID;

/** Bounded technical worker identity; lease ownership is not a user identity. */
public record WorkerIdentity(String workerId) {
    public WorkerIdentity {
        OutboxRules.requireWorkerId(workerId);
    }

    public UUID actorId() {
        return OutboxContext.SCHEDULER_ACTOR_ID;
    }

    public static WorkerIdentity scheduler(String workerId) {
        return new WorkerIdentity(workerId);
    }
}
