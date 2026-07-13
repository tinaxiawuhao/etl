package com.nxin.framework.service.ai.orchestration;

import java.util.List;
import java.util.Map;

public record FlowRepairRunResult(
        FlowRepairPlan plan,
        List<FlowRepairExecutionResult> executionResults,
        Map<String, Object> semanticState,
        List<FlowPlanConfigTask> updatedTasks,
        FlowValidationReport postRepairReport,
        FlowRepairPlan postRepairPlan,
        List<FlowRepairExecutionResult> postExecutionResults,
        FlowValidationReport finalReport,
        List<NodeFormPatchBundle> nodeFormPatches
) {
    public FlowRepairRunResult(FlowRepairPlan plan,
                               List<FlowRepairExecutionResult> executionResults,
                               Map<String, Object> semanticState) {
        this(plan, executionResults, semanticState, List.of(), null, null, List.of(), null, List.of());
    }

    public FlowRepairRunResult {
        plan = plan == null ? new FlowRepairPlan(false, "", List.of()) : plan;
        executionResults = executionResults == null ? List.of() : List.copyOf(executionResults);
        semanticState = semanticState == null ? Map.of() : Map.copyOf(semanticState);
        updatedTasks = updatedTasks == null ? List.of() : List.copyOf(updatedTasks);
        postRepairPlan = postRepairPlan == null ? new FlowRepairPlan(false, "", List.of()) : postRepairPlan;
        postExecutionResults = postExecutionResults == null ? List.of() : List.copyOf(postExecutionResults);
        nodeFormPatches = nodeFormPatches == null ? List.of() : List.copyOf(nodeFormPatches);
    }
}
