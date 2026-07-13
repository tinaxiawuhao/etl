package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.Map;

public record FlowValidationIssue(
        String nodeId,
        String componentType,
        String code,
        String severity,
        String message,
        Map<String, Object> details
) {
    public FlowValidationIssue {
        nodeId = nodeId == null ? "" : nodeId;
        componentType = componentType == null ? "" : componentType;
        code = code == null ? "" : code;
        severity = severity == null || severity.isBlank() ? "error" : severity;
        message = message == null ? "" : message;
        details = details == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(details));
    }
}
