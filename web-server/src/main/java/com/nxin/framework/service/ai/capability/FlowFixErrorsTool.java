package com.nxin.framework.service.ai.capability;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class FlowFixErrorsTool extends FlowToolSupport {
    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "flow.fix_errors",
                """
                根据当前画布错误给出节点级修复建议文本，不直接修改画布。

                参数：
                - errorFocus：可选。修复重点，例如 required_fields、mappings、sql、connections。

                边界：只返回修复建议文本；不修改画布、不保存配置。没有 canvasErrors 时返回无法定位错误的说明，不编造节点或字段。
                """,
                Map.of("errorFocus", "可选。修复重点，例如 required_fields、mappings、sql、connections。"),
                AiToolMetadata.of("FLOW", "flow", "FIX_ERRORS", List.of("GLOBAL_FLOW"), List.of("TEXT"), false, false, 88, List.of("已有 canvasErrors 或用户明确要求修复画布报错时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return shellScope(context);
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        List<Map<String, Object>> errors = canvasErrors(context);
        if (errors.isEmpty()) {
            String snapshot = context.request() == null ? "" : nullSafe(context.request().getCanvasSnapshot());
            if (snapshot.isBlank()) {
                return AiToolResult.text("当前没有可分析的画布错误信息。可以先提供报错节点或当前画布。");
            }
            return AiToolResult.text("当前画布已存在，但还没有提供结构化错误信息。请补充报错节点或 canvasErrors。");
        }
        StringBuilder text = new StringBuilder("已识别到以下待修复节点：");
        for (Map<String, Object> error : errors) {
            String nodeId = stringValue(error.get("nodeId"));
            String componentType = stringValue(error.get("componentType"));
            text.append("\n- 节点 `").append(nodeId.isBlank() ? "unknown" : nodeId)
                    .append("` (").append(componentType.isBlank() ? "unknown" : componentType).append(")");
            text.append("：优先检查必填字段、字段映射和上游依赖。");
        }
        return AiToolResult.text(text.toString());
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> canvasErrors(AiToolContext context) {
        Object value = context.nodeContext().get("canvasErrors");
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return (List<Map<String, Object>>) list;
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
