package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record AiTaskIntent(
        String taskKind,
        String action,
        String goal,
        String capabilityDomain,
        String expectedArtifact,
        String targetPath,
        Map<String, Object> target,
        Map<String, Object> constraints,
        List<String> requiredCapabilities,
        List<String> missing,
        double confidence,
        String reason
) {
    public AiTaskIntent {
        taskKind = textOr(taskKind, "unknown");
        action = textOr(action, "none");
        goal = goal == null ? "" : goal;
        capabilityDomain = capabilityDomain == null ? "" : capabilityDomain;
        expectedArtifact = expectedArtifact == null ? "" : expectedArtifact;
        targetPath = normalizeTargetPath(targetPath);
        target = target == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(target));
        constraints = constraints == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(constraints));
        requiredCapabilities = requiredCapabilities == null ? List.of() : List.copyOf(requiredCapabilities);
        missing = missing == null ? List.of() : List.copyOf(missing);
        reason = reason == null ? "" : reason;
    }

    public boolean needsClarification() {
        return "ask_clarification".equalsIgnoreCase(taskKind)
                || "unknown".equalsIgnoreCase(taskKind);
    }

    public static AiTaskIntent unknown(String reason) {
        return new AiTaskIntent(
                "unknown",
                "none",
                "",
                "",
                "",
                "",
                Map.of(),
                Map.of(),
                List.of(),
                List.of(),
                0.0,
                reason
        );
    }

    private static String textOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String normalizeTargetPath(String path) {
        if (path == null || path.isBlank()) {
            return "";
        }
        String trimmed = path.trim();
        if (trimmed.startsWith("$.")) {
            return trimmed;
        }
        if (trimmed.startsWith("form.")) {
            return "$." + trimmed.substring(5);
        }
        return "$." + trimmed;
    }
}
