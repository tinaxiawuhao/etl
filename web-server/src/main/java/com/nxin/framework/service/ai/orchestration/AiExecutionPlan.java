package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.capability.AiToolCall;

import java.util.LinkedHashMap;
import java.util.Map;

public record AiExecutionPlan(
        String toolName,
        Map<String, Object> arguments,
        String expectedArtifact,
        String targetPath,
        double confidence,
        String reason
) {
    public AiExecutionPlan {
        toolName = toolName == null ? "" : toolName;
        arguments = arguments == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(arguments));
        expectedArtifact = expectedArtifact == null ? "" : expectedArtifact;
        targetPath = targetPath == null ? "" : targetPath;
        reason = reason == null ? "" : reason;
    }

    public boolean executable() {
        return !toolName.isBlank() && !"none".equalsIgnoreCase(toolName);
    }

    public AiToolCall toToolCall() {
        return new AiToolCall(toolName, arguments, confidence, reason);
    }
}
