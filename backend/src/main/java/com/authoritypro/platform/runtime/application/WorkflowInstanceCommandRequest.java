package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.time.Instant;
import java.util.UUID;

public record WorkflowInstanceCommandRequest(
        UUID tenantId, UUID actorId, String idempotencyKey, UUID instanceId, String detailCode, Instant now) {
    public WorkflowInstanceCommandRequest {
        tenantId = WorkflowRules.requireUuid(tenantId);
        actorId = WorkflowRules.requireUuid(actorId);
        if (idempotencyKey == null) {
            throw WorkflowRules.invalid();
        }
        instanceId = WorkflowRules.requireUuid(instanceId);
        detailCode = WorkflowRules.requireDetailCodeNullable(detailCode);
        now = WorkflowRules.requireInstant(now);
    }
}
