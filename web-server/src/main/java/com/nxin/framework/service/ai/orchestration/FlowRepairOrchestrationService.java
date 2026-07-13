package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.service.ai.capability.AiCapabilityRegistry;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.semantic.AiSemanticStateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class FlowRepairOrchestrationService {
    private final FlowRepairLoop repairLoop;
    private final FlowRepairActionExecutor actionExecutor;
    private final AiSemanticStateService semanticStateService;
    private final FlowPlanConfigTaskService configTaskService;
    private final FlowValidationService validationService;

    public FlowRepairOrchestrationService(FlowRepairLoop repairLoop,
                                          FlowRepairActionExecutor actionExecutor,
                                          AiSemanticStateService semanticStateService) {
        this(repairLoop, actionExecutor, semanticStateService, null, null);
    }

    @Autowired
    public FlowRepairOrchestrationService(FlowRepairLoop repairLoop,
                                          FlowRepairActionExecutor actionExecutor,
                                          AiSemanticStateService semanticStateService,
                                          FlowPlanConfigTaskService configTaskService,
                                          FlowValidationService validationService) {
        this.repairLoop = repairLoop == null ? new FlowRepairLoop() : repairLoop;
        this.actionExecutor = actionExecutor == null ? new FlowRepairActionExecutor() : actionExecutor;
        this.semanticStateService = semanticStateService;
        this.configTaskService = configTaskService;
        this.validationService = validationService;
    }

    public FlowRepairRunResult run(FlowValidationReport report,
                                   List<FlowPlanConfigTask> tasks,
                                   AiToolContext baseContext,
                                   AiCapabilityRegistry capabilityRegistry) {
        return run(report, Map.of(), tasks, baseContext, capabilityRegistry);
    }

    public FlowRepairRunResult run(FlowValidationReport report,
                                   Map<String, Object> flowPlan,
                                   List<FlowPlanConfigTask> tasks,
                                   AiToolContext baseContext,
                                   AiCapabilityRegistry capabilityRegistry) {
        FlowRepairPlan plan = repairLoop.plan(report);
        return run(plan, flowPlan, tasks, baseContext, capabilityRegistry);
    }

    public FlowRepairRunResult run(FlowRepairPlan plan,
                                   Map<String, Object> flowPlan,
                                   List<FlowPlanConfigTask> tasks,
                                   AiToolContext baseContext,
                                   AiCapabilityRegistry capabilityRegistry) {
        plan = plan == null ? new FlowRepairPlan(false, "", List.of()) : plan;
        List<FlowRepairExecutionResult> results = actionExecutor.execute(
                plan.actions(), tasks, baseContext, capabilityRegistry);
        Map<String, Object> semanticState = applyStatePatches(results, baseContext);
        List<FlowPlanConfigTask> updatedTasks = rederiveTasks(flowPlan, semanticState);
        FlowValidationReport postRepairReport = updatedTasks.isEmpty() || validationService == null
                ? null
                : validationService.validate(updatedTasks, List.of());
        FlowRepairPlan postRepairPlan = postRepairReport == null ? null : repairLoop.plan(postRepairReport);
        List<FlowRepairExecutionResult> postResults = executePostRepairPlan(
                postRepairPlan, updatedTasks, semanticState, baseContext, capabilityRegistry);
        FlowValidationReport finalReport = postResults.isEmpty() || validationService == null
                ? null
                : validationService.validate(updatedTasks, nodeResults(postResults));
        List<NodeFormPatchBundle> nodeFormPatches = nodeFormPatches(results, postResults);
        return new FlowRepairRunResult(plan, results, semanticState, updatedTasks, postRepairReport,
                postRepairPlan, postResults, finalReport, nodeFormPatches);
    }

    private Map<String, Object> applyStatePatches(List<FlowRepairExecutionResult> results,
                                                  AiToolContext baseContext) {
        if (semanticStateService == null || !hasStatePatch(results) || baseContext == null || baseContext.session() == null) {
            return Map.of();
        }
        AiChatSession session = baseContext.session();
        AiChatDtos.Chat request = baseContext.request();
        return semanticStateService.applyRepairResults(session, request, results);
    }

    private List<FlowPlanConfigTask> rederiveTasks(Map<String, Object> flowPlan,
                                                   Map<String, Object> semanticState) {
        if (configTaskService == null
                || flowPlan == null
                || flowPlan.isEmpty()
                || semanticState == null
                || semanticState.isEmpty()) {
            return List.of();
        }
        return configTaskService.derive(flowPlan, semanticState);
    }

    private List<FlowRepairExecutionResult> executePostRepairPlan(FlowRepairPlan plan,
                                                                  List<FlowPlanConfigTask> updatedTasks,
                                                                  Map<String, Object> semanticState,
                                                                  AiToolContext baseContext,
                                                                  AiCapabilityRegistry capabilityRegistry) {
        if (plan == null
                || plan.blocked()
                || plan.actions().isEmpty()
                || updatedTasks == null
                || updatedTasks.isEmpty()) {
            return List.of();
        }
        return actionExecutor.execute(plan.actions(), updatedTasks, contextWithSemanticState(baseContext, semanticState), capabilityRegistry);
    }

    private AiToolContext contextWithSemanticState(AiToolContext baseContext, Map<String, Object> semanticState) {
        if (baseContext == null) {
            return new AiToolContext(null, null, Map.of(), semanticState);
        }
        return new AiToolContext(baseContext.session(), baseContext.request(), baseContext.nodeContext(), semanticState);
    }

    private List<NodeConfigStepResult> nodeResults(List<FlowRepairExecutionResult> results) {
        return (results == null ? List.<FlowRepairExecutionResult>of() : results).stream()
                .map(FlowRepairExecutionResult::nodeResult)
                .filter(result -> result != null)
                .toList();
    }

    private List<NodeFormPatchBundle> nodeFormPatches(List<FlowRepairExecutionResult> firstResults,
                                                      List<FlowRepairExecutionResult> postResults) {
        List<NodeFormPatchBundle> patches = new java.util.ArrayList<>();
        collectNodeFormPatches(patches, firstResults);
        collectNodeFormPatches(patches, postResults);
        return patches;
    }

    private void collectNodeFormPatches(List<NodeFormPatchBundle> patches,
                                        List<FlowRepairExecutionResult> results) {
        for (FlowRepairExecutionResult result : results == null ? List.<FlowRepairExecutionResult>of() : results) {
            NodeConfigStepResult nodeResult = result == null ? null : result.nodeResult();
            if (nodeResult == null || !"executed".equals(nodeResult.status())) {
                continue;
            }
            Object rawSuggestions = nodeResult.resultPayload().get("suggestions");
            if (!(rawSuggestions instanceof List<?> suggestions) || suggestions.isEmpty()) {
                continue;
            }
            Map<String, Object> metadata = new java.util.LinkedHashMap<>(nodeResult.resultPayload());
            metadata.remove("suggestions");
            patches.add(new NodeFormPatchBundle(
                    nodeResult.nodeId(),
                    nodeResult.componentType(),
                    result.actionType(),
                    nodeResult.toolName(),
                    List.copyOf(suggestions),
                    firstText(nodeResult.resultPayload().get("explanation"), nodeResult.reason()),
                    booleanValue(nodeResult.resultPayload().get("requiresConfirmation")),
                    metadata
            ));
        }
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private boolean hasStatePatch(List<FlowRepairExecutionResult> results) {
        for (FlowRepairExecutionResult result : results == null ? List.<FlowRepairExecutionResult>of() : results) {
            if (result != null && !result.statePatch().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
