package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record AiResourceBinding(
        AiTaskIntent intent,
        Map<String, Object> boundResources,
        List<String> missing,
        List<String> ambiguities,
        String reason
) {
    public AiResourceBinding {
        boundResources = boundResources == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(boundResources));
        missing = missing == null ? List.of() : List.copyOf(missing);
        ambiguities = ambiguities == null ? List.of() : List.copyOf(ambiguities);
        reason = reason == null ? "" : reason;
    }

    public boolean complete() {
        return missing.isEmpty() && ambiguities.isEmpty();
    }
}
