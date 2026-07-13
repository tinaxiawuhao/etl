package com.nxin.framework.service.ai.ir;

import com.nxin.framework.service.ai.capability.AiToolResult;

import java.util.Map;

public record PdiIntentRenderResult(
        boolean rendered,
        String message,
        AiToolResult result
) {
    public static PdiIntentRenderResult rendered(AiToolResult result) {
        return new PdiIntentRenderResult(true, "", result);
    }

    public static PdiIntentRenderResult skipped(String message) {
        return new PdiIntentRenderResult(false, message == null ? "" : message, null);
    }

    public Map<String, Object> payload() {
        return result == null ? Map.of() : result.payload();
    }
}
