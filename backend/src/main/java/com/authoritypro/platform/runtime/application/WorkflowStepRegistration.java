package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowRules;

public record WorkflowStepRegistration(String contract, int contractVersion, WorkflowStepHandler handler) {
    public WorkflowStepRegistration {
        contract = WorkflowRules.requireToken(contract);
        if (contractVersion < 1 || handler == null) {
            throw WorkflowRules.invalid();
        }
    }
}
