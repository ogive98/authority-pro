package com.authoritypro.platform.runtime.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WorkflowEvents {
    public static final String PRODUCER = "runtime";
    public static final String AGGREGATE_TYPE = "workflow-instance";
    public static final int EVENT_VERSION = 1;
    public static final String INSTANCE_STARTED = "workflow.instance.started";
    public static final String INSTANCE_SUSPENDED = "workflow.instance.suspended";
    public static final String INSTANCE_RESUMED = "workflow.instance.resumed";
    public static final String APPROVAL_REQUESTED = "workflow.approval.requested";
    public static final String APPROVAL_DECIDED = "workflow.approval.decided";
    public static final String INSTANCE_COMPENSATING = "workflow.instance.compensating";
    public static final String INSTANCE_COMPLETED = "workflow.instance.completed";
    public static final String INSTANCE_FAILED = "workflow.instance.failed";
    public static final String INSTANCE_CANCELLED = "workflow.instance.cancelled";
    public static final List<String> TYPES = List.of(
            INSTANCE_STARTED,
            APPROVAL_REQUESTED,
            APPROVAL_DECIDED,
            INSTANCE_SUSPENDED,
            INSTANCE_RESUMED,
            INSTANCE_COMPENSATING,
            INSTANCE_COMPLETED,
            INSTANCE_FAILED,
            INSTANCE_CANCELLED);

    private WorkflowEvents() {}

    public static List<OutboxRegistration> registrationsFor(String consumerId) {
        String consumer = OutboxRules.requireContractToken(consumerId, 96);
        List<OutboxRegistration> registrations = new ArrayList<>(TYPES.size());
        for (String type : TYPES) {
            registrations.add(new OutboxRegistration(consumer, type, EVENT_VERSION));
        }
        return List.copyOf(registrations);
    }

    public static String payload(
            String workflowKey,
            int definitionVersion,
            UUID instanceId,
            WorkflowInstanceState state,
            Integer stepOrder,
            String detailCode) {
        workflowKey = WorkflowRules.requireToken(workflowKey);
        if (definitionVersion < 1 || instanceId == null || state == null) {
            throw WorkflowRules.invalid();
        }
        if (stepOrder != null && (stepOrder < 1 || stepOrder > 64)) {
            throw WorkflowRules.invalid();
        }
        detailCode = WorkflowRules.requireDetailCodeNullable(detailCode);
        StringBuilder json = new StringBuilder(192);
        json.append('{')
                .append("\"workflowKey\":\"")
                .append(workflowKey)
                .append("\",\"definitionVersion\":")
                .append(definitionVersion)
                .append(",\"instanceId\":\"")
                .append(instanceId)
                .append("\",\"state\":\"")
                .append(state.name())
                .append('"');
        if (stepOrder != null) {
            json.append(",\"stepOrder\":").append(stepOrder);
        }
        if (detailCode != null) {
            json.append(",\"detail\":\"").append(detailCode).append('"');
        }
        return json.append('}').toString();
    }
}
