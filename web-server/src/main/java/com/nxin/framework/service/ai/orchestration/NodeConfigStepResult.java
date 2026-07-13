package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record NodeConfigStepResult(
        String nodeId,
        String componentType,
        String status,
        List<String> missingResources,
        String toolName,
        Map<String, Object> arguments,
        Map<String, Object> resultPayload,
        String reason
) {
    public NodeConfigStepResult {
        nodeId = nodeId == null ? "" : nodeId;
        componentType = componentType == null ? "" : componentType;
        status = status == null ? "" : status;
        missingResources = missingResources == null ? List.of() : List.copyOf(missingResources);
        toolName = toolName == null ? "" : toolName;
        arguments = arguments == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(arguments));
        resultPayload = resultPayload == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(resultPayload));
        reason = reason == null ? "" : reason;
    }
}
