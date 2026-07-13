package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.CanvasPatchGenerationService;
import com.nxin.framework.service.ai.AiAssistantService;
import com.nxin.framework.service.ai.AiIrAuditTrailService;
import com.nxin.framework.service.ai.ir.AiIrValidationResult;
import com.nxin.framework.service.ai.ir.AiIrValidator;
import com.nxin.framework.service.ai.ir.FlowEditCanvasPatchCompiler;
import com.nxin.framework.service.ai.ir.FlowEditIntent;
import com.nxin.framework.service.ai.ir.NodeSemanticIntent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FlowPatchCanvasTool extends FlowToolSupport {
    @Autowired(required = false)
    private CanvasPatchGenerationService canvasPatchGenerationService;
    @Autowired(required = false)
    private AiIrAuditTrailService auditTrailService;
    private final FlowEditCanvasPatchCompiler flowEditCompiler = new FlowEditCanvasPatchCompiler();
    private final AiIrValidator irValidator = new AiIrValidator();

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "flow.patch_canvas",
                """
                基于已解析的结构化画布修改意图，生成可应用的 canvas_patch。只修改已有画布，不从零规划流程。

                参数：
                - operation：必填。intent.resolve 解析出的标准化画布操作名。
                - flowEditIntent：可选。标准 Flow Edit IR（如 replace_node、insert_node_between、rewire_edge），存在时后端优先确定性编译，不再调用 LLM。节点表单字段修改不通过本工具，请使用节点级配置工具。
                - targetNodeId/afterNodeId：按需填写。必须是 mxGraph id（来自 canvasGraph.nodes[].id），不要使用 title 或 form.name。
                - inheritFrom：按需填写。多轮纠错时可指向 operations.lastAction。

                边界：只生成画布 patch；不直接保存、不执行任务。
                """,
                Map.of(
                        "operation", "必填。intent.resolve 解析出的标准化画布操作名。",
                        "flowEditIntent", "可选。标准 Flow Edit IR，例如 replace_node、insert_node_between、rewire_edge。不支持节点表单字段修改。",
                        "targetNodeId", "可选。mxGraph 目标节点 id，必须来自 canvasGraph.nodes[].id。",
                        "afterNodeId", "可选。新增节点锚点 id，必须来自 canvasGraph.nodes[].id。",
                        "inheritFrom", "可选。多轮纠错时可指向 operations.lastAction。"
                ),
                AiToolMetadata.of("FLOW", "flow", "PATCH_CANVAS", List.of("GLOBAL_FLOW"), List.of("canvas_patch"), false, false, 90, List.of("已有画布且 intent.resolve 已解析出明确局部修改操作时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return shellScope(context) && canvasPatchGenerationService != null;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        if (canvasPatchGenerationService == null) {
            return AiToolResult.text("AI 画布补丁服务不可用，暂时无法修改画布。");
        }
        if (context == null || context.request() == null
                || context.request().getCanvasSnapshot() == null
                || context.request().getCanvasSnapshot().isBlank()) {
            return AiToolResult.text("缺少当前画布快照，无法生成画布补丁。");
        }
        Map<String, Object> arguments = call.arguments() == null ? Map.of() : call.arguments();
        Map<String, Object> flowEditIntent = mapValue(arguments.get("flowEditIntent"));
        if (!flowEditIntent.isEmpty()) {
            recordAudit(context, "flow_edit_intent", flowEditIntent);
            FlowEditIntent intent = toFlowEditIntent(flowEditIntent, call.confidence());
            AiIrValidationResult validation = irValidator.validate(intent);
            recordAudit(context, "validator_result", Map.of(
                    "validator", "flow_edit_intent",
                    "valid", validation.valid(),
                    "errors", validation.errors(),
                    "editType", intent.editType()
            ));
            Map<String, Object> patch = flowEditCompiler.compile(intent);
            recordAudit(context, "canvas_patch", patch);
            return fromResponse(new AiAssistantService.AiResponse(
                    String.valueOf(patch.getOrDefault("reason", "")),
                    "canvas_patch",
                    patch,
                    null,
                    null
            ));
        }
        if (!hasText(arguments.get("operation"))) {
            return AiToolResult.text("缺少标准化画布操作 operation，无法生成画布补丁。");
        }
        return fromResponse(canvasPatchGenerationService.generatePatch(
                context.session(),
                context.request(),
                arguments
        ));
    }

    private void recordAudit(AiToolContext context, String artifactType, Map<String, Object> artifact) {
        if (auditTrailService != null) {
            auditTrailService.record(context, "flow.patch_canvas", artifactType, artifact);
        }
    }

    private boolean hasText(Object value) {
        return value != null && !String.valueOf(value).isBlank();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return new LinkedHashMap<>((Map<String, Object>) map);
        }
        return Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listOfMaps(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        java.util.ArrayList<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                result.add(new LinkedHashMap<>((Map<String, Object>) map));
            }
        }
        return result;
    }

    private FlowEditIntent toFlowEditIntent(Map<String, Object> raw, double fallbackConfidence) {
        return new FlowEditIntent(
                firstText(raw.get("editType"), raw.get("type")),
                mapValue(raw.get("target")),
                mapValue(raw.get("replacement")),
                mapValue(raw.get("preserve")),
                listOfMaps(raw.get("branches")),
                mapValue(raw.get("merge")),
                semanticIntents(raw.get("semanticIntents")),
                numberValue(raw.get("confidence"), fallbackConfidence),
                firstText(raw.get("reason")),
                stringList(raw.get("missing"))
        );
    }

    @SuppressWarnings("unchecked")
    private List<NodeSemanticIntent> semanticIntents(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> semanticIntent((Map<String, Object>) item))
                .toList();
    }

    private NodeSemanticIntent semanticIntent(Map<String, Object> raw) {
        return new NodeSemanticIntent(
                firstText(raw.get("intentType"), raw.get("type")),
                mapValue(raw.get("payload")),
                mapValue(raw.get("target")),
                numberValue(raw.get("confidence"), 0.0),
                firstText(raw.get("reason")),
                firstText(raw.get("sourceUtterance")),
                stringList(raw.get("missing"))
        );
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(String::valueOf)
                .filter(item -> !item.isBlank())
                .toList();
    }

    private double numberValue(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(String.valueOf(value));
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }
}
