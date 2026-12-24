package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record WorkflowAuthorizationRequest(
        UUID tenantId,
        UUID actorId,
        UUID initiatorActorId,
        WorkflowAction action,
        String workflowKey,
        Integer definitionVersion,
        UUID instanceId,
        Integer stepOrder,
        String stepKey,
        String contract,
        Integer contractVersion,
        UUID correlationId,
        Instant now) {
    public WorkflowAuthorizationRequest {
        tenantId = WorkflowRules.requireUuid(tenantId);
        actorId = WorkflowRules.requireUuid(actorId);
        initiatorActorId = initiatorActorId == null ? actorId : WorkflowRules.requireUuid(initiatorActorId);
        if (action == null) {
            throw WorkflowRules.invalid();
        }
        if (workflowKey != null) {
            workflowKey = WorkflowRules.requireToken(workflowKey);
        }
        if (definitionVersion != null && definitionVersion < 1) {
            throw WorkflowRules.invalid();
        }
        if (stepOrder != null && (stepOrder < 1 || stepOrder > 64)) {
            throw WorkflowRules.invalid();
        }
        if (stepKey != null) {
            stepKey = WorkflowRules.requireStepToken(stepKey);
        }
        if (contract != null) {
            contract = WorkflowRules.requireToken(contract);
        }
        if (contractVersion != null && contractVersion < 1) {
            throw WorkflowRules.invalid();
        }
        now = WorkflowRules.requireInstant(now);
    }
}
