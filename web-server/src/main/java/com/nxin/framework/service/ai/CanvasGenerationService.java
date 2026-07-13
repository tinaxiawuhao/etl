package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CanvasGenerationService {
    private static final String RETRY_INSTRUCTION = "你的上一次回复没有包含合法的画布 JSON。请严格重新输出 ```json 代码块，格式为 {\"canvas\": {\"cells\": [...], \"edges\": [...]}}。不要输出 XML，不要输出纯文字。";
    @Autowired
    private PromptTemplateService promptTemplateService;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private AiResponseParser responseParser;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private CanvasSnapshotService canvasSnapshotService;
    @Autowired
    private FlowPlanCanvasRenderer flowPlanCanvasRenderer;

    public AiAssistantService.AiResponse generate(AiChatSession session,
                                                  AiChatDtos.Chat request,
                                                  Map<String, Object> flowPlan) {
        String promptVersions = promptTemplateService.getVersionSnapshot();
        String xml = flowPlanCanvasRenderer.render(flowPlan);
        return new AiAssistantService.AiResponse("", "canvas_xml", Map.of(), xml, promptVersions);
    }

    public AiAssistantService.AiResponse refineWithConfirmedFields(AiChatSession session,
                                                                  AiChatDtos.Chat request) {
        List<Long> fieldIds = selectedFieldIds(request);
        List<Map<String, Object>> fields = loadFields(fieldIds);
        String prompt = buildFieldRefinementPrompt(session, request, fields);
        String promptVersions = promptTemplateService.getVersionSnapshot();
        String userMessage = effectiveUserMessage(request);
        String modelResponse = modelClient.complete(prompt, userMessage);
        AiAssistantService.AiResponse response = responseParser.parseModelResponse(modelResponse, promptVersions);
        if (response.canvasXml() == null && response.commandType() == null) {
            modelResponse = modelClient.complete(prompt, RETRY_INSTRUCTION);
            response = responseParser.parseModelResponse(modelResponse, promptVersions);
        }
        return response;
    }

    private String effectiveUserMessage(AiChatDtos.Chat request) {
        Map<String, Object> context = request.getOrchestrationContext();
        Object original = context == null ? null : context.get("originalUserMessage");
        if (original == null && context != null && context.get("payload") instanceof Map<?, ?> payload) {
            original = payload.get("originalUserMessage");
        }
        if (original != null && !String.valueOf(original).isBlank()) {
            return String.valueOf(original);
        }
        return request.getMessage();
    }

    private String buildFieldRefinementPrompt(AiChatSession session,
                                              AiChatDtos.Chat request,
                                              List<Map<String, Object>> fields) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("shellCategory", session.getShellCategory());
        context.put("selectedFields", fields);
        context.put("orchestrationContext", sanitizedOrchestrationContext(request.getOrchestrationContext()));
        context.put("canvasGraph", canvasSnapshotService.toGraph(request.getCanvasSnapshot()));
        try {
            return """
                    你是 AI ETL 画布打磨器。用户已经确认字段，请将字段映射、过滤、规则判断、汇总和输出配置写回画布 JSON。
                    必须基于当前请求携带画布清洗后的 canvasGraph 修改，保留用户原有节点和连接关系。不要使用历史对话中的画布内容。
                    输出格式与画布 JSON 相同（```json 代码块，包含 canvas.cells 和 canvas.edges）；如果仍缺关键配置，返回 ask_clarification JSON。

                    上下文：
                    """ + objectMapper.writeValueAsString(context);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("AI 字段确认上下文序列化失败", error);
        }
    }

    private Map<String, Object> sanitizedOrchestrationContext(Map<String, Object> context) {
        if (context == null || context.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> sanitized = new LinkedHashMap<>();
        context.forEach((key, value) -> {
            if (isCanvasContextKey(key)) {
                return;
            }
            Object sanitizedValue = sanitizedContextValue(value);
            if (sanitizedValue != null) {
                sanitized.put(key, sanitizedValue);
            }
        });
        return sanitized;
    }

    @SuppressWarnings("unchecked")
    private Object sanitizedContextValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> sanitized = new LinkedHashMap<>();
            map.forEach((rawKey, rawValue) -> {
                String key = rawKey == null ? "" : String.valueOf(rawKey);
                if (isCanvasContextKey(key)) {
                    return;
                }
                Object sanitizedValue = sanitizedContextValue(rawValue);
                if (sanitizedValue != null) {
                    sanitized.put(key, sanitizedValue);
                }
            });
            return sanitized;
        }
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(this::sanitizedContextValue)
                    .filter(item -> item != null)
                    .toList();
        }
        if (value instanceof String text && looksLikeRawCanvas(text)) {
            return null;
        }
        return value;
    }

    private boolean isCanvasContextKey(String key) {
        String normalizedKey = key == null ? "" : key.toLowerCase();
        return normalizedKey.contains("canvassnapshot")
                || normalizedKey.contains("canvasxml")
                || normalizedKey.contains("mxgraph");
    }

    private boolean looksLikeRawCanvas(String text) {
        return text != null && (text.contains("<mxGraphModel") || text.contains("<mxCell"));
    }

    private List<Long> selectedFieldIds(AiChatDtos.Chat request) {
        Map<String, Object> context = request.getOrchestrationContext();
        if (context == null) {
            return List.of();
        }
        Object raw = context.get("selectedFieldMetadataIds");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(this::toLong)
                .filter(value -> value != null && value > 0)
                .distinct()
                .toList();
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private List<Map<String, Object>> loadFields(List<Long> fieldIds) {
        if (fieldIds.isEmpty()) {
            return List.of();
        }
        return fieldMetadataMapper.selectList(new LambdaQueryWrapper<FieldMetadata>()
                        .in(FieldMetadata::getId, fieldIds)
                        .eq(FieldMetadata::getStatus, "1")
                        .orderByAsc(FieldMetadata::getTableMetadataId)
                        .orderByAsc(FieldMetadata::getOrdinalPosition))
                .stream()
                .map(field -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("tableMetadataId", field.getTableMetadataId());
                    item.put("fieldMetadataId", field.getId());
                    item.put("fieldName", field.getFieldName());
                    item.put("fieldComment", field.getFieldComment());
                    item.put("fieldType", field.getFieldType());
                    item.put("primaryKey", field.getPrimaryKey());
                    item.put("foreignKey", field.getForeignKey());
                    return item;
                })
                .toList();
    }
}
