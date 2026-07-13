package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ComponentFormDefaultService {
    private final ObjectMapper objectMapper;

    public ComponentFormDefaultService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void applyPropertyDefaults(Map<String, Object> form, Object rawPropertyPaths) {
        if (form == null || !(rawPropertyPaths instanceof Iterable<?> propertyPaths)) {
            return;
        }
        for (Object item : propertyPaths) {
            if (!(item instanceof Map<?, ?> pathItem)) {
                continue;
            }
            String path = text(pathItem.get("formJsonPath"));
            Object defaultValue = parseDefaultValue(pathItem.get("defaultValue"), text(pathItem.get("fieldType")));
            if (path.isBlank() || defaultValue == MissingDefault.INSTANCE) {
                continue;
            }
            applyDefaultValueAtPath(form, path, defaultValue);
        }
    }

    private Object parseDefaultValue(Object rawDefaultValue, String fieldType) {
        if (rawDefaultValue == null) {
            return MissingDefault.INSTANCE;
        }
        String text = String.valueOf(rawDefaultValue);
        if (text.isBlank()) {
            return "";
        }
        try {
            return objectMapper.readValue(text, Object.class);
        } catch (Exception ignored) {
            return parseDefaultByFieldType(text, fieldType);
        }
    }

    private Object parseDefaultByFieldType(String text, String fieldType) {
        String normalizedType = fieldType == null ? "" : fieldType.trim().toLowerCase(Locale.ROOT);
        try {
            if ("number".equals(normalizedType) || "integer".equals(normalizedType) || "int".equals(normalizedType)
                    || "long".equals(normalizedType) || "datasource".equals(normalizedType)) {
                if (text.contains(".")) {
                    return Double.parseDouble(text);
                }
                return Integer.parseInt(text);
            }
            if ("boolean".equals(normalizedType) || "bool".equals(normalizedType)
                    || "checkbox".equals(normalizedType) || "switch".equals(normalizedType)) {
                return Boolean.parseBoolean(text);
            }
        } catch (NumberFormatException ignored) {
            return text;
        }
        return text;
    }

    @SuppressWarnings("unchecked")
    private void applyDefaultValueAtPath(Map<String, Object> form, String path, Object defaultValue) {
        if (!path.startsWith("$.") || "$.".equals(path)) {
            return;
        }
        String normalizedPath = path.substring(2);
        if (normalizedPath.contains("[*].")) {
            String[] parts = normalizedPath.split("\\[\\*]\\.", 2);
            Object rawArray = form.get(parts[0]);
            if (!(rawArray instanceof List<?> values)) {
                return;
            }
            for (Object value : values) {
                if (value instanceof Map<?, ?> item) {
                    setIfMissing((Map<String, Object>) item, parts[1], defaultValue);
                }
            }
            return;
        }
        setIfMissing(form, normalizedPath, defaultValue);
    }

    @SuppressWarnings("unchecked")
    private void setIfMissing(Map<String, Object> target, String dottedPath, Object defaultValue) {
        if (target == null || dottedPath == null || dottedPath.isBlank()) {
            return;
        }
        String[] parts = dottedPath.split("\\.");
        Map<String, Object> current = target;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = current.get(parts[i]);
            if (next == null) {
                Map<String, Object> created = new LinkedHashMap<>();
                current.put(parts[i], created);
                current = created;
                continue;
            }
            if (!(next instanceof Map<?, ?> nextMap)) {
                return;
            }
            current = (Map<String, Object>) nextMap;
        }
        String leaf = parts[parts.length - 1];
        if (!current.containsKey(leaf) || current.get(leaf) == null) {
            current.put(leaf, cloneDefaultValue(defaultValue));
        }
    }

    private Object cloneDefaultValue(Object value) {
        if (value instanceof Map<?, ?> || value instanceof List<?>) {
            return objectMapper.convertValue(value, Object.class);
        }
        return value;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private enum MissingDefault {
        INSTANCE
    }
}
