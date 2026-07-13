package com.nxin.framework.service.ai.capability;

public interface AiCapabilityTool {
    AiToolDefinition definition();

    AiToolResult execute(AiToolContext context, AiToolCall call);

    default boolean supports(AiToolContext context) {
        return true;
    }
}
