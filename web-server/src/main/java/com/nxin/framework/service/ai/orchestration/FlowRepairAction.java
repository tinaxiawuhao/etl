package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.Map;

public record FlowRepairAction(
        String nodeId,
        String componentType,
        String actionType,
        String reason,
        Map<String, Object> payload
) {
    public FlowRepairAction {
        nodeId = nodeId == null ? "" : nodeId;
        componentType = componentType == null ? "" : componentType;
        actionType = actionType == null ? "manual_review" : actionType;
        reason = reason == null ? "" : reason;
        payload = payload == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(payload));
    }
}
