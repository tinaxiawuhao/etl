package com.nxin.framework.service.ai.ir;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AiIrValidator {
    private static final Set<String> FLOW_EDIT_TYPES = Set.of(
            "create_flow",
            "explain_flow",
            "optimize_flow",
            "replace_node",
            "insert_node_between",
            "delete_node",
            "add_edge",
            "remove_edge",
            "rewire_edge",
            "replace_subgraph",
            "parallelize_segment",
            "serialize_segment",
            "add_branch",
            "merge_branches"
    );

    public AiIrValidationResult validate(NodeSemanticIntent intent) {
        List<String> errors = new ArrayList<>();
        if (intent == null) {
            errors.add("node semantic intent 为空");
            return AiIrValidationResult.invalid(errors);
        }
        if (intent.intentType().isBlank()) {
            errors.add("node semantic intent 缺少 intentType");
        }
        if (intent.confidence() < 0 || intent.confidence() > 1) {
            errors.add("node semantic intent confidence 必须在 0 到 1 之间");
        }
        return errors.isEmpty() ? AiIrValidationResult.ok() : AiIrValidationResult.invalid(errors);
    }

    public AiIrValidationResult validate(FlowEditIntent intent) {
        List<String> errors = new ArrayList<>();
        if (intent == null) {
            errors.add("flow edit intent 为空");
            return AiIrValidationResult.invalid(errors);
        }
        if (intent.editType().isBlank()) {
            errors.add("flow edit intent 缺少 editType");
        } else if (!FLOW_EDIT_TYPES.contains(intent.editType())) {
            errors.add("不支持的 flow edit type: " + intent.editType());
        }
        validateRequiredShape(intent, errors);
        for (NodeSemanticIntent semanticIntent : intent.semanticIntents()) {
            AiIrValidationResult result = validate(semanticIntent);
            errors.addAll(result.errors());
        }
        return errors.isEmpty() ? AiIrValidationResult.ok() : AiIrValidationResult.invalid(errors);
    }

    private void validateRequiredShape(FlowEditIntent intent, List<String> errors) {
        switch (intent.editType()) {
            case "replace_node" -> {
                require(intent.target(), "nodeId", "replace_node 缺少 target.nodeId", errors);
                require(intent.replacement(), "componentType", "replace_node 缺少 replacement.componentType", errors);
            }
            case "insert_node_between" -> {
                require(intent.target(), "sourceNodeId", "insert_node_between 缺少 target.sourceNodeId", errors);
                require(intent.target(), "targetNodeId", "insert_node_between 缺少 target.targetNodeId", errors);
                require(intent.replacement(), "componentType", "insert_node_between 缺少 replacement.componentType", errors);
            }
            case "delete_node" -> require(intent.target(), "nodeId", "delete_node 缺少 target.nodeId", errors);
            case "add_edge" -> {
                require(intent.target(), "edgeId", "add_edge 缺少 target.edgeId", errors);
                require(intent.target(), "sourceNodeId", "add_edge 缺少 target.sourceNodeId", errors);
                require(intent.target(), "targetNodeId", "add_edge 缺少 target.targetNodeId", errors);
            }
            case "remove_edge" -> require(intent.target(), "edgeId", "remove_edge 缺少 target.edgeId", errors);
            case "rewire_edge" -> {
                require(intent.target(), "edgeId", "rewire_edge 缺少 target.edgeId", errors);
                require(intent.target(), "sourceNodeId", "rewire_edge 缺少 target.sourceNodeId", errors);
                require(intent.target(), "targetNodeId", "rewire_edge 缺少 target.targetNodeId", errors);
            }
            case "parallelize_segment" -> {
                require(intent.target(), "fromNodeId", "parallelize_segment 缺少 target.fromNodeId", errors);
                require(intent.target(), "toNodeId", "parallelize_segment 缺少 target.toNodeId", errors);
                require(intent.target(), "splitComponentType", "parallelize_segment 缺少 target.splitComponentType", errors);
                require(intent.target(), "mergeComponentType", "parallelize_segment 缺少 target.mergeComponentType", errors);
                if (intent.branches().size() < 2) {
                    errors.add("parallelize_segment 至少需要两个并行分支");
                }
            }
            case "update_node_config" -> {
                // update_node_config 已下线：全局 AI 不再通过 Flow Edit IR 修改节点表单，
                // 节点 AI 通过 form.suggest_patch 等节点级工具直接配置。
                errors.add("update_node_config 已下线，请使用节点级配置工具修改节点表单");
            }
            case "merge_branches" -> {
                require(intent.target(), "branchNodeId", "merge_branches 缺少 target.branchNodeId", errors);
                Object branchTargets = intent.target().get("branchTargetNodeIds");
                if (!(branchTargets instanceof List<?> list) || list.size() < 2) {
                    errors.add("merge_branches 至少需要两个 target.branchTargetNodeIds");
                }
                require(intent.merge(), "componentType", "merge_branches 缺少 merge.componentType", errors);
            }
            default -> {
            }
        }
    }

    private void require(Map<String, Object> map, String key, String message, List<String> errors) {
        Object value = map == null ? null : map.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            errors.add(message);
        }
    }
}
