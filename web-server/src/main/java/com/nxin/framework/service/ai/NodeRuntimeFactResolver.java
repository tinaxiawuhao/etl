package com.nxin.framework.service.ai;

import com.nxin.framework.service.ai.capability.AiToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Component
public class NodeRuntimeFactResolver {
    @Autowired(required = false)
    private ComponentMetadataService componentMetadataService;

    public NodeRuntimeFacts resolve(AiToolContext context) {
        if (context == null) {
            return NodeRuntimeFacts.empty();
        }
        Map<String, Object> facts = new LinkedHashMap<>();
        Map<String, Object> form = mapValue(context.nodeContext().get("form"));
        Map<String, Object> suggestedForm = mapValue(context.nodeContext().get("suggestedForm"));
        ComponentMetadata metadata = componentMetadata(context);
        for (ComponentPropertyMetadata property : metadata.properties()) {
            String resource = resourceType(property);
            if (resource == null || resource.isBlank()) {
                continue;
            }
            String path = formJsonPath(property);
            Object value = firstPresent(readPath(form, path), readPath(suggestedForm, path));
            putFirst(facts, resource, factPayload(property, value, path));
        }
        return new NodeRuntimeFacts(facts);
    }

    public NodeRuntimeFact fact(AiToolContext context, String resourceType) {
        return resolve(context).factValue(resourceType);
    }

    private ComponentMetadata componentMetadata(AiToolContext context) {
        String componentType = componentType(context);
        return componentMetadataService == null
                ? ComponentMetadata.empty(componentType)
                : componentMetadataService.load(componentType);
    }

    private String componentType(AiToolContext context) {
        Object value = context.nodeContext().get("componentType");
        if (value == null && context.session() != null) {
            value = context.session().getComponentType();
        }
        return stringValue(value);
    }

    private String resourceType(ComponentPropertyMetadata property) {
        String refType = normalize(property.refType());
        if (!refType.isBlank()) {
            return refType;
        }
        Map<String, Object> constraints = property.constraints();
        Map<String, Object> ai = mapValue(firstPresent(
                constraints.get("x-ai"),
                constraints.get("xAi"),
                constraints.get("ai")
        ));
        String resource = normalize(firstPresent(
                ai.get("resource"),
                ai.get("resourceType"),
                ai.get("resource_type"),
                constraints.get("resource"),
                constraints.get("resourceType"),
                constraints.get("resource_type")
        ));
        if (!resource.isBlank()) {
            return resource;
        }
        return "";
    }

    private String formJsonPath(ComponentPropertyMetadata property) {
        return stringValue(property.formJsonPath());
    }

    private Object readPath(Map<String, Object> form, String path) {
        if (form == null || form.isEmpty() || path == null || path.isBlank()) {
            return null;
        }
        String normalized = path.trim();
        if (!normalized.startsWith("$.")) {
            return null;
        }
        if (normalized.contains("[*]")) {
            return null;
        }
        Object cursor = form;
        for (String token : normalized.substring(2).split("\\.")) {
            if (!(cursor instanceof Map<?, ?> map)) {
                return null;
            }
            cursor = map.get(token);
        }
        return cursor;
    }

    private Map<String, Object> factPayload(Object value, String path) {
        return factPayload(null, value, path);
    }

    private Map<String, Object> factPayload(ComponentPropertyMetadata property, Object value, String path) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("value", value);
        payload.put("sourcePath", path);
        payload.put("source", "nodeContext.form");
        if (property != null) {
            putIfPresent(payload, "fieldName", property.fieldName());
            putIfPresent(payload, "displayName", property.displayName());
            putIfPresent(payload, "fieldType", property.fieldType());
            putIfPresent(payload, "refType", property.refType());
            payload.put("required", Boolean.TRUE.equals(property.required()));
        }
        return payload;
    }

    private void putIfPresent(Map<String, Object> target, String key, Object value) {
        if (!isBlankValue(value)) {
            target.put(key, value);
        }
    }

    private void putFirst(Map<String, Object> facts, String key, Object value) {
        if (facts.containsKey(key) || isBlankValue(value)) {
            return;
        }
        facts.put(key, value);
    }

    private boolean isBlankValue(Object value) {
        return value == null || (value instanceof String text && text.isBlank());
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (!isBlankValue(value)) {
                return value;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return new LinkedHashMap<>((Map<String, Object>) map);
    }

    private String normalize(Object value) {
        String text = stringValue(value);
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT).replace("_", "");
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof Map<?, ?> map) {
            return longValue(firstPresent(map.get("id"), map.get("value")));
        }
        String text = stringValue(value);
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public record NodeRuntimeFact(Object value, String sourcePath, Map<String, Object> metadata) {
        public NodeRuntimeFact {
            metadata = metadata == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        }

        public static NodeRuntimeFact empty() {
            return new NodeRuntimeFact(null, "", Map.of());
        }

        public boolean present() {
            return value != null && (!(value instanceof String text) || !text.isBlank());
        }

        public Long longValue() {
            return NodeRuntimeFacts.longValue(value);
        }

        public String textValue() {
            return NodeRuntimeFacts.stringValue(value);
        }
    }

    public record NodeRuntimeFacts(Map<String, Object> facts) {
        public NodeRuntimeFacts {
            facts = facts == null ? Map.of() : Map.copyOf(facts);
        }

        public static NodeRuntimeFacts empty() {
            return new NodeRuntimeFacts(Map.of());
        }

        public Long longValue(String resourceType) {
            return longValue(rawValue(resourceType));
        }

        public String textValue(String resourceType) {
            return stringValue(rawValue(resourceType));
        }

        public Map<String, Object> fact(String resourceType) {
            Object value = facts.get(normalize(resourceType));
            if (value instanceof Map<?, ?> map) {
                return new LinkedHashMap<>((Map<String, Object>) map);
            }
            return Map.of();
        }

        public NodeRuntimeFact factValue(String resourceType) {
            Map<String, Object> payload = fact(resourceType);
            if (payload.isEmpty()) {
                return NodeRuntimeFact.empty();
            }
            return new NodeRuntimeFact(
                    payload.get("value"),
                    stringValue(payload.get("sourcePath")),
                    payload
            );
        }

        private Object rawValue(String resourceType) {
            Object value = facts.get(normalize(resourceType));
            if (value instanceof Map<?, ?> map) {
                return map.get("value");
            }
            return value;
        }

        private static Long longValue(Object value) {
            if (value instanceof Number number) {
                return number.longValue();
            }
            if (value instanceof Map<?, ?> map) {
                return longValue(map.get("id"));
            }
            if (value instanceof String text && !text.isBlank()) {
                try {
                    return Long.parseLong(text);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return null;
        }

        private static String stringValue(Object value) {
            return value == null ? null : String.valueOf(value).trim();
        }

        private static String normalize(Object value) {
            String text = stringValue(value);
            return text == null ? "" : text.trim().toLowerCase(Locale.ROOT).replace("_", "");
        }
    }
}
