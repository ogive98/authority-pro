package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowStepMode;

public record WorkflowSimulatedStep(
        int stepOrder,
        String stepKey,
        String contract,
        int contractVersion,
        WorkflowStepMode mode,
        int maxAttempts,
        int timeoutSeconds,
        String compensationContract,
        Integer compensationVersion) {}
