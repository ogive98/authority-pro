package com.authoritypro.platform.runtime.application;

public record WorkflowDispatchResult(ClaimedWorkflowWork work, WorkflowDispatchOutcome outcome, boolean acknowledged) {
    public WorkflowDispatchResult {
        if (work == null || outcome == null) {
            throw new IllegalArgumentException("WORKFLOW_DISPATCH_RESULT_INVALID");
        }
        if (outcome == WorkflowDispatchOutcome.STALE && acknowledged) {
            throw new IllegalArgumentException("WORKFLOW_DISPATCH_RESULT_INVALID");
        }
    }
}
