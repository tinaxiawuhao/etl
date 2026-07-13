package com.nxin.framework.service.ai.ir;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record FlowEditIntent(
        String editType,
        Map<String, Object> target,
        Map<String, Object> replacement,
        Map<String, Object> preserve,
        List<Map<String, Object>> branches,
        Map<String, Object> merge,
        List<NodeSemanticIntent> semanticIntents,
        double confidence,
        String reason,
        List<String> missing
) {
    public FlowEditIntent {
        editType = normalize(editType);
        target = immutableMap(target);
        replacement = immutableMap(replacement);
        preserve = immutableMap(preserve);
        branches = immutableListOfMaps(branches);
        merge = immutableMap(merge);
        semanticIntents = semanticIntents == null ? List.of() : List.copyOf(semanticIntents);
        confidence = clampConfidence(confidence);
        reason = reason == null ? "" : reason.trim();
        missing = missing == null ? List.of() : List.copyOf(missing);
    }

    public boolean requiresCanvasPatch() {
        return switch (editType) {
            case "replace_node", "insert_node_between", "delete_node", "add_edge", "remove_edge",
                    "rewire_edge", "replace_subgraph",
                    "parallelize_segment", "serialize_segment", "add_branch", "merge_branches" -> true;
            default -> false;
        };
    }

    public boolean needsClarification() {
        return !missing.isEmpty() || editType.isBlank();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static Map<String, Object> immutableMap(Map<String, Object> value) {
        return value == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(value));
    }

    private static List<Map<String, Object>> immutableListOfMaps(List<Map<String, Object>> value) {
        if (value == null) {
            return List.of();
        }
        return value.stream()
                .map(item -> Map.copyOf(new LinkedHashMap<>(item)))
                .toList();
    }

    private static double clampConfidence(double value) {
        if (Double.isNaN(value) || value < 0) {
            return 0.0;
        }
        return Math.min(value, 1.0);
    }
}
