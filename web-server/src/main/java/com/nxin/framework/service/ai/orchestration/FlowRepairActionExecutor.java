package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.capability.AiCapabilityRegistry;
import com.nxin.framework.service.ai.capability.AiToolContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class FlowRepairActionExecutor {
    private static final Set<String> EXECUTABLE_ACTIONS = Set.of(
            "run_node_config",
            "retry_node_config",
            "resolve_resource_ambiguity",
            "confirm_node_form_patch",
            "apply_confirmed_node_form_patch"
    );

    private final NodeConfigOrchestrator nodeConfigOrchestrator;

    public FlowRepairActionExecutor() {
        this(new NodeConfigOrchestrator());
    }

    public FlowRepairActionExecutor(NodeConfigOrchestrator nodeConfigOrchestrator) {
        this.nodeConfigOrchestrator = nodeConfigOrchestrator == null ? new NodeConfigOrchestrator() : nodeConfigOrchestrator;
    }

    public List<FlowRepairExecutionResult> execute(List<FlowRepairAction> actions,
                                                   List<FlowPlanConfigTask> tasks,
                                                   AiToolContext baseContext,
                                                   AiCapabilityRegistry capabilityRegistry) {
        if (actions == null || actions.isEmpty()) {
            return List.of();
        }
        Map<String, FlowPlanConfigTask> tasksByNode = tasksByNode(tasks);
        List<FlowRepairExecutionResult> results = new ArrayList<>();
        for (FlowRepairAction action : actions) {
            results.add(executeOne(action, tasksByNode, baseContext, capabilityRegistry));
        }
        return results;
    }

    private FlowRepairExecutionResult executeOne(FlowRepairAction action,
                                                 Map<String, FlowPlanConfigTask> tasksByNode,
                                                 AiToolContext baseContext,
                                                 AiCapabilityRegistry capabilityRegistry) {
        if (action == null) {
            return new FlowRepairExecutionResult("", "", "skipped", null, "修复动作为空。");
        }
        if (!EXECUTABLE_ACTIONS.contains(action.actionType())) {
            return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "blocked", null,
                    "该修复动作需要用户确认、补充 metadata 或人工处理。");
        }
        if ("resolve_resource_ambiguity".equals(action.actionType())) {
            return resolveResourceAmbiguity(action);
        }
        if ("confirm_node_form_patch".equals(action.actionType())) {
            return confirmNodeFormPatch(action);
        }
        if ("apply_confirmed_node_form_patch".equals(action.actionType())) {
            return applyConfirmedNodeFormPatch(action);
        }
        FlowPlanConfigTask task = tasksByNode.get(action.nodeId());
        if (task == null) {
            return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "skipped", null,
                    "未找到对应节点配置任务。");
        }
        List<NodeConfigStepResult> nodeResults = nodeConfigOrchestrator.execute(List.of(task), baseContext, capabilityRegistry);
        NodeConfigStepResult nodeResult = nodeResults.isEmpty() ? null : nodeResults.get(0);
        String status = nodeResult != null && "executed".equals(nodeResult.status()) ? "executed" : "failed";
        return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), status, nodeResult,
                nodeResult == null ? "节点配置没有返回执行结果。" : nodeResult.reason());
    }

    @SuppressWarnings("unchecked")
    private FlowRepairExecutionResult resolveResourceAmbiguity(FlowRepairAction action) {
        Map<String, Object> selected = mapValue(firstPresent(
                action.payload().get("selectedRuntimeFacts"),
                action.payload().get("selected_runtime_facts"),
                action.payload().get("confirmedRuntimeFacts"),
                action.payload().get("confirmed_runtime_facts")
        ));
        if (selected.isEmpty()) {
            return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "blocked", null,
                    "候选配置事实需要用户选择后才能确认。");
        }
        Map<String, Object> rejected = mapValue(firstPresent(
                action.payload().get("rejectedRuntimeFacts"),
                action.payload().get("rejected_runtime_facts")
        ));
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("confirmed", Map.of("runtimeFacts", selected));
        if (!rejected.isEmpty()) {
            patch.put("rejected", Map.of("runtimeFacts", rejected));
        }
        return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "resolved", null, patch,
                "已生成候选配置事实确认补丁。");
    }

    private FlowRepairExecutionResult confirmNodeFormPatch(FlowRepairAction action) {
        List<Object> accepted = listValue(firstPresent(
                action.payload().get("acceptedSuggestions"),
                action.payload().get("accepted_suggestions"),
                action.payload().get("selectedSuggestions"),
                action.payload().get("selected_suggestions"),
                action.payload().get("confirmedSuggestions"),
                action.payload().get("confirmed_suggestions"),
                action.payload().get("suggestions")
        ));
        if (accepted.isEmpty()) {
            return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "blocked", null,
                    "节点表单建议需要用户确认具体建议后才能应用。");
        }
        List<Object> rejected = listValue(firstPresent(
                action.payload().get("rejectedSuggestions"),
                action.payload().get("rejected_suggestions")
        ));
        Map<String, Object> confirmedPatch = new LinkedHashMap<>();
        confirmedPatch.put("componentType", action.componentType());
        confirmedPatch.put("actionType", action.actionType());
        confirmedPatch.put("suggestions", accepted);
        copyIfPresent(confirmedPatch, action.payload(), "riskLevel");
        copyIfPresent(confirmedPatch, action.payload(), "riskReason");

        Map<String, Object> nodeSummary = new LinkedHashMap<>(confirmedPatch);
        nodeSummary.put("commitType", "node_form_patch_confirmed");

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("confirmed", Map.of("nodeFormPatches", Map.of(action.nodeId(), confirmedPatch)));
        patch.put("nodes", Map.of(action.nodeId(), nodeSummary));
        if (!rejected.isEmpty()) {
            patch.put("rejected", Map.of("nodeFormPatches", Map.of(action.nodeId(), rejected)));
        }
        return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "resolved", null, patch,
                "已确认节点表单建议。");
    }

    private FlowRepairExecutionResult applyConfirmedNodeFormPatch(FlowRepairAction action) {
        Map<String, Object> appliedPatch = mapValue(firstPresent(
                action.payload().get("appliedNodeFormPatch"),
                action.payload().get("applied_node_form_patch"),
                action.payload().get("confirmedNodeFormPatch"),
                action.payload().get("confirmed_node_form_patch")
        ));
        List<Object> suggestions = listValue(firstPresent(
                action.payload().get("appliedSuggestions"),
                action.payload().get("applied_suggestions"),
                action.payload().get("suggestions"),
                appliedPatch.get("suggestions")
        ));
        Object finalForm = firstPresent(
                action.payload().get("finalForm"),
                action.payload().get("final_form"),
                action.payload().get("savedForm"),
                action.payload().get("saved_form"),
                action.payload().get("form")
        );
        boolean applied = booleanValue(firstPresent(
                action.payload().get("applied"),
                action.payload().get("saved"),
                action.payload().get("confirmedApplied"),
                action.payload().get("confirmed_applied")
        ));
        if (!applied && suggestions.isEmpty() && appliedPatch.isEmpty() && finalForm == null) {
            return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "blocked", null,
                    "已确认的节点表单建议需要前端应用或保存后才能标记完成。");
        }

        Map<String, Object> appliedRecord = new LinkedHashMap<>();
        appliedRecord.putAll(appliedPatch);
        appliedRecord.put("componentType", action.componentType());
        appliedRecord.put("actionType", action.actionType());
        appliedRecord.put("status", "applied");
        if (!suggestions.isEmpty()) {
            appliedRecord.put("suggestions", suggestions);
        }
        if (finalForm != null) {
            appliedRecord.put("form", finalForm);
        }

        Map<String, Object> nodeSummary = new LinkedHashMap<>(appliedRecord);
        nodeSummary.put("commitType", "node_form_patch_applied");

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("applied", Map.of("nodeFormPatches", Map.of(action.nodeId(), appliedRecord)));
        patch.put("confirmed", Map.of("nodeFormPatches", Map.of(action.nodeId(), Map.of("status", "applied"))));
        patch.put("nodes", Map.of(action.nodeId(), nodeSummary));
        return new FlowRepairExecutionResult(action.nodeId(), action.actionType(), "resolved", null, patch,
                "已标记节点表单建议为已应用。");
    }

    private Map<String, FlowPlanConfigTask> tasksByNode(List<FlowPlanConfigTask> tasks) {
        Map<String, FlowPlanConfigTask> result = new LinkedHashMap<>();
        for (FlowPlanConfigTask task : tasks == null ? List.<FlowPlanConfigTask>of() : tasks) {
            if (task != null && !task.nodeId().isBlank()) {
                result.put(task.nodeId(), task);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return (Map<String, Object>) map;
    }

    private List<Object> listValue(Object value) {
        if (!(value instanceof Iterable<?> items)) {
            return List.of();
        }
        List<Object> result = new ArrayList<>();
        for (Object item : items) {
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    private void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        Object value = source.get(key);
        if (value != null && !String.valueOf(value).isBlank()) {
            target.put(key, value);
        }
    }

    private boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && "true".equalsIgnoreCase(String.valueOf(value));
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
