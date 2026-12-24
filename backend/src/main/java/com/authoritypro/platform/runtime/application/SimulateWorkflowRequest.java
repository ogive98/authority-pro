package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record SimulateWorkflowRequest(
        UUID tenantId, UUID actorId, String workflowKey, int definitionVersion, String inputPayload, Instant now) {
    public SimulateWorkflowRequest {
        tenantId = WorkflowRules.requireUuid(tenantId);
        actorId = WorkflowRules.requireUuid(actorId);
        workflowKey = WorkflowRules.requireToken(workflowKey);
        if (definitionVersion < 1) {
            throw WorkflowRules.invalid();
        }
        inputPayload = WorkflowRules.requirePayload(inputPayload, 65536);
        now = WorkflowRules.requireInstant(now);
    }
}
