package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.CanvasGenerationService;
import com.nxin.framework.service.ai.AiAssistantService;
import com.nxin.framework.service.ai.orchestration.FlowPlanConfigTask;
import com.nxin.framework.service.ai.orchestration.FlowPlanConfigTaskService;
import com.nxin.framework.service.ai.orchestration.FlowRepairAction;
import com.nxin.framework.service.ai.orchestration.FlowRepairLoop;
import com.nxin.framework.service.ai.orchestration.FlowRepairPlan;
import com.nxin.framework.service.ai.orchestration.FlowValidationIssue;
import com.nxin.framework.service.ai.orchestration.FlowValidationReport;
import com.nxin.framework.service.ai.orchestration.FlowValidationService;
import com.nxin.framework.service.ai.orchestration.ResourceBindingState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FlowApplyCanvasTool extends FlowToolSupport {
    @Autowired(required = false)
    private CanvasGenerationService canvasGenerationService;
    @Autowired(required = false)
    private FlowPlanConfigTaskService flowPlanConfigTaskService;
    @Autowired(required = false)
    private FlowValidationService flowValidationService;
    @Autowired(required = false)
    private FlowRepairLoop flowRepairLoop;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "flow.apply_canvas",
                """
                将已确认的流程草图转换为 mxGraph 画布 XML，输出 canvas_xml 事件。

                参数：
                - flowPlan：必填。完整流程草图对象，通常来自上一轮 flow.create_draft 或 orchestrationContext.flowPlan，包含 components 和 edges。不要自行编造。

                边界：只生成可应用画布 XML；不直接保存脚本版本、不执行任务。缺少 flowPlan 时返回缺参说明，不生成空画布。
                """,
                Map.of("flowPlan", "必填。流程草图对象，通常来自上一轮 flow.create_draft 或 orchestrationContext.flowPlan，包含 components 和 edges。"),
                AiToolMetadata.of("FLOW", "flow", "APPLY_CANVAS", List.of("GLOBAL_FLOW"), List.of("canvas_xml"), false, false, 85, List.of("已有 flow_plan 且用户确认生成画布时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return shellScope(context) && canvasGenerationService != null;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        Map<String, Object> flowPlan = mapValue(firstPresent(
                call.arguments().get("flowPlan"),
                call.arguments().get("flow_plan"),
                context.request().getOrchestrationContext() == null ? null : context.request().getOrchestrationContext().get("flowPlan")
        ));
        if (flowPlan.isEmpty()) {
            return AiToolResult.text("缺少流程草图 flowPlan，无法生成画布。");
        }
        if (canvasGenerationService == null) {
            return AiToolResult.text("AI 画布生成服务不可用，暂时无法生成画布。");
        }
        AiAssistantService.AiResponse response = canvasGenerationService.generate(context.session(), context.request(), flowPlan);
        if (response == null || response.commandType() == null || response.commandType().isBlank()) {
            return fromResponse(response);
        }
        return AiToolResult.command(
                response.text(),
                response.commandType(),
                commandPayload(response, flowPlan, context),
                response.canvasXml(),
                response.promptVersions()
        );
    }

    private Map<String, Object> commandPayload(AiAssistantService.AiResponse response,
                                               Map<String, Object> flowPlan,
                                               AiToolContext context) {
        Map<String, Object> payload = new LinkedHashMap<>(response.commandPayload() == null ? Map.of() : response.commandPayload());
        List<FlowPlanConfigTask> configTasks = List.of();
        if (flowPlanConfigTaskService != null) {
            Map<String, Object> semanticState = context == null ? Map.of() : context.semanticState();
            configTasks = flowPlanConfigTaskService.derive(flowPlan, semanticState);
            payload.put("configTasks", configTasks.stream()
                    .map(this::taskPayload)
                    .toList());
            appendValidationPayload(payload, configTasks);
        }
        appendCanvasGenerationReport(payload, response, configTasks);
        return payload;
    }

    private void appendCanvasGenerationReport(Map<String, Object> payload,
                                              AiAssistantService.AiResponse response,
                                              List<FlowPlanConfigTask> configTasks) {
        List<Map<String, Object>> issues = new java.util.ArrayList<>();
        Object rawErrors = payload.get("generationErrors");
        if (rawErrors instanceof Iterable<?> errors) {
            for (Object rawError : errors) {
                Map<String, Object> error = mapValue(rawError);
                if (error.isEmpty()) {
                    continue;
                }
                issues.add(canvasGenerationIssue(error, configTasks));
            }
        }
        if (issues.isEmpty()
                && "canvas_xml".equals(response.commandType())
                && (response.canvasXml() == null || response.canvasXml().isBlank())) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("message", "canvas_xml command returned blank canvasXml.");
            if (configTasks != null && configTasks.size() == 1) {
                fallback.put("nodeId", configTasks.get(0).nodeId());
            }
            issues.add(canvasGenerationIssue(fallback, configTasks));
        }
        if (issues.isEmpty()) {
            payload.put("canvasGenerationReport", Map.of(
                    "success", true,
                    "issues", List.of()
            ));
            return;
        }
        payload.put("canvasGenerationReport", Map.of(
                "success", false,
                "issues", issues
        ));
    }

    private Map<String, Object> canvasGenerationIssue(Map<String, Object> error,
                                                      List<FlowPlanConfigTask> configTasks) {
        String nodeId = nullSafe(firstPresent(error.get("nodeId"), error.get("stepId")));
        FlowPlanConfigTask task = configTasks == null ? null : configTasks.stream()
                .filter(item -> item.nodeId().equals(nodeId))
                .findFirst()
                .orElse(null);
        Map<String, Object> issue = new LinkedHashMap<>();
        issue.put("code", "canvas_generation_invalid");
        issue.put("severity", "error");
        issue.put("nodeId", nodeId);
        issue.put("componentType", task == null ? nullSafe(error.get("componentType")) : task.componentType());
        issue.put("message", firstText(error.get("message"), error.get("reason"), "画布/Kettle 生成结果无效。"));
        issue.put("details", error);
        return issue;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = nullSafe(value);
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private void appendValidationPayload(Map<String, Object> payload, List<FlowPlanConfigTask> configTasks) {
        if (flowValidationService == null || configTasks == null) {
            return;
        }
        FlowValidationReport report = flowValidationService.validate(configTasks, List.of());
        payload.put("flowValidationReport", validationPayload(report));
        if (flowRepairLoop != null) {
            payload.put("flowRepairPlan", repairPlanPayload(flowRepairLoop.plan(report)));
        }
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
        payload.put("bindingState", bindingPayload(task.bindingState()));
        payload.put("metadataState", metadataPayload(task));
        Map<String, Object> lineageState = mapValue(task.component().get("lineageState"));
        if (!lineageState.isEmpty()) {
            payload.put("lineageState", lineageState);
        }
        Map<String, Object> confirmedPatch = mapValue(task.component().get("confirmedNodeFormPatch"));
        if (!confirmedPatch.isEmpty()) {
            payload.put("confirmedNodeFormPatch", confirmedPatch);
        }
        return payload;
    }

    private Map<String, Object> metadataPayload(FlowPlanConfigTask task) {
        Map<String, Object> plan = mapValue(firstPresent(
                task.component().get("nodeConfigPlan"),
                task.component().get("node_config_plan"),
                task.component().get("configPlan"),
                task.component().get("config_plan")
        ));
        Map<String, Object> metadataState = mapValue(task.component().get("metadataState"));
        Map<String, Object> schema = mapValue(firstPresent(
                plan.get("semanticIrSchema"),
                plan.get("semantic_ir_schema"),
                plan.get("irSchema"),
                plan.get("ir_schema")
        ));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("hasNodeConfigPlan", !plan.isEmpty());
        payload.put("hasSemanticIrSchema", !schema.isEmpty());
        payload.put("missingMetadata", missingMetadata(plan, schema));
        if (!metadataState.isEmpty()) {
            payload.putAll(metadataState);
        }
        return payload;
    }

    private List<String> missingMetadata(Map<String, Object> plan, Map<String, Object> schema) {
        if (plan.isEmpty()) {
            return List.of("formSchema.x-ai.nodeConfigPlan");
        }
        if (schema.isEmpty()) {
            return List.of("formSchema.x-ai.nodeConfigPlan.semanticIrSchema");
        }
        return List.of();
    }

    private Map<String, Object> bindingPayload(ResourceBindingState bindingState) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("requiredResources", bindingState.requiredResources());
        payload.put("boundResources", bindingState.boundResources());
        payload.put("missingResources", bindingState.missingResources());
        payload.put("ambiguities", bindingState.ambiguities());
        payload.put("candidateResources", bindingState.candidateResources());
        payload.put("status", bindingState.status());
        payload.put("complete", bindingState.complete());
        return payload;
    }

    private Map<String, Object> validationPayload(FlowValidationReport report) {
        if (report == null) {
            return Map.of();
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", report.success());
        payload.put("taskCount", report.taskCount());
        payload.put("configuredCount", report.configuredCount());
        payload.put("issues", report.issues().stream()
                .map(this::issuePayload)
                .toList());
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
        payload.put("actions", plan.actions().stream()
                .map(this::repairActionPayload)
                .toList());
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

}
