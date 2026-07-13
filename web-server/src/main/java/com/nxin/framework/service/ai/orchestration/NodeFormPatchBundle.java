package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record NodeFormPatchBundle(
        String nodeId,
        String componentType,
        String actionType,
        String toolName,
        List<Object> suggestions,
        String explanation,
        boolean requiresConfirmation,
        Map<String, Object> metadata
) {
    public NodeFormPatchBundle {
        nodeId = nodeId == null ? "" : nodeId;
        componentType = componentType == null ? "" : componentType;
        actionType = actionType == null ? "" : actionType;
        toolName = toolName == null ? "" : toolName;
        suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
        explanation = explanation == null ? "" : explanation;
        metadata = metadata == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(metadata));
    }
}
