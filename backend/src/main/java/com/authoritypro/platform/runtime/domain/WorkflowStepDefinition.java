package com.authoritypro.platform.runtime.domain;

public record WorkflowStepDefinition(
        int stepOrder,
        String stepKey,
        String contract,
        int contractVersion,
        WorkflowStepMode mode,
        int maxAttempts,
        int timeoutSeconds,
        String compensationContract,
        Integer compensationVersion) {
    public WorkflowStepDefinition {
        if (stepOrder < 1
                || stepOrder > 64
                || contractVersion < 1
                || mode == null
                || maxAttempts < 1
                || maxAttempts > 8
                || timeoutSeconds < 1
                || timeoutSeconds > 3600) {
            throw WorkflowRules.invalid();
        }
        stepKey = WorkflowRules.requireStepToken(stepKey);
        contract = WorkflowRules.requireToken(contract);
        if ((compensationContract == null) != (compensationVersion == null)) {
            throw WorkflowRules.invalid();
        }
        if (compensationContract != null) {
            if (compensationVersion < 1 || mode != WorkflowStepMode.NORMAL) {
                throw WorkflowRules.invalid();
            }
            compensationContract = WorkflowRules.requireToken(compensationContract);
        }
    }

    public boolean hasCompensation() {
        return compensationContract != null;
    }
}
