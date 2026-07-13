package com.nxin.framework.service.ai.agent;

import com.nxin.framework.service.ai.capability.AiToolResult;

public record AiAgentResult(
        boolean handled,
        AiToolResult result,
        String stopReason
) {
    public static AiAgentResult handled(AiToolResult result, String stopReason) {
        return new AiAgentResult(true, result, stopReason == null ? "final" : stopReason);
    }

    public static AiAgentResult skipped(String stopReason) {
        return new AiAgentResult(false, null, stopReason == null ? "skipped" : stopReason);
    }
}
