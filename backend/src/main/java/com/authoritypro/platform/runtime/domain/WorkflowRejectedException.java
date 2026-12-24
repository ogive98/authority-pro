package com.authoritypro.platform.runtime.domain;

public final class WorkflowRejectedException extends RuntimeException {
    private final WorkflowErrorCode code;

    public WorkflowRejectedException(WorkflowErrorCode code) {
        super(code.name());
        this.code = code;
    }

    public WorkflowRejectedException(WorkflowErrorCode code, Throwable cause) {
        super(code.name(), cause);
        this.code = code;
    }

    public WorkflowErrorCode code() {
        return code;
    }
}
