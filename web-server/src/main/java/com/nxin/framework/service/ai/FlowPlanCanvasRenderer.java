package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FlowPlanCanvasRenderer {
    private static final int STEP_ICON_SIZE = 45;
    @Autowired
    private CanvasXmlBuilder canvasXmlBuilder;
    @Autowired
    private ObjectMapper objectMapper;

    public String render(Map<String, Object> flowPlan) {
        if (flowPlan == null || flowPlan.isEmpty()) {
            throw new IllegalArgumentException("flow_plan 为空，无法渲染画布");
        }
        Map<String, Object> canvas = new LinkedHashMap<>();
        canvas.put("cells", cells(flowPlan));
        canvas.put("edges", edges(flowPlan.get("edges")));
        try {
            return canvasXmlBuilder.build(objectMapper.writeValueAsString(Map.of("canvas", canvas)));
        } catch (Exception error) {
            throw new IllegalArgumentException("flow_plan 渲染画布失败", error);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> cells(Map<String, Object> flowPlan) {
        Object rawComponents = flowPlan.get("components");
        if (!(rawComponents instanceof Iterable<?>)) {
            rawComponents = componentsFromSteps(flowPlan.get("steps"));
        }
        if (!(rawComponents instanceof Iterable<?> components)) {
            return List.of();
        }
        java.util.ArrayList<Map<String, Object>> cells = new java.util.ArrayList<>();
        int index = 0;
        for (Object item : components) {
            if (!(item instanceof Map<?, ?> rawComponent)) {
                continue;
            }
            Map<String, Object> component = (Map<String, Object>) rawComponent;
            String id = firstText(component.get("id"), component.get("stepId"), "ai_node_" + (index + 1));
            String componentType = firstText(component.get("componentType"), component.get("type"));
            if (componentType.isBlank()) {
                throw new IllegalArgumentException("flow_plan 节点 " + id + " 缺少 componentType，无法渲染画布");
            }
            String title = firstText(component.get("name"), component.get("title"), componentType);
            Map<String, Object> cell = new LinkedHashMap<>();
            cell.put("id", id);
            cell.put("type", "vertex");
            cell.put("componentType", componentType);
            cell.put("style", componentType);
            cell.put("title", title);
            cell.put("form", form(component, title));
            cell.put("x", 120 + (index % 5) * 180);
            cell.put("y", 120 + (index / 5) * 140);
            cell.put("width", STEP_ICON_SIZE);
            cell.put("height", STEP_ICON_SIZE);
            cells.add(cell);
            index++;
        }
        return cells;
    }

    private List<Map<String, Object>> componentsFromSteps(Object rawSteps) {
        if (!(rawSteps instanceof Iterable<?> steps)) {
            return List.of();
        }
        java.util.ArrayList<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Object rawStep : steps) {
            if (!(rawStep instanceof Map<?, ?> step) || !(step.get("components") instanceof Iterable<?> components)) {
                continue;
            }
            String stepId = firstText(step.get("id"));
            String stepTitle = firstText(step.get("title"));
            for (Object rawComponent : components) {
                if (!(rawComponent instanceof Map<?, ?> component)) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : component.entrySet()) {
                    if (entry.getKey() != null) {
                        item.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                }
                if (!stepId.isBlank()) {
                    item.putIfAbsent("stepId", stepId);
                }
                if (!stepTitle.isBlank()) {
                    item.putIfAbsent("stepTitle", stepTitle);
                }
                result.add(item);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> form(Map<String, Object> component, String title) {
        Map<String, Object> form = new LinkedHashMap<>();
        Object rawForm = component.get("form");
        if (!(rawForm instanceof Map<?, ?>)) {
            rawForm = component.get("suggested_form");
        }
        if (!(rawForm instanceof Map<?, ?>)) {
            rawForm = component.get("suggestedForm");
        }
        if (rawForm instanceof Map<?, ?> map) {
            form.putAll((Map<String, Object>) map);
        }
        form.putIfAbsent("name", title);
        return form;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> edges(Object rawEdges) {
        if (!(rawEdges instanceof Iterable<?> edges)) {
            return List.of();
        }
        java.util.ArrayList<Map<String, Object>> result = new java.util.ArrayList<>();
        int index = 0;
        for (Object item : edges) {
            if (!(item instanceof Map<?, ?> rawEdge)) {
                continue;
            }
            Map<String, Object> edge = (Map<String, Object>) rawEdge;
            String source = firstText(edge.get("source"), edge.get("from"));
            String target = firstText(edge.get("target"), edge.get("to"));
            if (source.isBlank() || target.isBlank()) {
                continue;
            }
            Map<String, Object> normalized = new LinkedHashMap<>();
            normalized.put("id", firstText(edge.get("id"), "edge_" + (++index)));
            normalized.put("source", source);
            normalized.put("target", target);
            result.add(normalized);
        }
        return result;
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
}
