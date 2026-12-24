package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record StartWorkflowRequest(
        UUID tenantId,
        UUID actorId,
        String idempotencyKey,
        String workflowKey,
        int definitionVersion,
        String inputPayload,
        UUID correlationId,
        Instant now) {
    public StartWorkflowRequest {
        tenantId = WorkflowRules.requireUuid(tenantId);
        actorId = WorkflowRules.requireUuid(actorId);
        if (idempotencyKey == null || definitionVersion < 1) {
            throw WorkflowRules.invalid();
        }
        workflowKey = WorkflowRules.requireToken(workflowKey);
        inputPayload = WorkflowRules.requirePayload(inputPayload, 65536);
        correlationId = WorkflowRules.requireUuid(correlationId);
        now = WorkflowRules.requireInstant(now);
    }
}
