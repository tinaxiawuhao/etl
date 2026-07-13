package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.orchestration.FlowPlanConfigTask;
import com.nxin.framework.service.ai.orchestration.FlowPlanConfigTaskService;
import com.nxin.framework.service.ai.orchestration.FlowRepairAction;
import com.nxin.framework.service.ai.orchestration.FlowRepairExecutionResult;
import com.nxin.framework.service.ai.orchestration.FlowRepairLoop;
import com.nxin.framework.service.ai.orchestration.FlowRepairOrchestrationService;
import com.nxin.framework.service.ai.orchestration.FlowRepairPlan;
import com.nxin.framework.service.ai.orchestration.FlowRepairRunResult;
import com.nxin.framework.service.ai.orchestration.FlowValidationIssue;
import com.nxin.framework.service.ai.orchestration.FlowValidationReport;
import com.nxin.framework.service.ai.orchestration.FlowValidationService;
import com.nxin.framework.service.ai.orchestration.NodeFormPatchBundle;
import com.nxin.framework.service.ai.orchestration.NodeConfigStepResult;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FlowRunRepairTool extends FlowToolSupport {
    @Autowired(required = false)
    private FlowPlanConfigTaskService flowPlanConfigTaskService;
    @Autowired(required = false)
    private FlowValidationService flowValidationService;
    @Autowired(required = false)
    private FlowRepairLoop flowRepairLoop;
    @Autowired(required = false)
    private FlowRepairOrchestrationService flowRepairOrchestrationService;
    @Autowired(required = false)
    private ObjectProvider<AiCapabilityRegistry> capabilityRegistryProvider;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "flow.run_repair",
                """
                【能力】
                执行流程配置阶段的修复动作，并返回修复后的语义状态、配置任务、校验报告和下一步动作。

                【适用场景】
                - 前端已经拿到 flowRepairPlan，用户确认了其中某个动作。
                - 用户已经从候选项中做出选择，需要把确认结果写回语义状态。
                - 应用流程草图后，需要继续推进非阻塞的节点配置动作。

                【参数】
                - flowPlan：流程草图对象，用于重新派生 configTasks。
                - repairPlan 或 repairActions：要执行的修复动作。动作 payload 可以携带用户确认后的结构化事实。

                【边界】
                本工具不重新理解自然语言，不猜测资源事实，不直接修改画布 XML；只执行已结构化的修复动作。
                """,
                Map.of(
                        "flowPlan", "流程草图对象，用于重新派生节点配置任务。",
                        "repairPlan", "可选。完整修复计划。",
                        "repairActions", "可选。修复动作数组；若传入，将按这些动作执行。"
                ),
                AiToolMetadata.of("FLOW", "flow", "RUN_REPAIR", List.of("GLOBAL_FLOW"), List.of("flow_repair_result"), false, false, 82, List.of("执行已确认的流程修复动作。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return shellScope(context)
                && flowPlanConfigTaskService != null
                && flowValidationService != null
                && flowRepairLoop != null
                && flowRepairOrchestrationService != null;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        Map<String, Object> flowPlan = mapValue(firstPresent(
                call.arguments().get("flowPlan"),
                call.arguments().get("flow_plan"),
                context.request().getOrchestrationContext() == null ? null : context.request().getOrchestrationContext().get("flowPlan")
        ));
        if (flowPlan.isEmpty()) {
            return AiToolResult.text("缺少流程草图 flowPlan，无法执行流程修复。");
        }
        Map<String, Object> semanticState = context == null ? Map.of() : context.semanticState();
        List<FlowPlanConfigTask> tasks = flowPlanConfigTaskService.derive(flowPlan, semanticState);
        FlowRepairPlan plan = repairPlan(call.arguments(), tasks);
        FlowRepairRunResult result = flowRepairOrchestrationService.run(
                plan,
                flowPlan,
                tasks,
                context,
                capabilityRegistryProvider == null ? null : capabilityRegistryProvider.getIfAvailable()
        );
        return AiToolResult.command(
                "已执行流程修复动作。",
                "flow_repair_result",
                runPayload(result),
                null,
                null
        );
    }

    private FlowRepairPlan repairPlan(Map<String, Object> arguments, List<FlowPlanConfigTask> tasks) {
        Map<String, Object> rawPlan = mapValue(firstPresent(arguments.get("repairPlan"), arguments.get("repair_plan")));
        List<FlowRepairAction> actions = repairActions(firstPresent(
                arguments.get("repairActions"),
                arguments.get("repair_actions"),
                rawPlan.get("actions")
        ));
        if (!actions.isEmpty()) {
            String summary = text(firstPresent(rawPlan.get("summary"), arguments.get("summary")));
            boolean blocked = booleanValue(rawPlan.get("blocked"));
            return new FlowRepairPlan(blocked, summary, actions);
        }
        FlowValidationReport report = flowValidationService.validate(tasks, List.of());
        return flowRepairLoop.plan(report);
    }

    private List<FlowRepairAction> repairActions(Object rawActions) {
        if (!(rawActions instanceof Iterable<?> items)) {
            return List.of();
        }
        List<FlowRepairAction> result = new ArrayList<>();
        for (Object raw : items) {
            Map<String, Object> item = mapValue(raw);
            if (item.isEmpty()) {
                continue;
            }
            result.add(new FlowRepairAction(
                    text(item.get("nodeId")),
                    text(item.get("componentType")),
                    text(firstPresent(item.get("actionType"), item.get("type"))),
                    text(item.get("reason")),
                    mapValue(item.get("payload"))
            ));
        }
        return result;
    }

    private Map<String, Object> runPayload(FlowRepairRunResult result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("plan", repairPlanPayload(result.plan()));
        payload.put("executionResults", result.executionResults().stream().map(this::executionPayload).toList());
        payload.put("semanticState", result.semanticState());
        payload.put("updatedTasks", result.updatedTasks().stream().map(this::taskPayload).toList());
        payload.put("postRepairReport", validationPayload(result.postRepairReport()));
        payload.put("postRepairPlan", repairPlanPayload(result.postRepairPlan()));
        payload.put("postExecutionResults", result.postExecutionResults().stream().map(this::executionPayload).toList());
        payload.put("finalReport", validationPayload(result.finalReport()));
        payload.put("nodeFormPatches", result.nodeFormPatches().stream().map(this::nodeFormPatchPayload).toList());
        return payload;
    }

    private Map<String, Object> nodeFormPatchPayload(NodeFormPatchBundle bundle) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nodeId", bundle.nodeId());
        payload.put("componentType", bundle.componentType());
        payload.put("actionType", bundle.actionType());
        payload.put("toolName", bundle.toolName());
        payload.put("suggestions", bundle.suggestions());
        payload.put("explanation", bundle.explanation());
        payload.put("requiresConfirmation", bundle.requiresConfirmation());
        payload.put("metadata", bundle.metadata());
        return payload;
    }

    private Map<String, Object> executionPayload(FlowRepairExecutionResult result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nodeId", result.nodeId());
        payload.put("actionType", result.actionType());
        payload.put("status", result.status());
        payload.put("nodeResult", nodeResultPayload(result.nodeResult()));
        payload.put("statePatch", result.statePatch());
        payload.put("reason", result.reason());
        return payload;
    }

    private Map<String, Object> nodeResultPayload(NodeConfigStepResult result) {
        if (result == null) {
            return Map.of();
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nodeId", result.nodeId());
        payload.put("componentType", result.componentType());
        payload.put("status", result.status());
        payload.put("missingResources", result.missingResources());
        payload.put("toolName", result.toolName());
        payload.put("toolArguments", result.arguments());
        payload.put("resultPayload", result.resultPayload());
        payload.put("reason", result.reason());
        return payload;
    }

    private Map<String, Object> taskPayload(FlowPlanConfigTask task) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nodeId", task.nodeId());
        payload.put("componentType", task.componentType());
        payload.put("nodeName", task.nodeName());
        payload.put("stepId", task.stepId());
        payload.put("stepTitle", task.stepTitle());
        payload.put("purpose", task.purpose());
        payload.put("upstreamNodeIds", task.upstreamNodeIds());
        payload.put("downstreamNodeIds", task.downstreamNodeIds());
        payload.put("bindingState", Map.of(
                "requiredResources", task.bindingState().requiredResources(),
                "boundResources", task.bindingState().boundResources(),
                "missingResources", task.bindingState().missingResources(),
                "ambiguities", task.bindingState().ambiguities(),
                "candidateResources", task.bindingState().candidateResources(),
                "status", task.bindingState().status(),
                "complete", task.bindingState().complete()
        ));
        Map<String, Object> confirmedPatch = mapValue(task.component().get("confirmedNodeFormPatch"));
        if (!confirmedPatch.isEmpty()) {
            payload.put("confirmedNodeFormPatch", confirmedPatch);
        }
        Map<String, Object> metadataState = metadataPayload(task);
        if (!metadataState.isEmpty()) {
            payload.put("metadataState", metadataState);
        }
        Map<String, Object> lineageState = mapValue(task.component().get("lineageState"));
        if (!lineageState.isEmpty()) {
            payload.put("lineageState", lineageState);
        }
        return payload;
    }

    private Map<String, Object> metadataPayload(FlowPlanConfigTask task) {
        Map<String, Object> metadataState = mapValue(task.component().get("metadataState"));
        return metadataState.isEmpty() ? Map.of() : metadataState;
    }

    private Map<String, Object> validationPayload(FlowValidationReport report) {
        if (report == null) {
            return Map.of();
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", report.success());
        payload.put("taskCount", report.taskCount());
        payload.put("configuredCount", report.configuredCount());
        payload.put("issues", report.issues().stream().map(this::issuePayload).toList());
        return payload;
    }

    private Map<String, Object> issuePayload(FlowValidationIssue issue) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nodeId", issue.nodeId());
        payload.put("componentType", issue.componentType());
        payload.put("code", issue.code());
        payload.put("severity", issue.severity());
        payload.put("message", issue.message());
        payload.put("details", issue.details());
        return payload;
    }

    private Map<String, Object> repairPlanPayload(FlowRepairPlan plan) {
        if (plan == null) {
            return Map.of();
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("blocked", plan.blocked());
        payload.put("summary", plan.summary());
        payload.put("actions", plan.actions().stream().map(this::repairActionPayload).toList());
        return payload;
    }

    private Map<String, Object> repairActionPayload(FlowRepairAction action) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nodeId", action.nodeId());
        payload.put("componentType", action.componentType());
        payload.put("actionType", action.actionType());
        payload.put("reason", action.reason());
        payload.put("payload", action.payload());
        return payload;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
