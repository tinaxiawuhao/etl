package com.nxin.framework.service.ai.orchestration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record FlowPlanConfigTask(
        String nodeId,
        String componentType,
        String nodeName,
        String stepId,
        String stepTitle,
        String purpose,
        List<String> upstreamNodeIds,
        List<String> downstreamNodeIds,
        ResourceBindingState bindingState,
        Map<String, Object> component
) {
    public FlowPlanConfigTask {
        nodeId = text(nodeId);
        componentType = text(componentType);
        nodeName = text(nodeName);
        stepId = text(stepId);
        stepTitle = text(stepTitle);
        purpose = text(purpose);
        upstreamNodeIds = upstreamNodeIds == null ? List.of() : List.copyOf(upstreamNodeIds);
        downstreamNodeIds = downstreamNodeIds == null ? List.of() : List.copyOf(downstreamNodeIds);
        bindingState = bindingState == null
                ? new ResourceBindingState(List.of(), Map.of(), List.of(), List.of(), "ready")
                : bindingState;
        component = component == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(component));
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
