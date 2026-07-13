package com.nxin.framework.service.ai.capability;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.service.ai.AiScopeResolver;
import com.nxin.framework.service.ai.ComponentFormSchemaService;
import com.nxin.framework.service.ai.AiIrAuditTrailService;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import com.nxin.framework.service.ai.validation.AiSuggestionValidationContext;
import com.nxin.framework.service.ai.validation.AiSuggestionValidationService;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiCapabilityRegistry {
    private static final Logger log = LoggerFactory.getLogger(AiCapabilityRegistry.class);
    private final Map<String, AiCapabilityTool> tools;
    @Autowired(required = false)
    private ComponentFormSchemaService componentFormSchemaService;
    @Autowired(required = false)
    private AiSuggestionValidationService suggestionValidationService;
    @Autowired(required = false)
    private AiIrAuditTrailService auditTrailService;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    public AiCapabilityRegistry(@Autowired(required = false) List<AiCapabilityTool> tools) {
        Map<String, AiCapabilityTool> registered = new LinkedHashMap<>();
        for (AiCapabilityTool tool : tools == null ? List.<AiCapabilityTool>of() : tools) {
            registered.put(tool.definition().name(), tool);
        }
        this.tools = Map.copyOf(registered);
    }

    public List<AiToolDefinition> definitions(AiToolContext context) {
        boolean nodeScope = AiScopeResolver.isNodeScopedBySession(context);
        List<AiToolDefinition> definitions = tools.values().stream()
                .filter(tool -> tool.supports(context))
                .filter(tool -> tool.definition().metadata() == null
                        || tool.definition().metadata().exposedInScope(nodeScope))
                .map(AiCapabilityTool::definition)
                .toList();
        log.info("AI能力 definitions requestId={}, nodeScope={}, componentType={}, definitions={}",
                requestId(context), nodeScope, componentType(context),
                definitions.stream().map(AiToolDefinition::name).toList());
        return definitions;
    }

    private String componentType(AiToolContext context) {
        if (context == null) {
            return "";
        }
        Object value = context.nodeContext().get("componentType");
        if (value == null && context.session() != null) {
            value = context.session().getComponentType();
        }
        return value == null ? "" : String.valueOf(value);
    }

    public AiToolResult execute(AiToolCall call, AiToolContext context) {
        AiCapabilityTool tool = tools.get(call.tool());
        if (tool == null || !tool.supports(context)) {
            log.warn("AI能力工具不可用 requestId={}, tool={}, registered={}",
                    requestId(context), call.tool(), tools.keySet());
            return AiToolResult.text("当前场景不支持该 AI 能力：" + call.tool());
        }
        AiToolMetadata metadata = tool.definition().metadata();
        if (metadata != null && !metadata.exposedInScope(AiScopeResolver.isNodeScopedBySession(context))) {
            log.warn("AI能力工具 scope 校验拒绝 requestId={}, tool={}, sessionScope={}",
                    requestId(context), call.tool(),
                    AiScopeResolver.isNodeScopedBySession(context) ? "node" : "global");
            return AiToolResult.text("该工具仅限节点 AI 使用，全局 AI 不可调用：" + call.tool());
        }
        log.info("AI能力工具执行开始 requestId={}, tool={}, confidence={}, reason={}",
                requestId(context), call.tool(), call.confidence(), call.reason());
        AiToolResult result = validate(tool.execute(context, call), context);
        recordToolExecutionResult(call, context, result);
        log.info("AI能力工具执行完成 requestId={}, tool={}, resultType={}, text={}",
                requestId(context), call.tool(), result.type(), abbreviate(result.text(), 500));
        return result;
    }

    private void recordToolExecutionResult(AiToolCall call, AiToolContext context, AiToolResult result) {
        if (auditTrailService == null || call == null || result == null) {
            return;
        }
        Map<String, Object> artifact = new LinkedHashMap<>();
        artifact.put("toolName", call.tool());
        artifact.put("confidence", call.confidence());
        artifact.put("reason", call.reason());
        artifact.put("resultType", result.type() == null ? "" : result.type().name());
        artifact.put("applicable", result.applicable());
        artifact.put("readOnly", result.readOnly());
        artifact.put("text", abbreviate(result.text(), 500));
        Map<String, Object> payload = result.payload() == null ? Map.of() : result.payload();
        artifact.put("payloadKeys", new ArrayList<>(payload.keySet()));
        artifact.put("applyMode", stringValue(payload.get("applyMode")));
        auditTrailService.record(context, call.tool(), "tool_execution_result", artifact);
    }

    private AiToolResult validate(AiToolResult result, AiToolContext context) {
        if (result == null
                || result.type() != AiToolResult.Type.FORM_SUGGESTION
                || result.payload() == null
                || result.payload().isEmpty()) {
            return result;
        }
        if (suggestionValidationService == null) {
            Map<String, Object> payload = new LinkedHashMap<>(result.payload());
            applyClarificationMetadata(payload);
            applyRiskMetadata(payload, componentType(context));
            return AiToolResult.formSuggestion(result.text(), payload);
        }
        FormSuggestionResult raw = toFormSuggestionResult(result.payload());
        FormSuggestionResult validated = suggestionValidationService.validate(raw, validationContext(context, result.payload()));
        Map<String, Object> payload = new LinkedHashMap<>(result.payload());
        payload.put("suggestions", validated.getSuggestions() == null ? List.of() : validated.getSuggestions());
        payload.put("explanation", validated.getExplanation());
        payload.put("confidence", validated.getConfidence());
        payload.put("hasMetadata", validated.isHasMetadata());
        applyClarificationMetadata(payload);
        applyRiskMetadata(payload, componentType(context));
        // text 保留原 result.text()（工具已设为空）：explanation 由 formSuggestion 卡片承载，
        // 避免对话气泡与卡片重复显示同一段文字。
        return AiToolResult.formSuggestion(result.text(), payload);
    }

    private void applyClarificationMetadata(Map<String, Object> payload) {
        if (!isEmptySuggestions(payload)) {
            return;
        }
        String explanation = stringValue(payload.get("explanation"));
        payload.put("emptySuggestion", true);
        payload.put("clarificationRequired", true);
        payload.put("clarificationMessage", explanation == null || explanation.isBlank()
                ? "我还不能确定要修改的配置，请补充更明确的信息。"
                : explanation.trim());
    }

    private boolean isEmptySuggestions(Map<String, Object> payload) {
        Object rawSuggestions = payload.get("suggestions");
        if (rawSuggestions == null) {
            return true;
        }
        return rawSuggestions instanceof Collection<?> suggestions && suggestions.isEmpty();
    }

    private void applyRiskMetadata(Map<String, Object> payload, String componentType) {
        Risk risk = risk(payload, componentType);
        if (risk == null) {
            return;
        }
        payload.put("riskLevel", risk.level());
        payload.put("requiresConfirmation", true);
        payload.put("riskReason", risk.reason());
    }

    private Risk risk(Map<String, Object> payload, String componentType) {
        Map<String, Object> schema = componentSchema(componentType);
        Risk componentRisk = riskFromMetadata(firstPresent(
                schema.get("risk"),
                mapValue(schema.get("x-ai")).get("risk"),
                mapValue(schema.get("xAi")).get("risk"),
                mapValue(schema.get("ai")).get("risk")
        ));
        if (componentRisk != null) {
            return componentRisk;
        }
        Map<String, Object> formSchema = mapValue(schema.get("formSchema"));
        componentRisk = riskFromMetadata(firstPresent(
                mapValue(formSchema.get("x-ai")).get("risk"),
                mapValue(formSchema.get("xAi")).get("risk"),
                mapValue(formSchema.get("ai")).get("risk")
        ));
        if (componentRisk != null) {
            return componentRisk;
        }
        for (Object suggestion : suggestions(payload)) {
            String targetPath = suggestionTargetPath(suggestion);
            Object value = suggestionValue(suggestion);
            Risk risk = propertyRisk(targetPath, value, propertyPaths(schema));
            if (risk != null) {
                return risk;
            }
        }
        return null;
    }

    private Collection<?> suggestions(Map<String, Object> payload) {
        Object rawSuggestions = payload.get("suggestions");
        return rawSuggestions instanceof Collection<?> suggestions ? suggestions : List.of();
    }

    private String suggestionTargetPath(Object suggestion) {
        if (suggestion instanceof FormSuggestionResult.Item item) {
            return item.getTargetPath();
        }
        if (suggestion instanceof Map<?, ?> map) {
            return stringValue(map.get("targetPath"));
        }
        return null;
    }

    private Object suggestionValue(Object suggestion) {
        if (suggestion instanceof FormSuggestionResult.Item item) {
            return item.getValue();
        }
        if (suggestion instanceof Map<?, ?> map) {
            return map.get("value");
        }
        return null;
    }

    private Risk propertyRisk(String targetPath, Object value, List<Map<String, Object>> propertyPaths) {
        if (targetPath == null || targetPath.isBlank()) {
            return null;
        }
        for (Map<String, Object> property : propertyPaths) {
            if (!targetPath.equals(stringValue(property.get("formJsonPath")))) {
                continue;
            }
            Map<String, Object> constraints = mapValue(property.get("constraints"));
            Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
            Risk risk = riskFromMetadata(firstPresent(ai.get("risk"), constraints.get("risk")));
            if (risk == null || !matchesRiskCondition(ai, value)) {
                return null;
            }
            return risk;
        }
        return null;
    }

    private boolean matchesRiskCondition(Map<String, Object> ai, Object value) {
        Object expected = firstPresent(ai.get("riskWhenValue"), ai.get("risk_when_value"), ai.get("whenValue"), ai.get("when_value"));
        return expected == null || valuesEqual(expected, value);
    }

    private boolean valuesEqual(Object expected, Object actual) {
        if (expected instanceof Boolean || actual instanceof Boolean) {
            return booleanValue(expected) == booleanValue(actual);
        }
        return stringValue(expected).equals(stringValue(actual));
    }

    private Risk riskFromMetadata(Object value) {
        Map<String, Object> risk = mapValue(value);
        if (risk.isEmpty()) {
            return null;
        }
        String level = firstNonBlank(
                stringValue(risk.get("level")),
                stringValue(risk.get("riskLevel")),
                stringValue(risk.get("risk_level"))
        );
        String reason = firstNonBlank(
                stringValue(risk.get("reason")),
                stringValue(risk.get("riskReason")),
                stringValue(risk.get("risk_reason"))
        );
        boolean requiresConfirmation = booleanValue(firstPresent(
                risk.get("requiresConfirmation"),
                risk.get("requires_confirmation"),
                risk.get("confirmationRequired"),
                risk.get("confirmation_required")
        ));
        if (level == null || level.isBlank() || !requiresConfirmation) {
            return null;
        }
        return new Risk(level, reason == null || reason.isBlank()
                ? "该配置建议被组件 metadata 标记为需要用户确认。"
                : reason);
    }

    private AiSuggestionValidationContext validationContext(AiToolContext context, Map<String, Object> payload) {
        String componentType = componentType(context);
        return new AiSuggestionValidationContext(
                componentType,
                RuntimeFactBindings.longFact(runtimeFactResolver, context, "datasource"),
                tables(payload),
                fields(payload),
                propertyPaths(componentType),
                sourceFields(context),
                stepReferences(context)
        );
    }

    @SuppressWarnings("unchecked")
    private FormSuggestionResult toFormSuggestionResult(Map<String, Object> payload) {
        Object rawSuggestions = payload.get("suggestions");
        List<FormSuggestionResult.Item> suggestions = new ArrayList<>();
        if (rawSuggestions instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item instanceof FormSuggestionResult.Item typed) {
                    suggestions.add(typed);
                    continue;
                }
                if (item instanceof Map<?, ?> map) {
                    suggestions.add(new FormSuggestionResult.Item(
                            stringValue(map.get("title")),
                            stringValue(map.get("targetPath")),
                            map.get("value"),
                            stringValue(map.get("explanation")),
                            doubleValue(map.get("confidence"))
                    ));
                }
            }
        }
        return new FormSuggestionResult(
                suggestions,
                stringValue(payload.get("explanation")),
                doubleValue(payload.get("confidence")),
                booleanValue(payload.get("hasMetadata"))
        );
    }

    @SuppressWarnings("unchecked")
    private List<TableMetadata> tables(Map<String, Object> payload) {
        Object rawTables = payload.get("tables");
        if (!(rawTables instanceof Collection<?> collection)) {
            return List.of();
        }
        List<TableMetadata> result = new ArrayList<>();
        for (Object item : collection) {
            if (item instanceof TableMetadata table) {
                result.add(table);
                continue;
            }
            if (item instanceof Map<?, ?> map) {
                TableMetadata table = new TableMetadata();
                table.setId(longValue(map.get("id")));
                table.setDatasourceId(longValue(map.get("datasourceId")));
                table.setSchemaName(stringValue(map.get("schemaName")));
                table.setTableName(stringValue(map.get("tableName")));
                result.add(table);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<FieldMetadata> fields(Map<String, Object> payload) {
        Object rawFields = payload.get("fields");
        if (!(rawFields instanceof Collection<?> collection)) {
            return List.of();
        }
        List<FieldMetadata> result = new ArrayList<>();
        for (Object item : collection) {
            if (item instanceof FieldMetadata field) {
                result.add(field);
                continue;
            }
            if (item instanceof Map<?, ?> map) {
                FieldMetadata field = new FieldMetadata();
                field.setTableMetadataId(longValue(map.get("tableMetadataId")));
                field.setFieldName(stringValue(map.get("fieldName")));
                result.add(field);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyPaths(String componentType) {
        return propertyPaths(componentSchema(componentType));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyPaths(Map<String, Object> schema) {
        Object paths = schema.get("propertyPaths");
        if (paths instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }

    private Map<String, Object> componentSchema(String componentType) {
        if (componentFormSchemaService == null || componentType == null || componentType.isBlank()) {
            return Map.of();
        }
        Map<String, Map<String, Object>> schemas = componentFormSchemaService.schemaMapByComponentTypes(List.of(componentType));
        return schemas.getOrDefault(componentType, Map.of());
    }

    private List<String> sourceFields(AiToolContext context) {
        if (context == null || context.nodeContext() == null || context.nodeContext().isEmpty()) {
            return List.of();
        }
        List<String> fields = new ArrayList<>();
        collectFieldNames(context.nodeContext().get("sourceFields"), fields);
        collectFieldNames(context.nodeContext().get("upstreamFields"), fields);
        collectFieldNames(context.nodeContext().get("inputFields"), fields);
        collectFieldNames(context.nodeContext().get("streamFields"), fields);
        return fields.stream()
                .filter(name -> name != null && !name.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    private List<String> stepReferences(AiToolContext context) {
        if (context == null || context.nodeContext() == null || context.nodeContext().isEmpty()) {
            return List.of();
        }
        List<String> steps = new ArrayList<>();
        collectStepNames(context.nodeContext().get("steps"), steps);
        collectStepNames(context.nodeContext().get("stepReferences"), steps);
        collectStepNames(context.nodeContext().get("downstreamSteps"), steps);
        collectStepNames(context.nodeContext().get("upstreamSteps"), steps);
        collectStepNames(context.nodeContext().get("canvasSteps"), steps);
        return steps.stream()
                .filter(name -> name != null && !name.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    private void collectStepNames(Object value, List<String> target) {
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                collectStepNames(item, target);
            }
            return;
        }
        if (value instanceof Map<?, ?> map) {
            addStepName(target, map.get("id"));
            addStepName(target, map.get("name"));
            addStepName(target, map.get("step"));
            addStepName(target, map.get("label"));
            addStepName(target, map.get("stepName"));
            return;
        }
        addStepName(target, value);
    }

    private void addStepName(List<String> target, Object value) {
        String text = stringValue(value);
        if (text != null && !text.isBlank()) {
            target.add(text);
        }
    }

    private void collectFieldNames(Object value, List<String> target) {
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                collectFieldNames(item, target);
            }
            return;
        }
        if (value instanceof Map<?, ?> map) {
            String name = firstNonBlank(
                    stringValue(map.get("fieldName")),
                    stringValue(map.get("name")),
                    stringValue(map.get("field")),
                    stringValue(map.get("source"))
            );
            if (name != null && !name.isBlank()) {
                target.add(name);
            }
            return;
        }
        String name = stringValue(value);
        if (name != null && !name.isBlank()) {
            target.add(name);
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String requestId(AiToolContext context) {
        return context == null || context.request() == null ? "" : context.request().getRequestId();
    }

    private String abbreviate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength) + "...";
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return (Map<String, Object>) map;
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private Double doubleValue(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return 0.0;
            }
        }
        return 0.0;
    }

    private boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value instanceof String text && Boolean.parseBoolean(text);
    }

    private Long longValue(Object value) {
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

    private record Risk(String level, String reason) {
    }
}
