package com.nxin.framework.service.ai.capability;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class MetadataListFieldsTool implements AiCapabilityTool {
    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "metadata.list_fields",
                """
                查询当前数据源中某张物理表的真实字段元数据，包括字段名、字段类型、字段注释、字段顺序和主键信息。

                参数：
                - datasourceId：当前节点绑定的数据源 ID。通常由后端从当前表单 datasource 补齐，不要从用户文本中猜测。
                - tableName：物理表名。只填写用户明确提到、当前表单已有、当前 SQL 已有或上一步工具确认过的表名，不要填写中文业务描述。

                边界：只读元数据；不生成 SQL、不执行 SQL、不修改表单、不访问业务表数据。缺少 datasourceId 或 tableName 时返回澄清文本，不编造字段。
                """,
                Map.of(
                        "datasourceId", "当前节点绑定的数据源 ID。通常由后端从当前表单 datasource 补齐；不要从用户文本中猜测。",
                        "tableName", "物理表名。只填写用户明确提到、当前表单已有、当前 SQL 已有或上一步工具确认过的表名；不要填写中文业务描述。"
                ),
                new AiToolMetadata(
                        "READ_ONLY", "metadata", "LIST_FIELDS",
                        List.of("CURRENT_DATASOURCE"), List.of("TEXT"),
                        false, false, 70,
                        List.of("询问表字段、字段类型、主键或字段是否存在时使用。"),
                        List.of("DATASOURCE"),
                        List.of(),
                        "text",
                        List.of("tableName")
                )
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return RuntimeFactBindings.longFact(runtimeFactResolver, context, "datasource") != null;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        Long datasourceId = RuntimeFactBindings.longFact(runtimeFactResolver, context, "datasource");
        if (datasourceId == null) {
            return AiToolResult.text("当前节点还没有绑定数据源，无法查询表字段元数据。请先选择数据源。");
        }
        String tableName = firstString(
                call.arguments().get("tableName"),
                call.arguments().get("table_name"),
                call.arguments().get("table"),
                RuntimeFactBindings.textFact(runtimeFactResolver, context, "table"),
                firstSemanticValue(context, "confirmed", "tables")
        );
        if (tableName == null || tableName.isBlank()) {
            return AiToolResult.text("我还没有识别到明确的物理表名。请告诉我要查询哪张表的字段。");
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .eq(TableMetadata::getTableName, tableName));
        if (tables == null || tables.isEmpty()) {
            return AiToolResult.text("当前数据源的元数据中没有找到表 `" + tableName + "`。请确认表名，或先刷新该数据源的元数据。");
        }
        TableMetadata table = tables.stream()
                .max(Comparator.comparingInt(item -> length(item.getTableName())))
                .orElse(tables.get(0));
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .eq(FieldMetadata::getTableMetadataId, table.getId())
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(FieldMetadata::getOrdinalPosition));
        List<FieldMetadata> normalizedFields = fields == null ? List.of() : fields;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tables", List.of(Map.of("tableName", table.getTableName())));
        payload.put("fields", normalizedFields.stream()
                .filter(field -> field.getFieldName() != null && !field.getFieldName().isBlank())
                .map(field -> Map.of("fieldName", field.getFieldName()))
                .toList());
        return AiToolResult.text(formatAnswer(table, normalizedFields), payload);
    }

    private String formatAnswer(TableMetadata table, List<FieldMetadata> fields) {
        StringBuilder answer = new StringBuilder();
        answer.append("`").append(table.getTableName()).append("`");
        if (table.getTableComment() != null && !table.getTableComment().isBlank()) {
            answer.append("（").append(table.getTableComment()).append("）");
        }
        if (fields.isEmpty()) {
            answer.append(" 在元数据中暂时没有字段记录。");
            return answer.toString();
        }
        answer.append(" 在元数据中有 ").append(fields.size()).append(" 个字段：\n\n");
        for (FieldMetadata field : fields) {
            answer.append("- `").append(field.getFieldName()).append("`");
            if (field.getFieldType() != null && !field.getFieldType().isBlank()) {
                answer.append("：").append(field.getFieldType());
            }
            if (Boolean.TRUE.equals(field.getPrimaryKey())) {
                answer.append("，主键");
            }
            if (field.getFieldComment() != null && !field.getFieldComment().isBlank()) {
                answer.append("，").append(field.getFieldComment());
            }
            answer.append("\n");
        }
        return answer.toString();
    }

    private int length(String value) {
        return value == null ? 0 : value.length();
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private String firstString(Object... values) {
        for (Object value : values) {
            String text = stringValue(value);
            if (text != null && !text.isBlank()) {
                return stripSqlQuote(text);
            }
        }
        return null;
    }

    private String firstSemanticValue(AiToolContext context, String section, String key) {
        Object rawSection = context.semanticState().get(section);
        if (!(rawSection instanceof Map<?, ?> map)) {
            return null;
        }
        Object rawValue = map.get(key);
        if (rawValue instanceof List<?> list && !list.isEmpty()) {
            return stringValue(list.get(0));
        }
        return stringValue(rawValue);
    }

    private String stripSqlQuote(String value) {
        String text = value.trim();
        while ((text.startsWith("`") && text.endsWith("`"))
                || (text.startsWith("\"") && text.endsWith("\""))) {
            text = text.substring(1, text.length() - 1).trim();
        }
        return text;
    }

}
