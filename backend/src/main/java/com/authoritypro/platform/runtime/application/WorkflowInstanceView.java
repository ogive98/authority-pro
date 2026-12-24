package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowInstanceState;
import java.time.Instant;
import java.util.UUID;

public record WorkflowInstanceView(
        UUID tenantId,
        UUID instanceId,
        String workflowKey,
        int definitionVersion,
        WorkflowInstanceState status,
        Integer currentStepOrder,
        int attemptCount,
        UUID correlationId,
        UUID initiatorActorId,
        String failureCode,
        WorkflowInstanceState compensationTarget,
        String leaseOwner,
        Instant leaseExpiresAt,
        Instant nextActionAt,
        long version,
        long historyCount,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt) {}
