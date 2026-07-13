package com.nxin.framework.service.ai.intent.contract;

import java.util.LinkedHashMap;
import java.util.Map;

public record AiIntentContract(
        String scope,
        String subject,
        String domain,
        String operation,
        String artifact,
        Map<String, Object> inputs,
        Map<String, Object> outputTarget,
        double confidence,
        String reason
) {
    public AiIntentContract {
        scope = textOr(scope, "unknown");
        subject = textOr(subject, "unknown");
        domain = textOr(domain, "general");
        operation = textOr(operation, "unknown");
        artifact = textOr(artifact, "unknown");
        inputs = inputs == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(inputs));
        outputTarget = outputTarget == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(outputTarget));
        reason = reason == null ? "" : reason;
    }

    public boolean nodeScoped() {
        return "node".equalsIgnoreCase(scope);
    }

    public boolean sqlDomain() {
        return "sql".equalsIgnoreCase(domain);
    }

    private static String textOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
