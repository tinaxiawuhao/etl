package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ResourceBindingState(
        List<String> requiredResources,
        Map<String, Object> boundResources,
        List<String> missingResources,
        List<String> ambiguities,
        Map<String, List<Object>> candidateResources,
        String status
) {
    public ResourceBindingState(List<String> requiredResources,
                                Map<String, Object> boundResources,
                                List<String> missingResources,
                                List<String> ambiguities,
                                String status) {
        this(requiredResources, boundResources, missingResources, ambiguities, Map.of(), status);
    }

    public ResourceBindingState {
        requiredResources = requiredResources == null ? List.of() : List.copyOf(requiredResources);
        boundResources = boundResources == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(boundResources));
        missingResources = missingResources == null ? List.of() : List.copyOf(missingResources);
        ambiguities = ambiguities == null ? List.of() : List.copyOf(ambiguities);
        candidateResources = copyCandidateResources(candidateResources);
        status = status == null || status.isBlank() ? (missingResources.isEmpty() && ambiguities.isEmpty() ? "ready" : "needs_confirmation") : status;
    }

    public boolean complete() {
        return missingResources.isEmpty() && ambiguities.isEmpty();
    }

    private static Map<String, List<Object>> copyCandidateResources(Map<String, List<Object>> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, List<Object>> copy = new LinkedHashMap<>();
        source.forEach((key, values) -> copy.put(key, values == null ? List.of() : List.copyOf(values)));
        return Map.copyOf(copy);
    }
}
