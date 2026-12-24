package com.authoritypro.platform.runtime.application;

public enum WorkflowDispatchOutcome {
    COMPLETED,
    RETRY_SCHEDULED,
    FAILED,
    STALE,
    DUPLICATE_EFFECT
}
