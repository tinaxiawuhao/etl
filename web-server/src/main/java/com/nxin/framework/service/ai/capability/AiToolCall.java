package com.nxin.framework.service.ai.capability;

import java.util.Map;

public record AiToolCall(
        String tool,
        Map<String, Object> arguments,
        double confidence,
        String reason
) {
}
