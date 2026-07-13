package com.nxin.framework.service.ai.ir;

import com.nxin.framework.service.ai.orchestration.FlowPlanConfigTask;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class NodeSemanticIrCompiler {
    public NodeSemanticIntent compile(FlowPlanConfigTask task, Map<String, Object> nodeConfigPlan) {
        Map<String, Object> plan = mapValue(nodeConfigPlan);
        Map<String, Object> semantic = mapValue(firstPresent(
                plan.get("semanticIntent"),
                plan.get("semantic_intent"),
                plan.get("nodeSemanticIntent"),
                plan.get("node_semantic_intent")
        ));
        Map<String, Object> payload = mapValue(firstPresent(
                semantic.get("payload"),
                plan.get("payload"),
                plan.get("arguments")
        ));
        Map<String, Object> target = new LinkedHashMap<>();
        if (task != null) {
            target.put("nodeId", task.nodeId());
            target.put("componentType", task.componentType());
            target.put("componentName", task.nodeName());
            target.put("upstreamNodeIds", task.upstreamNodeIds());
            target.put("downstreamNodeIds", task.downstreamNodeIds());
            target.putAll(task.bindingState().boundResources());
        }
        target.putAll(mapValue(plan.get("target")));
        target.putAll(mapValue(semantic.get("target")));
        return new NodeSemanticIntent(
                firstText(semantic.get("intentType"), semantic.get("intent_type"), plan.get("intentType"), plan.get("intent_type"), plan.get("action")),
                payload,
                target,
                number(firstPresent(semantic.get("confidence"), plan.get("confidence")), 0.9),
                firstText(semantic.get("reason"), plan.get("reason"), task == null ? "" : task.purpose()),
                firstText(semantic.get("sourceUtterance"), semantic.get("source_utterance")),
                stringList(firstPresent(semantic.get("missing"), plan.get("missing")))
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return new LinkedHashMap<>((Map<String, Object>) map);
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof Iterable<?> iterable)) {
            String text = firstText(value);
            return text.isBlank() ? List.of() : List.of(text);
        }
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        for (Object item : iterable) {
            String text = firstText(item);
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result.stream().distinct().toList();
    }

    private double number(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = value == null ? "" : String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }
}
