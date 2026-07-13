package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.ir.PdiIntentEnvelope;
import com.nxin.framework.service.ai.ir.PdiIntentRenderResult;
import com.nxin.framework.service.ai.ir.PdiIntentRenderer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class PdiRenderIntentTool implements AiCapabilityTool {
    @Autowired(required = false)
    private PdiIntentRenderer pdiIntentRenderer;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "pdi.render_intent",
                """
                将 PDI 业务语义 IR 渲染为当前节点的表单修改建议。只读取当前组件 form_schema 中声明的 acceptedIntents，不按组件名硬编码映射。

                参数：
                - intentType：PDI IR 类型，例如 condition_routing、calculation、lookup、field_projection。
                - payload：IR 结构化参数，只包含用户意图、节点上下文、画布上下文和已确认元数据。不要把前端表单 JSON 直接传入。

                边界：如果当前组件 schema 没有声明该 intentType 的 acceptedIntents，返回只读说明，不猜测、不生成补丁。
                """,
                Map.of(
                        "intentType", "PDI IR 类型，例如 condition_routing、calculation、lookup、field_projection。",
                        "payload", "IR 结构化参数对象，来源于用户意图、节点上下文、画布上下文和已确认元数据。"
                ),
                AiToolMetadata.of("NODE_FORM", "form", "RENDER_PDI_INTENT", List.of("CURRENT_COMPONENT", "FORM_SCHEMA"), List.of("PDI_IR", "FORM_SCHEMA_PATH"), false, false, 75, List.of("复杂节点语义配置优先使用，只有 schema 声明 acceptedIntents 时才会生成表单建议。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return pdiIntentRenderer != null && !componentType(context).isBlank();
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        if (pdiIntentRenderer == null) {
            return AiToolResult.text("PDI IR 渲染服务不可用，无法生成节点配置。");
        }
        String intentType = firstString(call.arguments().get("intentType"), call.arguments().get("type"));
        Map<String, Object> payload = mapValue(call.arguments().get("payload"));
        if (intentType.isBlank()) {
            return AiToolResult.text("缺少 intentType，无法渲染 PDI IR。");
        }
        PdiIntentRenderResult result = pdiIntentRenderer.render(componentType(context), new PdiIntentEnvelope(intentType, payload));
        if (!result.rendered()) {
            return AiToolResult.text(result.message().isBlank() ? "当前组件暂不能承接该 PDI IR。" : result.message());
        }
        return result.result();
    }

    private String componentType(AiToolContext context) {
        Object type = context == null || context.nodeContext() == null ? null : context.nodeContext().get("componentType");
        return type == null ? "" : String.valueOf(type).trim();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private String firstString(Object... values) {
        for (Object value : values) {
            if (value != null) {
                String text = String.valueOf(value).trim();
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return "";
    }
}
