package com.authoritypro.platform.runtime.application;

import java.util.List;

public record WorkflowSimulationResult(
        String workflowKey,
        int definitionVersion,
        List<WorkflowSimulatedStep> steps,
        int approvalGateCount,
        int compensationCount,
        boolean handlerCoverageComplete) {
    public WorkflowSimulationResult {
        if (workflowKey == null
                || definitionVersion < 1
                || steps == null
                || approvalGateCount < 0
                || compensationCount < 0) {
            throw new IllegalArgumentException("WORKFLOW_SIMULATION_INVALID");
        }
        steps = List.copyOf(steps);
    }
}
