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

import java.util.List;
import java.util.Map;

@Component
public class MetadataDescribeFieldTool implements AiCapabilityTool {
    @Autowired(required = false)
    private TableMetadataMapper tableMetadataMapper;
    @Autowired(required = false)
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "metadata.describe_field",
                """
                解释当前数据源某张表中的某个真实字段，包括类型、注释、主键信息。

                参数：
                - tableName：物理表名。
                - fieldName：物理字段名。

                边界：只读元数据；不访问业务数据、不改表单。缺少 tableName 或 fieldName 时返回澄清文本。
                """,
                Map.of(
                        "tableName", "物理表名。",
                        "fieldName", "物理字段名。"
                ),
                new AiToolMetadata(
                        "READ_ONLY", "metadata", "DESCRIBE_FIELD",
                        List.of("CURRENT_DATASOURCE"), List.of("TEXT"),
                        false, false, 65,
                        List.of("解释字段类型、注释、主键信息时使用。"),
                        List.of("DATASOURCE"),
                        List.of(),
                        "text",
                        List.of("tableName", "fieldName")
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
            return AiToolResult.text("当前上下文还没有数据源，暂时无法解释字段。");
        }
        if (tableMetadataMapper == null || fieldMetadataMapper == null) {
            return AiToolResult.text("元数据字段查询服务不可用，暂时无法解释字段。");
        }
        String tableName = stringValue(call.arguments().get("tableName"));
        String fieldName = stringValue(call.arguments().get("fieldName"));
        if (tableName.isBlank() || fieldName.isBlank()) {
            return AiToolResult.text("请提供明确的物理表名和字段名。");
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .eq(TableMetadata::getTableName, tableName));
        if (tables == null || tables.isEmpty()) {
            return AiToolResult.text("当前数据源里没有找到表 `" + tableName + "`。");
        }
        TableMetadata table = tables.get(0);
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .eq(FieldMetadata::getTableMetadataId, table.getId())
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .eq(FieldMetadata::getFieldName, fieldName));
        if (fields == null || fields.isEmpty()) {
            return AiToolResult.text("表 `" + tableName + "` 里没有找到字段 `" + fieldName + "`。");
        }
        FieldMetadata field = fields.get(0);
        StringBuilder answer = new StringBuilder("`")
                .append(tableName).append(".").append(field.getFieldName()).append("`");
        if (field.getFieldType() != null && !field.getFieldType().isBlank()) {
            answer.append(" 类型是 ").append(field.getFieldType());
        }
        if (Boolean.TRUE.equals(field.getPrimaryKey())) {
            answer.append("，它是主键");
        }
        if (field.getFieldComment() != null && !field.getFieldComment().isBlank()) {
            answer.append("，注释是“").append(field.getFieldComment()).append("”");
        }
        return AiToolResult.text(answer.toString());
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

}
