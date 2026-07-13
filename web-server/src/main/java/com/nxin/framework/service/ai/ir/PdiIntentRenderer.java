package com.nxin.framework.service.ai.ir;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.service.ai.ComponentFormSchemaService;
import com.nxin.framework.service.ai.capability.AiToolResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class PdiIntentRenderer {
    @Autowired(required = false)
    private ComponentFormSchemaService componentFormSchemaService;

    public PdiIntentRenderResult render(String componentType, NodeSemanticIntent intent) {
        return render(componentType, PdiIntentEnvelope.from(intent));
    }

    public PdiIntentRenderResult render(String componentType, PdiIntentEnvelope intent) {
        if (componentType == null || componentType.isBlank()) {
            return PdiIntentRenderResult.skipped("缺少组件类型，无法渲染 PDI IR。");
        }
        if (intent == null || intent.intentType().isBlank()) {
            return PdiIntentRenderResult.skipped("缺少 intentType，无法渲染 PDI IR。");
        }
        if (componentFormSchemaService == null) {
            return PdiIntentRenderResult.skipped("表单 schema 服务不可用，无法渲染 PDI IR。");
        }
        List<Map<String, Object>> propertyPaths = propertyPaths(componentType);
        Optional<AcceptedIntent> accepted = findAcceptedIntent(propertyPaths, intent.intentType());
        if (accepted.isEmpty()) {
            return PdiIntentRenderResult.skipped("当前组件 `" + componentType + "` 缺少 `" + intent.intentType() + "` 的 x-ai.acceptedIntents 元数据。");
        }
        AcceptedIntent mapping = accepted.get();
        String targetPath = stringValue(mapping.raw().get("targetPath"));
        if (targetPath.isBlank()) {
            return PdiIntentRenderResult.skipped("当前组件 `" + componentType + "` 的 `" + intent.intentType() + "` 映射缺少 targetPath。");
        }
        Object value = renderValue(mapping, intent);
        if (value == null) {
            return PdiIntentRenderResult.skipped("当前组件 `" + componentType + "` 的 `" + intent.intentType() + "` 映射缺少可执行 valueShape/template。");
        }
        String explanation = "AI 已根据 PDI 语义 `" + intent.intentType() + "` 完成节点配置，请审核后再运行。";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("suggestions", List.of(new FormSuggestionResult.Item(
                "应用 " + intent.intentType(),
                targetPath,
                value,
                explanation,
                0.9
        )));
        payload.put("explanation", explanation);
        payload.put("confidence", 0.9);
        payload.put("hasMetadata", true);
        payload.put("intentType", intent.intentType());
        payload.put("reviewRequired", true);
        return PdiIntentRenderResult.rendered(AiToolResult.formSuggestion(explanation, payload));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyPaths(String componentType) {
        Map<String, Map<String, Object>> schemas = componentFormSchemaService.schemaMapByComponentTypes(List.of(componentType));
        Object paths = schemas.getOrDefault(componentType, Map.of()).get("propertyPaths");
        if (paths instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }

    private Optional<AcceptedIntent> findAcceptedIntent(List<Map<String, Object>> propertyPaths, String intentType) {
        for (Map<String, Object> property : propertyPaths) {
            Map<String, Object> constraints = mapValue(property.get("constraints"));
            Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("ai")));
            Object accepted = ai.get("acceptedIntents");
            if (!(accepted instanceof List<?> list)) {
                continue;
            }
            for (Object item : list) {
                Map<String, Object> mapping = mapValue(item);
                if (Objects.equals(intentType, stringValue(mapping.get("intentType")))) {
                    return Optional.of(new AcceptedIntent(property, mapping));
                }
            }
        }
        return Optional.empty();
    }

    private Object renderValue(AcceptedIntent mapping, PdiIntentEnvelope intent) {
        Map<String, Object> raw = mapping.raw();
        Map<String, Object> valueShape = mapValue(raw.get("valueShape"));
        if (valueShape.isEmpty()) {
            Object value = intent.payload().get("value");
            return value == null ? intent.payload() : value;
        }
        String type = stringValue(valueShape.get("type"));
        if ("object".equals(type) || "array".equals(type) || "tree".equals(type)) {
            Object template = firstPresent(valueShape.get("template"), valueShape.get("rootTemplate"));
            if (template == null) {
                return null;
            }
            return renderTemplate(template, intent.payload());
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Object renderTemplate(Object template, Map<String, Object> payload) {
        if (template instanceof Map<?, ?> map) {
            Map<String, Object> rendered = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                rendered.put(String.valueOf(entry.getKey()), renderTemplate(entry.getValue(), payload));
            }
            return rendered;
        }
        if (template instanceof List<?> list) {
            return list.stream().map(item -> renderTemplate(item, payload)).toList();
        }
        if (template instanceof String text) {
            if (text.startsWith("{{") && text.endsWith("}}")) {
                String path = text.substring(2, text.length() - 2).trim();
                Object value = valueAt(payload, path);
                return value == null ? "" : value;
            }
            return text;
        }
        return template;
    }

    private Object valueAt(Map<String, Object> payload, String path) {
        if (path.isBlank()) {
            return null;
        }
        if ("payload".equals(path) || ".".equals(path)) {
            return payload;
        }
        Object current = payload;
        for (String part : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(part);
        }
        return current;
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

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private record AcceptedIntent(Map<String, Object> property, Map<String, Object> raw) {
    }
}
