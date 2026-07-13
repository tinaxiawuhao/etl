package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class FlowPlanParser {
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");
    private static final Set<String> GLOBAL_PLANNING_COMPONENT_KEYS = Set.of(
            "id",
            "componentId",
            "instanceId",
            "componentType",
            "name",
            "componentName",
            "title",
            "purpose",
            "role",
            "componentRole",
            "configStatus",
            "suggestedHints",
            "stepId",
            "stepTitle"
    );

    @Autowired
    private ObjectMapper objectMapper;

    public AiAssistantService.AiResponse parse(String modelResponse, String promptVersions) {
        return parse(modelResponse, promptVersions, null);
    }

    /**
     * 解析 flow_plan 并校验 componentType 是否在合法清单内。
     * @param allowedComponentTypes 合法 componentType 集合；null 表示不校验（向后兼容）
     */
    public AiAssistantService.AiResponse parse(String modelResponse,
                                               String promptVersions,
                                               Set<String> allowedComponentTypes) {
        Map<String, Object> payload = parsePayload(modelResponse);
        Object type = payload.get("type");
        if ("ask_clarification".equals(type)) {
            payload.remove("type");
            payload.put("options", normalizeOptions(payload.get("options")));
            return new AiAssistantService.AiResponse(
                    textOf(payload.get("reason")),
                    "ask_clarification",
                    payload,
                    null,
                    promptVersions
            );
        }
        if (!"flow_plan".equals(type)) {
            throw new IllegalArgumentException("AI 未返回 flow_plan");
        }
        double confidence = numberOf(payload.get("confidence"));
        if (confidence > 0 && confidence < 0.65 && !hasUsablePlan(payload)) {
            return lowConfidenceClarification(payload, promptVersions);
        }
        ensureTopLevelComponents(payload);
        sanitizeStepComponents(payload.get("steps"));
        if (allowedComponentTypes != null && !allowedComponentTypes.isEmpty()) {
            validateComponentTypes(payload, allowedComponentTypes);
        }
        payload.remove("uncertainties");
        payload.remove("type");
        return new AiAssistantService.AiResponse(
                textOf(payload.get("reason")),
                "flow_plan",
                payload,
                null,
                promptVersions
        );
    }

    /**
     * 硬校验：flow_plan 内所有 componentType 必须在合法清单内，任一非法直接抛 400。
     * 错误信息列出非法类型和合法清单，便于用户/AI 修正。
     */
    private void validateComponentTypes(Map<String, Object> payload, Set<String> allowedComponentTypes) {
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        collectComponentTypes(payload.get("components"), seen);
        if (payload.get("steps") instanceof Iterable<?> steps) {
            for (Object rawStep : steps) {
                if (rawStep instanceof Map<?, ?> step) {
                    collectComponentTypes(step.get("components"), seen);
                }
            }
        }
        java.util.Set<String> illegal = new java.util.LinkedHashSet<>();
        for (String type : seen) {
            if (!allowedComponentTypes.contains(type)) {
                illegal.add(type);
            }
        }
        if (!illegal.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "AI 返回了系统不支持的组件: " + String.join(", ", illegal)
                            + "，合法 componentType 清单: " + String.join(", ", allowedComponentTypes)
            );
        }
    }

    private void collectComponentTypes(Object rawComponents, java.util.Set<String> sink) {
        if (!(rawComponents instanceof Iterable<?> components)) {
            return;
        }
        for (Object rawComponent : components) {
            if (rawComponent instanceof Map<?, ?> component) {
                String type = textOf(component.get("componentType"));
                if (!type.isBlank()) {
                    sink.add(type);
                }
            }
        }
    }

    private AiAssistantService.AiResponse lowConfidenceClarification(Map<String, Object> plan, String promptVersions) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("question", "当前需求还不能稳定确定 ETL 类型或组件清单，请补充关键条件。");
        payload.put("reason", plan.getOrDefault("reason", "规划置信度较低或存在未解决歧义。"));
        payload.put("memoryType", "strategy");
        payload.put("options", normalizeOptions(plan.get("uncertainties")));
        return new AiAssistantService.AiResponse(
                textOf(payload.get("reason")),
                "ask_clarification",
                payload,
                null,
                promptVersions
        );
    }

    private Map<String, Object> parsePayload(String modelResponse) {
        String candidate = extractJson(modelResponse);
        try {
            return objectMapper.readValue(candidate, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception error) {
            return invalidJsonClarification(modelResponse);
        }
    }

    private String extractJson(String modelResponse) {
        if (modelResponse == null || modelResponse.isBlank()) {
            return "{}";
        }
        var matcher = JSON_CODE_BLOCK.matcher(modelResponse);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        String candidate = modelResponse.trim();
        int start = candidate.indexOf('{');
        int end = candidate.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return candidate.substring(start, end + 1);
        }
        return candidate;
    }

    private Map<String, Object> invalidJsonClarification(String modelResponse) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "ask_clarification");
        payload.put("question", "我已理解你的处理目标，但本轮没有拿到可执行的流程 JSON。请确认是否先生成通用流程草稿。");
        payload.put("reason", "AI 规划阶段没有返回结构化 JSON，系统不会解析自然语言为画布。");
        payload.put("memoryType", "strategy");
        payload.put("options", java.util.List.of(
                Map.of("label", "先生成流程草稿", "value", "draft_flow", "description", "先确认读取、过滤、汇总、输出等流程环节"),
                Map.of("label", "补充业务目标", "value", "clarify_goal", "description", "补充要处理的数据范围和输出目标")
        ));
        if (modelResponse != null && !modelResponse.isBlank()) {
            String preview = modelResponse.length() > 300 ? modelResponse.substring(0, 300) : modelResponse;
            payload.put("modelResponsePreview", preview);
        }
        return payload;
    }

    private boolean hasUsablePlan(Map<String, Object> payload) {
        String shellCategory = textOf(payload.get("shellCategory"));
        Object components = payload.get("components");
        return ("transform".equalsIgnoreCase(shellCategory) || "job".equalsIgnoreCase(shellCategory))
                && (hasItems(components) || hasStepComponents(payload.get("steps")));
    }

    private void ensureTopLevelComponents(Map<String, Object> payload) {
        List<Map<String, Object>> stepComponents = componentsFromSteps(payload.get("steps"));
        if (!stepComponents.isEmpty()) {
            payload.put("components", normalizeComponentInstances(stepComponents));
            return;
        }
        if (payload.get("components") instanceof Iterable<?> components) {
            List<Map<String, Object>> rawComponents = new java.util.ArrayList<>();
            for (Object rawComponent : components) {
                if (rawComponent instanceof Map<?, ?> component) {
                    rawComponents.add(copyMap(component));
                }
            }
            payload.put("components", normalizeComponentInstances(rawComponents));
        }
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
            String stepId = textOf(step.get("id"));
            String stepTitle = textOf(step.get("title"));
            for (Object rawComponent : components) {
                if (!(rawComponent instanceof Map<?, ?> component)) {
                    continue;
                }
                Map<String, Object> item = copyMap(component);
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

    private void sanitizeStepComponents(Object rawSteps) {
        if (!(rawSteps instanceof Iterable<?> steps)) {
            return;
        }
        for (Object rawStep : steps) {
            if (!(rawStep instanceof Map<?, ?> step) || !(step.get("components") instanceof Iterable<?> components)) {
                continue;
            }
            for (Object rawComponent : components) {
                if (rawComponent instanceof Map<?, ?> component) {
                    retainPlanningComponentKeys(component);
                }
            }
        }
    }

    private List<Map<String, Object>> normalizeComponentInstances(List<Map<String, Object>> components) {
        java.util.ArrayList<Map<String, Object>> result = new java.util.ArrayList<>();
        java.util.HashSet<String> usedNames = new java.util.HashSet<>();
        int index = 1;
        for (Map<String, Object> component : components) {
            String componentType = textOf(component.get("componentType"));
            if (componentType.isBlank()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>(component);
            String name = firstText(
                    item.get("name"),
                    item.get("componentName"),
                    item.get("title"),
                    item.get("purpose"),
                    item.get("stepTitle")
            );
            name = uniqueName(semanticName(componentType, name, index), usedNames);
            String id = firstText(item.get("id"), item.get("componentId"), item.get("instanceId"));
            if (id.isBlank()) {
                id = "component_" + index;
            }
            retainPlanningComponentKeys(item);
            item.put("id", id);
            item.put("name", name);
            item.put("componentName", name);
            item.putIfAbsent("purpose", name);
            result.add(item);
            index++;
        }
        return result;
    }

    private void retainPlanningComponentKeys(Map<?, ?> component) {
        component.keySet().removeIf(key -> !GLOBAL_PLANNING_COMPONENT_KEYS.contains(textOf(key)));
    }

    private Map<String, Object> copyMap(Map<?, ?> source) {
        Map<String, Object> target = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() != null) {
                target.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return target;
    }

    private String semanticName(String componentType, String candidate, int index) {
        String normalized = candidate == null ? "" : candidate.trim();
        if (!normalized.isBlank() && !normalized.equals(componentType)) {
            return normalized.length() > 24 ? normalized.substring(0, 24) : normalized;
        }
        return (componentType == null || componentType.isBlank() ? "组件" : componentType) + index;
    }

    private String uniqueName(String name, java.util.Set<String> usedNames) {
        String base = name == null || name.isBlank() ? "组件" : name;
        String candidate = base;
        int suffix = 2;
        while (usedNames.contains(candidate)) {
            candidate = base + suffix;
            suffix++;
        }
        usedNames.add(candidate);
        return candidate;
    }

    private boolean hasStepComponents(Object rawSteps) {
        if (!(rawSteps instanceof Iterable<?> steps)) {
            return false;
        }
        for (Object rawStep : steps) {
            if (rawStep instanceof Map<?, ?> step && hasItems(step.get("components"))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasItems(Object value) {
        return value instanceof Iterable<?> iterable && iterable.iterator().hasNext();
    }

    private List<Map<String, Object>> normalizeOptions(Object rawOptions) {
        if (!(rawOptions instanceof Iterable<?> iterable)) {
            return List.of();
        }
        java.util.ArrayList<Map<String, Object>> result = new java.util.ArrayList<>();
        int index = 1;
        for (Object rawOption : iterable) {
            Map<String, Object> option = new LinkedHashMap<>();
            if (rawOption instanceof Map<?, ?> map) {
                String label = firstText(map.get("label"), map.get("field"), map.get("name"), map.get("value"));
                if (label.isBlank()) {
                    label = "选项 " + index;
                }
                option.put("label", label);
                option.put("value", firstValue(map.get("value"), map.get("field"), label));
                Object description = map.get("description");
                if (description != null) {
                    option.put("description", String.valueOf(description));
                }
                Object metadata = map.get("metadata");
                if (metadata != null) {
                    option.put("metadata", metadata);
                }
            } else {
                String label = String.valueOf(rawOption);
                option.put("label", label);
                option.put("value", label);
            }
            result.add(option);
            index++;
        }
        return result;
    }

    private String firstText(Object... values) {
        Object value = firstValue(values);
        return value == null ? "" : String.valueOf(value);
    }

    private Object firstValue(Object... values) {
        for (Object value : values) {
            if (value instanceof String text && !text.isBlank()) {
                return text;
            }
            if (value != null && !(value instanceof String)) {
                return value;
            }
        }
        return null;
    }

    private double numberOf(Object value) {
        return value instanceof Number number ? number.doubleValue() : 0D;
    }

    private String textOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
