package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowHistoryEvent;
import java.time.Instant;
import java.util.UUID;

public record WorkflowHistoryView(
        UUID tenantId,
        UUID instanceId,
        long historyOrder,
        WorkflowHistoryEvent eventType,
        Integer stepOrder,
        String detailCode,
        UUID actorId,
        Instant occurredAt) {}
