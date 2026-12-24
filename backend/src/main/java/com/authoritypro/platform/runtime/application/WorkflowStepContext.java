package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowPhase;
import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record WorkflowStepContext(
        UUID tenantId,
        UUID instanceId,
        String workflowKey,
        int definitionVersion,
        UUID correlationId,
        UUID initiatorActorId,
        int stepOrder,
        String stepKey,
        String contract,
        int contractVersion,
        WorkflowPhase phase,
        int attemptCount,
        int maxAttempts,
        String inputPayload,
        Instant deadline,
        Instant now) {
    public WorkflowStepContext {
        tenantId = WorkflowRules.requireUuid(tenantId);
        instanceId = WorkflowRules.requireUuid(instanceId);
        workflowKey = WorkflowRules.requireToken(workflowKey);
        if (definitionVersion < 1
                || correlationId == null
                || initiatorActorId == null
                || stepOrder < 1
                || stepOrder > 64
                || contractVersion < 1
                || phase == null
                || attemptCount < 1
                || attemptCount > 8
                || maxAttempts < 1
                || maxAttempts > 8) {
            throw WorkflowRules.invalid();
        }
        stepKey = WorkflowRules.requireStepToken(stepKey);
        contract = WorkflowRules.requireToken(contract);
        inputPayload = WorkflowRules.requirePayload(inputPayload, 65536);
        deadline = WorkflowRules.requireInstant(deadline);
        now = WorkflowRules.requireInstant(now);
    }
}
