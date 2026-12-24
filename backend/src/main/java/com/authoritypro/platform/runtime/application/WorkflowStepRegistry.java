package com.authoritypro.platform.runtime.application;

import com.authoritypro.platform.runtime.domain.WorkflowErrorCode;
import com.authoritypro.platform.runtime.domain.WorkflowRejectedException;
import com.authoritypro.platform.runtime.domain.WorkflowRules;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WorkflowStepRegistry {
    private final Map<String, WorkflowStepHandler> handlers;

    private WorkflowStepRegistry(Map<String, WorkflowStepHandler> handlers) {
        this.handlers = Map.copyOf(handlers);
    }

    public static WorkflowStepRegistry of(List<WorkflowStepRegistration> registrations) {
        if (registrations == null) {
            throw WorkflowRules.invalid();
        }
        Map<String, WorkflowStepHandler> handlers = new LinkedHashMap<>();
        for (WorkflowStepRegistration registration : registrations) {
            if (registration == null) {
                throw WorkflowRules.invalid();
            }
            String key = key(registration.contract(), registration.contractVersion());
            if (handlers.putIfAbsent(key, registration.handler()) != null) {
                throw WorkflowRules.invalid();
            }
        }
        return new WorkflowStepRegistry(handlers);
    }

    public boolean contains(String contract, int contractVersion) {
        return handlers.containsKey(key(WorkflowRules.requireToken(contract), requireVersion(contractVersion)));
    }

    public WorkflowStepHandler requireHandler(String contract, int contractVersion) {
        String key = key(WorkflowRules.requireToken(contract), requireVersion(contractVersion));
        WorkflowStepHandler handler = handlers.get(key);
        if (handler == null) {
            throw new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_STEP_UNREGISTERED);
        }
        return handler;
    }

    public int size() {
        return handlers.size();
    }

    private static String key(String contract, int contractVersion) {
        return contract + "@" + contractVersion;
    }

    private static int requireVersion(int contractVersion) {
        if (contractVersion < 1) {
            throw WorkflowRules.invalid();
        }
        return contractVersion;
    }
}
