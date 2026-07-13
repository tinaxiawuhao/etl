package com.nxin.framework.service.ai.ir;

import java.util.List;
import java.util.Map;

public record NodeSemanticIrSchema(
        String schemaVersion,
        String intentType,
        List<String> requiredPayloadKeys,
        List<String> requiredTargetKeys,
        Map<String, Map<String, Object>> payloadProperties,
        Map<String, Map<String, Object>> targetProperties
) {
    public static final String CURRENT_SCHEMA_VERSION = "node-semantic-ir/v1";

    public NodeSemanticIrSchema(String intentType,
                                List<String> requiredPayloadKeys,
                                List<String> requiredTargetKeys) {
        this(CURRENT_SCHEMA_VERSION, intentType, requiredPayloadKeys, requiredTargetKeys, Map.of(), Map.of());
    }

    public NodeSemanticIrSchema {
        schemaVersion = schemaVersion == null || schemaVersion.isBlank() ? CURRENT_SCHEMA_VERSION : schemaVersion.trim();
        intentType = intentType == null ? "" : intentType.trim();
        requiredPayloadKeys = normalize(requiredPayloadKeys);
        requiredTargetKeys = normalize(requiredTargetKeys);
        payloadProperties = normalizeProperties(payloadProperties);
        targetProperties = normalizeProperties(targetProperties);
    }

    public boolean empty() {
        return intentType.isBlank()
                && requiredPayloadKeys.isEmpty()
                && requiredTargetKeys.isEmpty()
                && payloadProperties.isEmpty()
                && targetProperties.isEmpty();
    }

    private static List<String> normalize(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .map(value -> value == null ? "" : value.trim())
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }

    private static Map<String, Map<String, Object>> normalizeProperties(Map<String, Map<String, Object>> values) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        java.util.LinkedHashMap<String, Map<String, Object>> result = new java.util.LinkedHashMap<>();
        values.forEach((key, value) -> {
            String normalizedKey = key == null ? "" : key.trim();
            if (!normalizedKey.isBlank()) {
                result.put(normalizedKey, value == null ? Map.of() : Map.copyOf(value));
            }
        });
        return Map.copyOf(result);
    }
}
