package com.nxin.framework.service.ai;

import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class MetadataVectorDocumentBuilder {

    public VectorDocument tableDocument(TableMetadata table) {
        return tableDocument(table, List.of());
    }

    public VectorDocument tableDocument(TableMetadata table, List<String> aliases) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("kind", "table");
        metadata.put("datasourceId", table.getDatasourceId());
        metadata.put("datasourceName", safe(table.getDatasourceName()));
        metadata.put("tableMetadataId", table.getId());
        metadata.put("schemaName", safe(table.getSchemaName()));
        metadata.put("tableName", safe(table.getTableName()));
        metadata.put("tableComment", safe(table.getTableComment()));
        metadata.put("tableType", safe(table.getTableType()));
        metadata.put("status", safe(table.getStatus()));
        metadata.put("aliases", joinAliases(aliases));

        String text = """
                元数据类型: 数据表
                数据源: %s
                Schema: %s
                表名: %s
                表注释: %s
                表业务同义词: %s
                表类型: %s
                """.formatted(
                safe(table.getDatasourceName()),
                safe(table.getSchemaName()),
                safe(table.getTableName()),
                safe(table.getTableComment()),
                joinAliases(aliases),
                safe(table.getTableType()));
        return new VectorDocument("table:" + table.getId(), text, metadata);
    }

    public VectorDocument fieldDocument(TableMetadata table, FieldMetadata field) {
        return fieldDocument(table, field, List.of(), List.of());
    }

    public VectorDocument fieldDocument(TableMetadata table,
                                        FieldMetadata field,
                                        List<String> tableAliases,
                                        List<String> fieldAliases) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("kind", "field");
        metadata.put("datasourceId", table.getDatasourceId());
        metadata.put("datasourceName", safe(table.getDatasourceName()));
        metadata.put("tableMetadataId", table.getId());
        metadata.put("fieldMetadataId", field.getId());
        metadata.put("schemaName", safe(table.getSchemaName()));
        metadata.put("tableName", safe(table.getTableName()));
        metadata.put("tableComment", safe(table.getTableComment()));
        metadata.put("fieldName", safe(field.getFieldName()));
        metadata.put("fieldComment", safe(field.getFieldComment()));
        metadata.put("fieldType", safe(field.getFieldType()));
        metadata.put("status", safe(field.getStatus()));
        metadata.put("primaryKey", Boolean.TRUE.equals(field.getPrimaryKey()));
        metadata.put("foreignKey", Boolean.TRUE.equals(field.getForeignKey()));
        metadata.put("nullable", Boolean.TRUE.equals(field.getNullable()));
        metadata.put("tableAliases", joinAliases(tableAliases));
        metadata.put("fieldAliases", joinAliases(fieldAliases));

        String text = """
                元数据类型: 数据字段
                数据源: %s
                Schema: %s
                表名: %s
                表注释: %s
                表业务同义词: %s
                字段名: %s
                字段注释: %s
                字段业务同义词: %s
                字段类型: %s
                主键: %s
                外键: %s
                可为空: %s
                """.formatted(
                safe(table.getDatasourceName()),
                safe(table.getSchemaName()),
                safe(table.getTableName()),
                safe(table.getTableComment()),
                joinAliases(tableAliases),
                safe(field.getFieldName()),
                safe(field.getFieldComment()),
                joinAliases(fieldAliases),
                safe(field.getFieldType()),
                Boolean.TRUE.equals(field.getPrimaryKey()) ? "是" : "否",
                Boolean.TRUE.equals(field.getForeignKey()) ? "是" : "否",
                Boolean.TRUE.equals(field.getNullable()) ? "是" : "否");
        return new VectorDocument("field:" + field.getId(), text, metadata);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String joinAliases(List<String> aliases) {
        if (aliases == null || aliases.isEmpty()) {
            return "";
        }
        return String.join(", ", aliases);
    }

    public record VectorDocument(String id, String text, Map<String, Object> metadata) {
    }
}
