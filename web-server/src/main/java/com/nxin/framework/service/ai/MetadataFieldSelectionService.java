package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class MetadataFieldSelectionService {
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");
    private static final Set<String> ALLOWED_FILTER_OPERATORS = Set.of("=", ">", ">=", "<", "<=", "<>", "IN", "LIKE");

    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;

    public FieldSelection selectField(List<FieldMetadata> fields, FieldUsage usage, String... contextTexts) {
        if (fields == null || fields.isEmpty() || usage == null) {
            return FieldSelection.empty();
        }
        QueryFieldBinding binding = bindQuery(null, fields, join(contextTexts));
        FieldMetadata field = switch (usage) {
            case GROUP_BY -> binding.groupBy();
            case MEASURE -> binding.measure();
        };
        if (field == null) {
            return FieldSelection.empty();
        }
        return new FieldSelection(field, confidenceScore(binding.confidence(field.getFieldName())), binding.reason());
    }

    public QueryFieldBinding bindQuery(TableMetadata table,
                                       List<FieldMetadata> fields,
                                       String userGoal) {
        if (fields == null || fields.isEmpty()) {
            return QueryFieldBinding.unresolved("当前表没有可用于绑定的字段元数据。");
        }
        if (modelClient == null) {
            return QueryFieldBinding.unresolved("字段语义绑定需要模型能力，当前模型服务不可用。");
        }
        try {
            String modelResponse = modelClient.complete(bindingPrompt(), bindingContext(table, fields, userGoal), "metadata_field_binding");
            return validateBinding(parse(modelResponse), fields);
        } catch (RuntimeException error) {
            return QueryFieldBinding.unresolved("字段语义绑定失败：" + error.getMessage());
        }
    }

    public AiAssistantService.AiResponse selectFields(AiChatDtos.Chat request) {
        List<Long> tableIds = selectedTableIds(request);
        if (tableIds.isEmpty()) {
            return new AiAssistantService.AiResponse(
                    "请先选择要使用的数据表。",
                    "ask_clarification",
                    Map.of(
                            "question", "请先选择要使用的数据表。",
                            "reason", "字段匹配必须基于已确认的数据表。",
                            "memoryType", "table_selection",
                            "options", List.of()
                    ),
                    null
            );
        }
        List<Map<String, Object>> fields = loadFields(tableIds);
        String userMessage = effectiveUserMessage(request);
        String modelResponse = modelClient.complete(buildPrompt(request, tableIds, fields, userMessage), userMessage);
        Map<String, Object> payload = parse(modelResponse);
        Object type = payload.remove("type");
        if ("ask_clarification".equals(type)) {
            return new AiAssistantService.AiResponse(textOf(payload.get("reason")), "ask_clarification", payload, null);
        }
        if (!"select_metadata_fields".equals(type)) {
            payload = fallbackPayload(tableIds, fields);
        }
        return new AiAssistantService.AiResponse(
                textOf(payload.get("reason")),
                "select_metadata_fields",
                payload,
                null
        );
    }

    private List<Long> selectedTableIds(AiChatDtos.Chat request) {
        Map<String, Object> context = request.getOrchestrationContext();
        if (context == null) {
            return List.of();
        }
        Object raw = context.getOrDefault("selectedTableMetadataIds", context.get("tableMetadataIds"));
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

    private List<Map<String, Object>> loadFields(List<Long> tableIds) {
        return fieldMetadataMapper.selectList(new LambdaQueryWrapper<FieldMetadata>()
                        .in(FieldMetadata::getTableMetadataId, tableIds)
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
                    item.put("nullable", field.getNullable());
                    return item;
                })
                .toList();
    }

    private String buildPrompt(AiChatDtos.Chat request,
                               List<Long> tableIds,
                               List<Map<String, Object>> fields,
                               String userMessage) {
        try {
            return """
                    你是数据字段语义匹配器。请根据用户自然语言和已选表字段，匹配查询字段、过滤字段、规则判断字段、汇总字段、输出字段。
                    必须只返回 JSON。

                    返回：
                    {"type":"select_metadata_fields","reason":"...","tableMetadataIds":[1],"fieldGroups":[{"usage":"filter","fields":[字段对象]}]}

                    无法确定时返回 ask_clarification JSON。
                    """ + PromptFragments.NO_FABRICATION + """

                    已选表字段：
                    """ + objectMapper.writeValueAsString(metadataContext(request, userMessage, tableIds, fields));
        } catch (Exception error) {
            throw new IllegalStateException("字段元数据匹配上下文序列化失败", error);
        }
    }

    private String bindingPrompt() {
        return """
                你是字段语义绑定器。根据用户目标、表元数据和字段注释，判断哪些真实字段承担哪些角色。
                不要使用预设业务词表，不要输出自然语言解释。

                只返回 JSON：
                {
                  "type": "field_binding",
                  "operation": "aggregate|select|filter|unknown",
                  "reason": "一句话说明整体绑定依据",
                  "bindings": [
                    {
                      "role": "group_by|measure|select|filter",
                      "fieldName": "真实字段名",
                      "aggregation": "sum|count|avg|min|max|none",
                      "confidence": 0.0,
                      "reason": "为什么该字段承担这个角色"
                    }
                  ],
                  "filters": [
                    {
                      "fieldName": "真实字段名",
                      "operator": "=|>|>=|<|<=|<>|IN|LIKE",
                      "value": "过滤值",
                      "reason": "为什么需要该过滤"
                    }
                  ],
                  "ambiguities": [
                    {"role": "group_by|measure|select|filter", "reason": "无法唯一判断的原因", "candidates": ["field_a", "field_b"]}
                  ]
                }

                如果无法确定必要绑定，返回 type=field_binding，缺失 bindings，并在 ambiguities 中说明。
                """;
    }

    private String bindingContext(TableMetadata table,
                                  List<FieldMetadata> fields,
                                  String userGoal) {
        try {
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("userGoal", userGoal == null ? "" : userGoal);
            context.put("table", table == null ? Map.of() : Map.of(
                    "tableName", textOf(table.getTableName()),
                    "tableComment", textOf(table.getTableComment())
            ));
            context.put("fields", fields.stream().map(this::fieldContext).toList());
            return mapper().writeValueAsString(context);
        } catch (Exception error) {
            throw new IllegalStateException("字段语义绑定上下文序列化失败", error);
        }
    }

    private Map<String, Object> fieldContext(FieldMetadata field) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("fieldName", field.getFieldName());
        item.put("fieldComment", field.getFieldComment());
        item.put("fieldType", field.getFieldType());
        item.put("primaryKey", field.getPrimaryKey());
        item.put("foreignKey", field.getForeignKey());
        item.put("nullable", field.getNullable());
        return item;
    }

    private QueryFieldBinding validateBinding(Map<String, Object> payload,
                                              List<FieldMetadata> fields) {
        if (!"field_binding".equals(textOf(payload.get("type")))) {
            return QueryFieldBinding.unresolved("模型没有返回有效字段绑定结果。");
        }
        Map<String, FieldMetadata> fieldByName = new LinkedHashMap<>();
        for (FieldMetadata field : fields) {
            if (field.getFieldName() != null && !field.getFieldName().isBlank()) {
                fieldByName.put(field.getFieldName(), field);
            }
        }
        List<String> ambiguities = ambiguityReasons(payload.get("ambiguities"));
        List<QueryFilter> filters = validatedFilters(payload.get("filters"), fieldByName);
        FieldMetadata groupBy = null;
        FieldMetadata measure = null;
        String aggregation = null;
        Map<String, Double> confidenceByField = new LinkedHashMap<>();
        for (Map<String, Object> binding : objectList(payload.get("bindings"))) {
            String role = textOf(binding.get("role"));
            String fieldName = textOf(binding.get("fieldName"));
            FieldMetadata field = fieldByName.get(fieldName);
            if (field == null) {
                ambiguities.add("字段 `" + fieldName + "` 不存在于当前表元数据。");
                continue;
            }
            double confidence = doubleValue(binding.get("confidence"));
            confidenceByField.put(fieldName, confidence);
            if ("group_by".equals(role) && groupBy == null) {
                groupBy = field;
            } else if ("measure".equals(role) && measure == null) {
                if (!isAggregatable(field)) {
                    ambiguities.add("字段 `" + fieldName + "` 类型不是可聚合数值类型。");
                    continue;
                }
                measure = field;
                String rawAggregation = textOf(binding.get("aggregation"));
                aggregation = normalizeAggregation(rawAggregation);
            }
        }
        if (groupBy == null) {
            ambiguities.add("缺少分组字段绑定。");
        }
        if (measure == null) {
            ambiguities.add("缺少度量字段绑定。");
        }
        if (groupBy == null || measure == null || !ambiguities.isEmpty()) {
            return new QueryFieldBinding(groupBy, measure, aggregation, filters, confidenceByField,
                    textOf(payload.get("reason")), false, String.join("；", distinct(ambiguities)));
        }
        return new QueryFieldBinding(groupBy, measure, aggregation, filters, confidenceByField,
                textOf(payload.get("reason")), true, "");
    }

    private String normalizeAggregation(String value) {
        if (value == null || value.isBlank()) {
            return "sum";
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        return switch (normalized) {
            case "sum", "count", "avg", "min", "max" -> normalized;
            case "none", "no_aggregation" -> "sum";
            default -> "sum";
        };
    }

    private List<QueryFilter> validatedFilters(Object rawFilters, Map<String, FieldMetadata> fieldByName) {
        List<QueryFilter> filters = new ArrayList<>();
        for (Map<String, Object> raw : objectList(rawFilters)) {
            String fieldName = textOf(raw.get("fieldName"));
            if (!fieldByName.containsKey(fieldName)) {
                continue;
            }
            String operator = textOf(raw.get("operator"));
            String value = textOf(raw.get("value"));
            if (!ALLOWED_FILTER_OPERATORS.contains(operator.toUpperCase()) || value.isBlank()) {
                continue;
            }
            filters.add(new QueryFilter(fieldName, operator.toUpperCase(), value, textOf(raw.get("reason"))));
        }
        return filters;
    }

    private boolean isAggregatable(FieldMetadata field) {
        String type = textOf(field.getFieldType()).toLowerCase();
        if (type.isBlank()) {
            return true;
        }
        return type.contains("int")
                || type.contains("decimal")
                || type.contains("numeric")
                || type.contains("number")
                || type.contains("double")
                || type.contains("float")
                || type.contains("real")
                || type.contains(BigDecimal.class.getSimpleName().toLowerCase())
                || type.contains(BigInteger.class.getSimpleName().toLowerCase());
    }

    private List<String> ambiguityReasons(Object rawAmbiguities) {
        return objectList(rawAmbiguities).stream()
                .map(item -> textOf(item.get("reason")))
                .filter(text -> !text.isBlank())
                .toList();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> objectList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .toList();
    }

    private List<String> distinct(List<String> values) {
        Set<String> seen = new HashSet<>();
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .filter(seen::add)
                .toList();
    }

    private int confidenceScore(double confidence) {
        if (confidence <= 0) {
            return 0;
        }
        return (int) Math.round(Math.min(confidence, 1.0) * 100);
    }

    private double doubleValue(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        String text = textOf(value);
        if (text.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private Map<String, Object> metadataContext(AiChatDtos.Chat request,
                                                String userMessage,
                                                List<Long> tableIds,
                                                List<Map<String, Object>> fields) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("userIntent", userMessage);
        context.put("flowPlan", contextValue(request, "flowPlan"));
        context.put("tableMetadataIds", tableIds);
        context.put("fields", fields);
        return context;
    }

    private String effectiveUserMessage(AiChatDtos.Chat request) {
        Object original = contextValue(request, "originalUserMessage");
        if (original != null && !String.valueOf(original).isBlank()) {
            return String.valueOf(original);
        }
        return request.getMessage();
    }

    private Object contextValue(AiChatDtos.Chat request, String key) {
        Map<String, Object> context = request.getOrchestrationContext();
        if (context == null) {
            return null;
        }
        Object value = context.get(key);
        if (value != null) {
            return value;
        }
        Object payload = context.get("payload");
        if (payload instanceof Map<?, ?> payloadMap) {
            return payloadMap.get(key);
        }
        return null;
    }

    private Map<String, Object> parse(String modelResponse) {
        try {
            return mapper().readValue(extractJson(modelResponse), new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception error) {
            return new LinkedHashMap<>();
        }
    }

    private String extractJson(String modelResponse) {
        if (modelResponse == null || modelResponse.isBlank()) {
            return "{}";
        }
        var matcher = JSON_CODE_BLOCK.matcher(modelResponse);
        return matcher.find() ? matcher.group(1).trim() : modelResponse.trim();
    }

    private Map<String, Object> fallbackPayload(List<Long> tableIds, List<Map<String, Object>> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reason", "AI 未返回有效字段选择结果，先展示已选表字段供用户确认。");
        payload.put("tableMetadataIds", tableIds);
        payload.put("fieldGroups", List.of(Map.of("usage", "available", "fields", fields)));
        return payload;
    }

    private String textOf(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String join(String... values) {
        if (values == null) {
            return "";
        }
        return String.join(" ", values);
    }

    private ObjectMapper mapper() {
        if (objectMapper == null) {
            objectMapper = new ObjectMapper();
        }
        return objectMapper;
    }

    public enum FieldUsage {
        GROUP_BY,
        MEASURE
    }

    public record FieldSelection(FieldMetadata field, int score, String matchedBy) {
        private static FieldSelection empty() {
            return new FieldSelection(null, 0, "");
        }
    }

    public record QueryFilter(String fieldName, String operator, String value, String reason) {
    }

    public record QueryFieldBinding(FieldMetadata groupBy,
                                    FieldMetadata measure,
                                    String aggregation,
                                    List<QueryFilter> filters,
                                    Map<String, Double> confidenceByField,
                                    String reason,
                                    boolean resolved,
                                    String clarificationMessage) {
        private static QueryFieldBinding unresolved(String clarificationMessage) {
            return new QueryFieldBinding(null, null, null, List.of(), Map.of(), "", false, clarificationMessage);
        }

        double confidence(String fieldName) {
            return confidenceByField == null ? 0.0 : confidenceByField.getOrDefault(fieldName, 0.0);
        }
    }
}
