package com.nxin.framework.service.ai.orchestration;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class FlowRepairLoop {

    private static final Set<String> BLOCKING_ACTIONS = Set.of(
            "confirm_resource",
            "resolve_resource_ambiguity",
            "clarify_node_config",
            "confirm_node_form_patch",
            "apply_confirmed_node_form_patch",
            "complete_component_metadata",
            "manual_review"
    );

    public FlowRepairPlan plan(FlowValidationReport report) {
        if (report == null || report.success() || report.issues().isEmpty()) {
            return new FlowRepairPlan(false, "流程校验通过，无需修复。", List.of());
        }
        List<FlowRepairAction> actions = new ArrayList<>();
        for (FlowValidationIssue issue : report.issues()) {
            if (!"error".equalsIgnoreCase(issue.severity())) {
                continue;
            }
            actions.add(toAction(issue));
        }
        boolean blocked = actions.stream().anyMatch(action -> BLOCKING_ACTIONS.contains(action.actionType()));
        return new FlowRepairPlan(blocked, summary(actions, blocked), actions);
    }

    private FlowRepairAction toAction(FlowValidationIssue issue) {
        String actionType = switch (issue.code()) {
            case "missing_resource" -> "confirm_resource";
            case "resource_ambiguity" -> "resolve_resource_ambiguity";
            case "needs_clarification" -> "clarify_node_config";
            case "node_form_patch_confirmation_required" -> "confirm_node_form_patch";
            case "node_form_patch_pending_apply" -> "apply_confirmed_node_form_patch";
            case "execution_failed" -> "retry_node_config";
            case "node_not_configured" -> "run_node_config";
            case "node_config_unplanned" -> "complete_component_metadata";
            case "node_semantic_ir_invalid" -> "complete_component_metadata";
            default -> "manual_review";
        };
        return new FlowRepairAction(
                issue.nodeId(),
                issue.componentType(),
                actionType,
                issue.message(),
                payload(issue)
        );
    }

    private Map<String, Object> payload(FlowValidationIssue issue) {
        Map<String, Object> payload = new LinkedHashMap<>(issue.details());
        payload.put("issueCode", issue.code());
        payload.put("severity", issue.severity());
        if ("node_config_unplanned".equals(issue.code())) {
            payload.putIfAbsent("metadataPath", "formSchema.x-ai.nodeConfigPlan");
            payload.putIfAbsent("suggestedOperation", "补充组件 metadata 中的节点配置计划，而不是在 Java 中按组件类型硬编码。");
        }
        if ("node_semantic_ir_invalid".equals(issue.code())) {
            payload.putIfAbsent("metadataPath", "formSchema.x-ai.nodeConfigPlan.semanticIrSchema");
            payload.putIfAbsent("suggestedOperation", "修正组件 metadata 中的 semanticIrSchema 或 nodeConfigPlan，使其与标准 Node Semantic IR payload/target 对齐。");
        }
        return payload;
    }

    private String summary(List<FlowRepairAction> actions, boolean blocked) {
        if (actions.isEmpty()) {
            return "流程存在非阻断提示，无需修复动作。";
        }
        if (blocked) {
            return "流程存在需要用户确认或人工处理的问题。";
        }
        return "流程存在可自动重试或继续执行的节点配置动作。";
    }
}
