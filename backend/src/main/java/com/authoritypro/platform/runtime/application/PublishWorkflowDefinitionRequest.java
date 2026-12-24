package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowDefinition;
import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record PublishWorkflowDefinitionRequest(
        UUID tenantId, UUID actorId, String idempotencyKey, WorkflowDefinition definition, Instant now) {
    public PublishWorkflowDefinitionRequest {
        tenantId = WorkflowRules.requireUuid(tenantId);
        actorId = WorkflowRules.requireUuid(actorId);
        if (idempotencyKey == null || definition == null) {
            throw WorkflowRules.invalid();
        }
        now = WorkflowRules.requireInstant(now);
    }
}
