package com.authoritypro.platform.runtime.domain;

public enum WorkflowCompensationStatus {
    PENDING,
    LEASED,
    COMPLETED,
    FAILED;

    public boolean terminal() {
        return this == COMPLETED || this == FAILED;
    }
}
