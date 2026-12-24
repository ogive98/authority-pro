package com.authoritypro.platform.runtime.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public record WorkflowDefinition(String workflowKey, int definitionVersion, List<WorkflowStepDefinition> steps) {
    public WorkflowDefinition {
        workflowKey = WorkflowRules.requireToken(workflowKey);
        if (definitionVersion < 1 || steps == null || steps.isEmpty() || steps.size() > 64) {
            throw WorkflowRules.invalid();
        }
        List<WorkflowStepDefinition> copy = new ArrayList<>(steps.size());
        Set<String> keys = new HashSet<>();
        int expectedOrder = 1;
        for (WorkflowStepDefinition step : steps) {
            if (step == null || step.stepOrder() != expectedOrder || !keys.add(step.stepKey())) {
                throw WorkflowRules.invalid();
            }
            copy.add(step);
            expectedOrder++;
        }
        steps = List.copyOf(copy);
    }

    public Optional<WorkflowStepDefinition> step(int stepOrder) {
        if (stepOrder < 1 || stepOrder > steps.size()) {
            return Optional.empty();
        }
        return Optional.of(steps.get(stepOrder - 1));
    }

    public WorkflowStepDefinition requireStep(int stepOrder) {
        return step(stepOrder)
                .orElseThrow(() -> new WorkflowRejectedException(WorkflowErrorCode.WORKFLOW_HISTORY_CORRUPT));
    }
}
