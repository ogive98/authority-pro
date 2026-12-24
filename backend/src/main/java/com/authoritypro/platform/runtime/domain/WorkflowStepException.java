package com.authoritypro.platform.runtime.domain;

public final class WorkflowStepException extends RuntimeException {
    private final String errorCode;
    private final boolean deterministic;

    public WorkflowStepException(String errorCode) {
        this(errorCode, true);
    }

    public WorkflowStepException(String errorCode, boolean deterministic) {
        super(WorkflowRules.requireErrorCode(errorCode));
        this.errorCode = errorCode;
        this.deterministic = deterministic;
    }

    public String errorCode() {
        return errorCode;
    }

    public boolean deterministic() {
        return deterministic;
    }
}
