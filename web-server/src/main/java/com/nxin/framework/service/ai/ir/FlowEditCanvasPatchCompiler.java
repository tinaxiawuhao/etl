package com.nxin.framework.service.ai.ir;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FlowEditCanvasPatchCompiler {
    private final AiIrValidator validator = new AiIrValidator();

    public Map<String, Object> compile(FlowEditIntent intent) {
        AiIrValidationResult validation = validator.validate(intent);
        if (!validation.valid()) {
            throw new IllegalArgumentException(String.join("；", validation.errors()));
        }
        return switch (intent.editType()) {
            case "replace_node" -> canvasPatch(intent, List.of(replaceNodePatch(intent)));
            case "insert_node_between" -> canvasPatch(intent, List.of(insertNodeBetweenPatch(intent)));
            case "delete_node" -> canvasPatch(intent, List.of(deleteNodePatch(intent)));
            case "add_edge" -> canvasPatch(intent, List.of(addEdgePatch(intent)));
            case "remove_edge" -> canvasPatch(intent, List.of(removeEdgePatch(intent)));
            case "rewire_edge" -> canvasPatch(intent, List.of(rewireEdgePatch(intent)));
            case "parallelize_segment" -> canvasPatch(intent, parallelizeSegmentPatches(intent));
            case "merge_branches" -> canvasPatch(intent, mergeBranchesPatches(intent));
            default -> throw new IllegalArgumentException("暂不支持编译 flow edit type: " + intent.editType());
        };
    }

    private Map<String, Object> canvasPatch(FlowEditIntent intent, List<Map<String, Object>> patches) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "canvas_patch");
        payload.put("reason", intent.reason().isBlank() ? "已根据流程编辑意图生成画布补丁。" : intent.reason());
        payload.put("patches", patches);
        return payload;
    }

    private Map<String, Object> replaceNodePatch(FlowEditIntent intent) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "replace_node");
        patch.put("nodeId", intent.target().get("nodeId"));
        patch.put("componentType", intent.replacement().get("componentType"));
        String title = firstText(intent.replacement().get("title"), intent.target().get("nodeTitle"), intent.replacement().get("componentType"));
        if (!title.isBlank()) {
            patch.put("title", title);
        }
        patch.put("form", replacementForm(intent, title));
        if (!intent.preserve().isEmpty()) {
            patch.put("preserve", intent.preserve());
        }
        if (!intent.semanticIntents().isEmpty()) {
            patch.put("semanticIntents", intent.semanticIntents());
        }
        return patch;
    }

    private Map<String, Object> insertNodeBetweenPatch(FlowEditIntent intent) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "insert_node_between");
        patch.put("sourceNodeId", intent.target().get("sourceNodeId"));
        patch.put("targetNodeId", intent.target().get("targetNodeId"));
        patch.put("nodeId", firstText(intent.replacement().get("nodeId"), "ai_inserted_1"));
        patch.put("componentType", intent.replacement().get("componentType"));
        String title = firstText(intent.replacement().get("title"), intent.replacement().get("componentType"));
        if (!title.isBlank()) {
            patch.put("title", title);
        }
        patch.put("form", replacementForm(intent, title));
        return patch;
    }

    private Map<String, Object> rewireEdgePatch(FlowEditIntent intent) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "rewire_edge");
        patch.put("edgeId", intent.target().get("edgeId"));
        patch.put("sourceNodeId", intent.target().get("sourceNodeId"));
        patch.put("targetNodeId", intent.target().get("targetNodeId"));
        return patch;
    }

    private Map<String, Object> deleteNodePatch(FlowEditIntent intent) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "delete_node");
        patch.put("nodeId", intent.target().get("nodeId"));
        copyIfPresent(intent.preserve(), patch, "reconnect");
        copyIfPresent(intent.preserve(), patch, "strategy");
        return patch;
    }

    private Map<String, Object> addEdgePatch(FlowEditIntent intent) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "add_edge");
        patch.put("edgeId", intent.target().get("edgeId"));
        patch.put("sourceNodeId", intent.target().get("sourceNodeId"));
        patch.put("targetNodeId", intent.target().get("targetNodeId"));
        return patch;
    }

    private Map<String, Object> removeEdgePatch(FlowEditIntent intent) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "remove_edge");
        patch.put("edgeId", intent.target().get("edgeId"));
        return patch;
    }

    private List<Map<String, Object>> parallelizeSegmentPatches(FlowEditIntent intent) {
        String fromNodeId = firstText(intent.target().get("fromNodeId"));
        String toNodeId = firstText(intent.target().get("toNodeId"));
        String splitNodeId = firstText(intent.target().get("splitNodeId"), "ai_split_1");
        String mergeNodeId = firstText(intent.target().get("mergeNodeId"), "ai_merge_1");
        String splitComponentType = firstText(intent.target().get("splitComponentType"));
        String mergeComponentType = firstText(intent.target().get("mergeComponentType"));
        if (splitComponentType.isBlank()) {
            throw new IllegalArgumentException("parallelize_segment 缺少 target.splitComponentType，需由调用方声明分流节点组件类型");
        }
        if (mergeComponentType.isBlank()) {
            throw new IllegalArgumentException("parallelize_segment 缺少 target.mergeComponentType，需由调用方声明汇合节点组件类型");
        }
        List<Map<String, Object>> patches = new java.util.ArrayList<>();
        String oldEdgeId = firstText(intent.target().get("oldEdgeId"));
        if (!oldEdgeId.isBlank()) {
            patches.add(edgeRemovalPatch(oldEdgeId));
        }
        patches.add(addNodePatch(splitNodeId, splitComponentType, "并行分流"));
        patches.add(addNodePatch(mergeNodeId, mergeComponentType, "并行汇合"));
        patches.add(edgePatch(fromNodeId, splitNodeId));
        for (Map<String, Object> branch : intent.branches()) {
            String branchNodeId = firstText(branch.get("nodeId"));
            if (!branchNodeId.isBlank()) {
                patches.add(edgePatch(splitNodeId, branchNodeId));
            }
        }
        for (Map<String, Object> branch : intent.branches()) {
            String branchNodeId = firstText(branch.get("nodeId"));
            if (!branchNodeId.isBlank()) {
                patches.add(edgePatch(branchNodeId, mergeNodeId));
            }
        }
        patches.add(edgePatch(mergeNodeId, toNodeId));
        return patches;
    }

    private List<Map<String, Object>> mergeBranchesPatches(FlowEditIntent intent) {
        List<String> branchTargetNodeIds = stringList(intent.target().get("branchTargetNodeIds"));
        if (branchTargetNodeIds.isEmpty()) {
            throw new IllegalArgumentException("merge_branches 缺少 target.branchTargetNodeIds");
        }
        String branchNodeId = firstText(intent.target().get("branchNodeId"));
        String mergeNodeId = firstText(intent.target().get("mergeNodeId"), intent.merge().get("mergeNodeId"), "ai_merge_" + branchNodeId);
        String componentType = firstText(intent.merge().get("componentType"));
        if (componentType.isBlank()) {
            throw new IllegalArgumentException("merge_branches 缺少 merge.componentType，需由调用方声明汇合节点组件类型");
        }
        String title = firstText(intent.merge().get("title"), "分支汇合");

        List<Map<String, Object>> patches = new java.util.ArrayList<>();
        patches.add(addNodePatch(mergeNodeId, componentType, title));
        for (String branchTargetNodeId : branchTargetNodeIds) {
            patches.add(edgePatch(branchTargetNodeId, mergeNodeId));
        }
        return patches;
    }

    private Map<String, Object> addNodePatch(String nodeId, String componentType, String title) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "add_node");
        patch.put("nodeId", nodeId);
        patch.put("componentType", componentType);
        patch.put("title", title);
        patch.put("form", Map.of("name", title));
        return patch;
    }

    private Map<String, Object> edgeRemovalPatch(String edgeId) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "remove_edge");
        patch.put("edgeId", edgeId);
        return patch;
    }

    private Map<String, Object> edgePatch(String sourceNodeId, String targetNodeId) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("op", "add_edge");
        patch.put("edgeId", edgeId(sourceNodeId, targetNodeId));
        patch.put("sourceNodeId", sourceNodeId);
        patch.put("targetNodeId", targetNodeId);
        return patch;
    }

    private String edgeId(String sourceNodeId, String targetNodeId) {
        return "edge-" + sourceNodeId + "-" + targetNodeId;
    }

    private void copyIfPresent(Map<String, Object> source, Map<String, Object> target, String key) {
        if (source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> replacementForm(FlowEditIntent intent, String title) {
        Map<String, Object> form = new LinkedHashMap<>();
        Object rawForm = intent.replacement().get("form");
        if (rawForm instanceof Map<?, ?> map) {
            form.putAll((Map<String, Object>) map);
        }
        if (!title.isBlank()) {
            form.putIfAbsent("name", title);
        }
        return form;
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

    private List<String> stringList(Object raw) {
        if (!(raw instanceof Iterable<?> items)) {
            String text = firstText(raw);
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> result = new java.util.ArrayList<>();
        for (Object item : items) {
            String text = firstText(item);
            if (!text.isBlank() && !result.contains(text)) {
                result.add(text);
            }
        }
        return result;
    }
}
