package com.authoritypro.platform.runtime.domain;

public enum WorkflowInstanceState {
    RUNNING,
    WAITING_APPROVAL,
    SUSPENDED,
    COMPENSATING,
    COMPLETED,
    FAILED,
    CANCELLED;

    public boolean terminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }

    public boolean active() {
        return this == RUNNING || this == COMPENSATING;
    }
}
