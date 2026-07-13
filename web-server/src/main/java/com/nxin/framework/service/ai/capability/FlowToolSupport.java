package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.AiAssistantService;

import java.util.Map;

abstract class FlowToolSupport implements AiCapabilityTool {
    protected boolean shellScope(AiToolContext context) {
        return componentType(context).isBlank();
    }

    protected String shellCategory(AiToolContext context) {
        return context != null && context.session() != null ? nullSafe(context.session().getShellCategory()) : "";
    }

    protected AiToolResult fromResponse(AiAssistantService.AiResponse response) {
        if (response == null) {
            return AiToolResult.text("AI 流程工具暂时没有返回结果。");
        }
        if (response.commandType() == null || response.commandType().isBlank()) {
            return AiToolResult.text(response.text() == null ? "" : response.text());
        }
        return AiToolResult.command(
                response.text(),
                response.commandType(),
                response.commandPayload() == null ? Map.of() : response.commandPayload(),
                response.canvasXml(),
                response.promptVersions()
        );
    }

    private String componentType(AiToolContext context) {
        if (context == null) {
            return "";
        }
        Object type = context.nodeContext().get("componentType");
        if (type == null && context.session() != null) {
            type = context.session().getComponentType();
        }
        return nullSafe(type);
    }

    protected String nullSafe(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
