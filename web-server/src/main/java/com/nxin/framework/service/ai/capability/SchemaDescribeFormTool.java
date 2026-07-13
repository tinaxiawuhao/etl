package com.nxin.framework.service.ai.capability;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.ai.ComponentFormSchemaService;
import com.nxin.framework.service.kettle.options.KettleOptionCatalogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Component
public class SchemaDescribeFormTool implements AiCapabilityTool {
    @Autowired(required = false)
    private ComponentFormSchemaService componentFormSchemaService;
    @Autowired(required = false)
    private KettleOptionCatalogService kettleOptionCatalogService;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "schema.describe_form",
                """
                解释当前组件支持哪些可配置字段，或解释某个具体表单配置项的含义和用法。

                参数：
                - mode：可选。回答方式：fields=字段清单，property=解释单个配置项，usage=教用户如何使用当前组件。由意图解析阶段填写，Tool 不再根据自然语言关键词猜测。
                - targetPath：可选。要解释的表单 JSONPath，例如 $.rowLimit。
                - displayName：可选。用户提到的配置项显示名，例如 记录限制数。
                - fieldName：可选。要解释的字段名，例如 rowLimit。

                边界：只读 schema；不修改表单、不生成建议 patch。节点级会话只能解释当前打开的组件。组件类型不存在或找不到指定配置项时返回说明文本或当前组件可配置字段列表。
                """,
                Map.of(
                        "mode", "可选。回答方式：fields=字段清单，property=解释单个配置项，usage=教用户如何使用当前组件。由意图解析阶段填写，Tool 不再根据自然语言关键词猜测。",
                        "targetPath", "可选。要解释的表单 JSONPath，例如 $.rowLimit。",
                        "displayName", "可选。用户提到的配置项显示名，例如 记录限制数。",
                        "fieldName", "可选。要解释的字段名，例如 rowLimit。"
                ),
                AiToolMetadata.of("READ_ONLY", "schema", "DESCRIBE_FORM", List.of("CURRENT_COMPONENT"), List.of("TEXT"), false, false, 55, List.of("询问当前组件有哪些可配置表单字段时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return true;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        if (componentFormSchemaService == null) {
            return AiToolResult.text("表单 schema 服务不可用，暂时无法解释组件配置字段。");
        }
        Map<String, Object> arguments = call.arguments() == null ? Map.of() : call.arguments();
        String componentType = currentComponentType(context);
        if (componentType.isBlank()) {
            return AiToolResult.text("当前没有明确的组件类型，暂时无法解释表单结构。");
        }
        Map<String, Map<String, Object>> schemas = componentFormSchemaService.schemaMapByComponentTypes(List.of(componentType));
        Map<String, Object> envelope = schemas.get(componentType);
        if (envelope == null || envelope.isEmpty()) {
            return AiToolResult.text("没有找到组件 `" + componentType + "` 的表单 schema。");
        }
        String componentName = stringValue(envelope.get("componentName"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> paths = (List<Map<String, Object>>) envelope.getOrDefault("propertyPaths", List.of());
        if (paths.isEmpty()) {
            return AiToolResult.text("组件 `" + componentType + "` 暂时没有可解释的 propertyPaths。");
        }
        String description = stringValue(envelope.get("description"));
        String categoryName = stringValue(envelope.get("categoryName"));
        Optional<Map<String, Object>> targetProperty = findProperty(paths, arguments);
        if (targetProperty.isPresent()) {
            return AiToolResult.text(explainProperty(componentType, componentName, targetProperty.get()));
        }
        if ("usage".equalsIgnoreCase(stringValue(arguments.get("mode")))) {
            return AiToolResult.text(explainComponentUsage(componentType, componentName, description, categoryName, paths));
        }
        return AiToolResult.text(describePropertyList(componentType, componentName, paths));
    }

    private String currentComponentType(AiToolContext context) {
        if (context != null && context.session() != null) {
            String type = stringValue(context.session().getComponentType());
            if (!type.isBlank()) {
                return type;
            }
        }
        if (context != null && context.nodeContext() != null) {
            return stringValue(context.nodeContext().get("componentType"));
        }
        return "";
    }

    private String describePropertyList(String componentType,
                                        String componentName,
                                        List<Map<String, Object>> paths) {
        StringBuilder answer = new StringBuilder("组件 `").append(componentType).append("`");
        if (!componentName.isBlank()) {
            answer.append("（").append(componentName).append("）");
        }
        answer.append(" 当前可配置字段包括：\n\n");
        paths.stream().limit(20).forEach(item -> {
            String displayName = stringValue(item.get("displayName"));
            String path = stringValue(item.get("formJsonPath"));
            answer.append("- ").append(displayName.isBlank() ? path : displayName);
            String fieldType = stringValue(item.get("fieldType"));
            if (!fieldType.isBlank()) {
                answer.append("，类型 ").append(fieldType);
            }
            if (Boolean.TRUE.equals(item.get("required"))) {
                answer.append("，必填");
            }
            answer.append("\n");
        });
        answer.append("\n如果你想了解某个配置项是什么意思，可以直接问“某某配置怎么用”。如果需要我帮你配置，也可以告诉我你的目标或想法。");
        return answer.toString();
    }

    private String explainComponentUsage(String componentType,
                                         String componentName,
                                         String description,
                                         String categoryName,
                                         List<Map<String, Object>> paths) {
        String name = componentName.isBlank() ? componentType : componentName;
        StringBuilder answer = new StringBuilder();
        // 功能与使用场景（来自 component_meta.description）
        answer.append("「").append(name).append("」");
        if (!categoryName.isBlank()) {
            answer.append("（").append(categoryName).append(" 类）");
        }
        answer.append("\n\n");
        if (!description.isBlank()) {
            answer.append("功能说明：").append(description).append("\n\n");
        }
        answer.append("配置顺序：\n\n");
        answer.append("1. 先确定这个节点要产出什么结果。\n");
        answer.append("2. 再填写必填项和成组配置项。\n");
        answer.append("3. 最后补充类型、格式、开关、并行等运行参数。\n\n");
        // 按父级分组：form 级字段单独一组，子级字段按 parentDisplayName 分组
        List<Map<String, Object>> formLevelPaths = paths.stream()
                .filter(item -> stringValue(item.get("parentFormJsonPath")).isBlank())
                .toList();
        Map<String, List<Map<String, Object>>> groupedChildren = paths.stream()
                .filter(item -> !stringValue(item.get("parentFormJsonPath")).isBlank())
                .collect(java.util.stream.Collectors.groupingBy(
                        item -> stringValue(item.get("parentDisplayName")),
                        java.util.LinkedHashMap::new,
                        java.util.stream.Collectors.toList()));
        // 必填配置（仅 form 级）
        List<Map<String, Object>> requiredFormLevel = formLevelPaths.stream()
                .filter(item -> Boolean.TRUE.equals(item.get("required")))
                .toList();
        appendUsageSection(answer, "必填配置", requiredFormLevel);
        // 主要配置（form 级非必填）
        List<Map<String, Object>> primaryFormLevel = formLevelPaths.stream()
                .filter(item -> !Boolean.TRUE.equals(item.get("required")))
                .filter(item -> !stringValue(item.get("formJsonPath")).isBlank())
                .limit(10)
                .toList();
        appendUsageSection(answer, "主要配置", primaryFormLevel);
        // 成组配置（子级字段按父级分组展示，每组内一个字段一行）
        if (!groupedChildren.isEmpty()) {
            answer.append("成组配置：\n\n");
            groupedChildren.forEach((parentLabel, children) -> {
                answer.append("- ").append(parentLabel).append("：\n");
                // 同一组内按 displayName 去重，保留首次出现的字段
                java.util.Set<String> seen = new java.util.LinkedHashSet<>();
                for (Map<String, Object> child : children) {
                    String display = stringValue(child.get("displayName"));
                    if (seen.add(display)) {
                        answer.append("  - ").append(display);
                        Object optionValues = child.get("optionValues");
                        if (optionValues instanceof List<?> vals && !vals.isEmpty()) {
                            answer.append("（可选值：");
                            answer.append(vals.stream().map(String::valueOf).limit(6).collect(java.util.stream.Collectors.joining(" / ")));
                            if (vals.size() > 6) {
                                answer.append(" 等");
                            }
                            answer.append("）");
                        } else {
                            String example = stringValue(child.get("example"));
                            if (!example.isBlank()) {
                                answer.append("，例如 `").append(example).append("`");
                            }
                        }
                        String childDesc = firstString(child.get("description"), child.get("help"), child.get("comment"));
                        if (childDesc != null && !childDesc.isBlank()) {
                            answer.append("：").append(childDesc);
                        }
                        answer.append("\n");
                    }
                }
            });
            answer.append("\n");
        }
        answer.append("如果你告诉我上游字段和想得到的新结果，我可以按这些配置项给出可应用配置。");
        return answer.toString();
    }

    private List<Map<String, Object>> requiredPaths(List<Map<String, Object>> paths) {
        return paths.stream()
                .filter(item -> Boolean.TRUE.equals(item.get("required")))
                .toList();
    }

    private void appendUsageSection(StringBuilder answer,
                                    String title,
                                    List<Map<String, Object>> items) {
        if (items.isEmpty()) {
            return;
        }
        answer.append(title).append("：\n\n");
        items.forEach(item -> {
            answer.append("- ").append(label(item));
            String description = firstString(item.get("description"), item.get("help"), item.get("comment"));
            if (description != null && !description.isBlank()) {
                answer.append("：").append(description);
            }
            Object optionValues = item.get("optionValues");
            if (optionValues instanceof List<?> vals && !vals.isEmpty()) {
                answer.append("，可选值：");
                answer.append(vals.stream().map(String::valueOf).limit(6).collect(java.util.stream.Collectors.joining(" / ")));
                if (vals.size() > 6) {
                    answer.append(" 等");
                }
            } else {
                String example = stringValue(item.get("example"));
                if (!example.isBlank()) {
                    answer.append("，例如 `").append(example).append("`");
                }
            }
            answer.append("\n");
        });
        answer.append("\n");
    }

    private String label(Map<String, Object> item) {
        String displayName = stringValue(item.get("displayName"));
        String path = stringValue(item.get("formJsonPath"));
        return displayName.isBlank() ? path : displayName;
    }

    private Optional<Map<String, Object>> findProperty(List<Map<String, Object>> paths,
                                                       Map<String, Object> arguments) {
        String targetPath = normalizePath(firstString(
                arguments.get("targetPath"),
                arguments.get("formJsonPath"),
                arguments.get("path")
        ));
        String displayName = firstString(arguments.get("displayName"), arguments.get("label"));
        String fieldName = firstString(arguments.get("fieldName"), arguments.get("name"));
        if (targetPath == null && displayName == null && fieldName == null) {
            return Optional.empty();
        }
        return paths.stream()
                .filter(item -> matches(item, targetPath, displayName, fieldName))
                .findFirst();
    }

    private boolean matches(Map<String, Object> item,
                            String targetPath,
                            String displayName,
                            String fieldName) {
        return (targetPath != null && Objects.equals(targetPath, stringValue(item.get("formJsonPath"))))
                || (displayName != null && Objects.equals(displayName, stringValue(item.get("displayName"))))
                || (fieldName != null && Objects.equals(fieldName, stringValue(item.get("fieldName"))));
    }

    private String explainProperty(String componentType,
                                   String componentName,
                                   Map<String, Object> property) {
        String displayName = firstNonBlank(
                firstString(property.get("displayName")),
                firstString(property.get("fieldName"), property.get("formJsonPath"))
        );
        String path = stringValue(property.get("formJsonPath"));
        String fieldType = stringValue(property.get("fieldType"));
        String description = firstNonBlank(
                firstString(property.get("description"), property.get("help"), property.get("comment")),
                "这个配置项用于控制当前组件的一个运行或表单行为。具体取值要结合你的数据处理目标来定。"
        );
        StringBuilder answer = new StringBuilder();
        answer.append("`").append(displayName).append("` 是");
        if (!componentName.isBlank()) {
            answer.append("「").append(componentName).append("」");
        } else {
            answer.append("组件 `").append(componentType).append("`");
        }
        answer.append("里的一个表单配置。\n\n");
        answer.append("- 含义：").append(description).append("\n");
        if (!path.isBlank()) {
            answer.append("- 表单路径：`").append(path).append("`\n");
        }
        if (!fieldType.isBlank()) {
            answer.append("- 值类型：").append(fieldType).append("\n");
        }
        if (Boolean.TRUE.equals(property.get("required"))) {
            answer.append("- 是否必填：是，保存或运行前通常需要配置。\n");
        }
        answer.append("- 怎么用：先确定你希望这个节点达到什么效果，再给这个配置填对应的值；如果不确定，通常可以先保留默认值或告诉我你的处理目标。\n");
        appendOptionDescriptions(answer, property);
        answer.append("\n需要我帮你配置吗？如果需要，请告诉我你的想法，比如希望限制多少行、是否开启某个开关，或这个节点要完成什么业务目标。");
        return answer.toString();
    }

    @SuppressWarnings("unchecked")
    private void appendOptionDescriptions(StringBuilder answer, Map<String, Object> property) {
        Object optionKeysRaw = property.get("optionKeys");
        if (optionKeysRaw == null || kettleOptionCatalogService == null) {
            return;
        }
        List<String> optionKeys = (optionKeysRaw instanceof List<?> list)
                ? list.stream().map(String::valueOf).toList()
                : List.of(String.valueOf(optionKeysRaw));
        if (optionKeys.isEmpty()) {
            return;
        }
        Map<String, List<KettleOptionItem>> catalog = kettleOptionCatalogService.catalog();
        boolean hasOptions = false;
        for (String key : optionKeys) {
            List<KettleOptionItem> opts = catalog.get(key);
            if (opts == null || opts.isEmpty()) {
                continue;
            }
            if (!hasOptions) {
                answer.append("\n- 可选值：\n");
                hasOptions = true;
            }
            for (KettleOptionItem opt : opts) {
                answer.append("  - ").append(opt.getLabel());
                if (!String.valueOf(opt.getValue()).equals(opt.getLabel())) {
                    answer.append("（").append(opt.getValue()).append("）");
                }
                if (opt.getDescription() != null && !opt.getDescription().isBlank()) {
                    answer.append("：").append(opt.getDescription());
                }
                answer.append("\n");
            }
        }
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
            String text = stringValue(value);
            if (!text.isBlank()) {
                return text;
            }
        }
        return null;
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
