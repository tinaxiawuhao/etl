package com.nxin.framework.service.ai.capability;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.service.ai.ComponentFormSchemaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Component
public class FormSuggestPatchTool implements AiCapabilityTool {
    @Autowired
    private ComponentFormSchemaService componentFormSchemaService;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "form.suggest_patch",
                """
                为当前节点组件表单的一个或少量字段生成可应用的修改建议（node_form_suggestion）。suggestions[].targetPath 指向当前组件 form_schema/propertyPaths 中存在的 formJsonPath。

                参数：
                - targetPath：当前组件支持的 formJsonPath，例如 $.rowLimit。优先来自 form_schema/propertyPaths，不要填写不存在的路径。
                - displayName：用户提到的表单配置名，例如 记录限制数、并行数、变量替换。
                - value：用户希望设置的新值，类型应匹配目标字段（number/boolean/string）。
                - reason：一句话说明为什么建议修改这个表单字段。

                边界：只生成表单修改建议；不直接保存表单、不执行 SQL、不修改其他节点、不生成画布。无法确定 targetPath 或 value 时返回澄清说明，不强行映射不确定的中文标签。
                """,
                Map.of(
                        "targetPath", "当前组件支持的 formJsonPath，例如 $.rowLimit。优先来自 form_schema/propertyPaths；不要填写不存在的路径。",
                        "displayName", "用户提到的表单配置名，例如 记录限制数、并行数、变量替换。",
                        "value", "用户希望设置的新值，类型应匹配目标字段，例如 10、true、\"读取源数据\"。",
                        "reason", "一句话说明为什么建议修改这个表单字段。"
                ),
                AiToolMetadata.of("NODE_FORM", "form", "SUGGEST_PATCH", List.of("CURRENT_COMPONENT"), List.of("FORM_SCHEMA_PATH"), false, false, 60, List.of("修改当前组件表单字段、开关、输入框或下拉值时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return !componentType(context).isBlank();
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        String componentType = componentType(context);
        String targetPath = normalizePath(firstString(
                call.arguments().get("targetPath"),
                call.arguments().get("formJsonPath"),
                call.arguments().get("path")
        ));
        Object value = call.arguments().get("value");
        String displayName = firstString(call.arguments().get("displayName"), call.arguments().get("fieldLabel"));

        if (componentType.isBlank()) {
            return emptySuggestion("当前节点缺少组件类型，无法判断可修改的表单字段。");
        }
        List<Map<String, Object>> propertyPaths = propertyPaths(componentType);
        Optional<Map<String, Object>> matched = findProperty(propertyPaths, targetPath, displayName);
        if (matched.isEmpty()) {
            return emptySuggestion("我还不能确定要修改当前表单里的哪个字段。请直接说明字段名称或配置项。");
        }
        String resolvedPath = String.valueOf(matched.get().get("formJsonPath"));
        if (value == null) {
            return emptySuggestion("我已经识别到要修改 `" + labelOf(matched.get()) + "`，但还缺少目标值。请告诉我要改成什么值。");
        }
        Object normalizedValue = normalizeValue(value, matched.get());
        String title = "修改" + labelOf(matched.get());
        String explanation = firstNonBlank(
                firstString(call.arguments().get("reason")),
                "根据用户要求，将当前组件表单的 `" + labelOf(matched.get()) + "` 修改为 `" + normalizedValue + "`。"
        );
        Map<String, Object> payload = new LinkedHashMap<>();
        // 单个建议项的 explanation 留空：顶层 payload.explanation 已是整体说明，
        // item.explanation 再放同一字符串会让前端在卡片标题下和卡片项内重复渲染。
        payload.put("suggestions", List.of(new FormSuggestionResult.Item(
                title,
                resolvedPath,
                normalizedValue,
                "",
                call.confidence()
        )));
        payload.put("explanation", explanation);
        payload.put("confidence", call.confidence());
        payload.put("hasMetadata", false);
        // text 留空：explanation 由 formSuggestion 卡片承载，避免对话气泡与卡片重复显示同一段文字。
        return AiToolResult.formSuggestion("", payload);
    }

    private AiToolResult emptySuggestion(String explanation) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("suggestions", List.of());
        payload.put("explanation", explanation);
        payload.put("confidence", 0.0);
        payload.put("hasMetadata", false);
        // text 留空：explanation 由 formSuggestion 卡片承载，避免对话气泡与卡片重复显示同一段文字。
        return AiToolResult.formSuggestion("", payload);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyPaths(String componentType) {
        Map<String, Map<String, Object>> schemas = componentFormSchemaService.schemaMapByComponentTypes(List.of(componentType));
        Object paths = schemas.getOrDefault(componentType, Map.of()).get("propertyPaths");
        if (paths instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }

    private Optional<Map<String, Object>> findProperty(List<Map<String, Object>> properties,
                                                       String targetPath,
                                                       String displayName) {
        if (targetPath != null && !targetPath.isBlank()) {
            Optional<Map<String, Object>> byPath = properties.stream()
                    .filter(item -> targetPath.equals(String.valueOf(item.get("formJsonPath"))))
                    .findFirst();
            if (byPath.isPresent()) {
                return byPath;
            }
        }
        if (displayName == null || displayName.isBlank()) {
            return Optional.empty();
        }
        return properties.stream()
                .filter(item -> Objects.equals(displayName, String.valueOf(item.get("displayName")))
                        || Objects.equals(displayName, String.valueOf(item.get("fieldName"))))
                .findFirst();
    }

    private Object normalizeValue(Object value, Map<String, Object> property) {
        String fieldType = String.valueOf(property.getOrDefault("fieldType", ""));
        if ("number".equalsIgnoreCase(fieldType)) {
            if (value instanceof Number number) {
                return number;
            }
            try {
                String text = String.valueOf(value).trim();
                return text.contains(".") ? Double.parseDouble(text) : Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return value;
            }
        }
        if ("boolean".equalsIgnoreCase(fieldType)) {
            if (value instanceof Boolean bool) {
                return bool;
            }
            String text = String.valueOf(value).trim();
            if ("true".equalsIgnoreCase(text) || "是".equals(text) || "开启".equals(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text) || "否".equals(text) || "关闭".equals(text)) {
                return false;
            }
        }
        return value;
    }

    private String componentType(AiToolContext context) {
        Object type = context.nodeContext().get("componentType");
        if (type == null && context.session() != null) {
            return nullSafe(context.session().getComponentType());
        }
        return nullSafe(type);
    }

    private String labelOf(Map<String, Object> property) {
        String displayName = firstString(property.get("displayName"));
        return displayName == null || displayName.isBlank()
                ? String.valueOf(property.get("fieldName"))
                : displayName;
    }

    private String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        String text = path.trim();
        return text.startsWith("$.") ? text : "$." + text;
    }

    private String firstNonBlank(String primary, String fallback) {
        return primary == null || primary.isBlank() ? fallback : primary;
    }

    private String firstString(Object... values) {
        for (Object value : values) {
            String text = nullSafe(value);
            if (!text.isBlank()) {
                return text;
            }
        }
        return null;
    }

    private String nullSafe(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
