package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.Map;

public record FlowRepairExecutionResult(
        String nodeId,
        String actionType,
        String status,
        NodeConfigStepResult nodeResult,
        Map<String, Object> statePatch,
        String reason
) {
    public FlowRepairExecutionResult(String nodeId,
                                     String actionType,
                                     String status,
                                     NodeConfigStepResult nodeResult,
                                     String reason) {
        this(nodeId, actionType, status, nodeResult, Map.of(), reason);
    }

    public FlowRepairExecutionResult {
        nodeId = nodeId == null ? "" : nodeId;
        actionType = actionType == null ? "" : actionType;
        status = status == null ? "" : status;
        statePatch = statePatch == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(statePatch));
        reason = reason == null ? "" : reason;
    }
}
