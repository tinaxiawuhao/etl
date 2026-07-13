package com.nxin.framework.service.ai.ir;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record NodeSemanticIntent(
        String intentType,
        Map<String, Object> payload,
        Map<String, Object> target,
        double confidence,
        String reason,
        String sourceUtterance,
        List<String> missing
) {
    public NodeSemanticIntent {
        intentType = normalize(intentType);
        payload = immutableMap(payload);
        target = immutableMap(target);
        confidence = clampConfidence(confidence);
        reason = reason == null ? "" : reason.trim();
        sourceUtterance = sourceUtterance == null ? "" : sourceUtterance.trim();
        missing = missing == null ? List.of() : List.copyOf(missing);
    }

    public boolean needsClarification() {
        return !missing.isEmpty() || intentType.isBlank();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static Map<String, Object> immutableMap(Map<String, Object> value) {
        return value == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(value));
    }

    private static double clampConfidence(double value) {
        if (Double.isNaN(value) || value < 0) {
            return 0.0;
        }
        return Math.min(value, 1.0);
    }
}
