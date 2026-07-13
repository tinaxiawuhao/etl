package com.nxin.framework.service.ai.agent;

import java.util.List;

public record AiAgentPolicy(
        String code,
        List<String> allowedTools,
        int maxSteps,
        int maxToolCalls,
        int maxObservationChars
) {
    public AiAgentPolicy {
        allowedTools = allowedTools == null ? List.of() : List.copyOf(allowedTools);
    }
}
