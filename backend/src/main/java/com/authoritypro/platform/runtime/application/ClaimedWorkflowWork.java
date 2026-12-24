package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowPhase;
import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record ClaimedWorkflowWork(
        UUID tenantId,
        UUID instanceId,
        String workflowKey,
        int definitionVersion,
        WorkflowPhase phase,
        int stepOrder,
        String stepKey,
        String contract,
        int contractVersion,
        int attemptCount,
        int maxAttempts,
        int timeoutSeconds,
        UUID leaseToken,
        String leaseOwner,
        String inputPayload,
        UUID correlationId,
        UUID initiatorActorId,
        Instant deadline) {
    public ClaimedWorkflowWork {
        tenantId = WorkflowRules.requireUuid(tenantId);
        instanceId = WorkflowRules.requireUuid(instanceId);
        workflowKey = WorkflowRules.requireToken(workflowKey);
        if (definitionVersion < 1
                || phase == null
                || stepOrder < 1
                || stepOrder > 64
                || contractVersion < 1
                || attemptCount < 1
                || attemptCount > 8
                || maxAttempts < 1
                || maxAttempts > 8
                || timeoutSeconds < 1
                || timeoutSeconds > 3600) {
            throw WorkflowRules.invalid();
        }
        stepKey = WorkflowRules.requireStepToken(stepKey);
        contract = WorkflowRules.requireToken(contract);
        leaseToken = WorkflowRules.requireUuid(leaseToken);
        if (leaseOwner == null || leaseOwner.isBlank() || leaseOwner.length() > 128) {
            throw WorkflowRules.invalid();
        }
        inputPayload = WorkflowRules.requirePayload(inputPayload, 65536);
        correlationId = WorkflowRules.requireUuid(correlationId);
        initiatorActorId = WorkflowRules.requireUuid(initiatorActorId);
        deadline = WorkflowRules.requireInstant(deadline);
    }
}
