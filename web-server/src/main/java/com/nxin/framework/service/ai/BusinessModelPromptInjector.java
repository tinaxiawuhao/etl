package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BusinessModelPromptInjector {
    private static final int MAX_TABLES = 20;
    private static final int MAX_FIELDS_PER_TABLE = 30;

    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private MetadataVectorRecallService metadataVectorRecallService;
    @Autowired(required = false)
    private CanvasSnapshotService canvasSnapshotService;
    @Autowired(required = false)
    private ObjectMapper objectMapper;

    public String buildBusinessModelSection(String userMessage, AiChatDtos.Chat request) {
        if (request == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("\n# 业务数据模型上下文\n");
        appendDatasourceMetadata(sb, request.getDatasourceId());
        appendClarification(sb, request.getClarificationAnswer());
        appendCanvasGraph(sb, request.getCanvasSnapshot());
        appendTransparency(sb, request.getTransparencyLevel());
        sb.append("""

                ## 使用要求
                - 优先使用上述真实表名和字段名。
                - 用户已确认的澄清答案优先级高于推断。
                - 如果提供了当前画布语义图，默认把它视为用户已有工作，从合适断点续写，不要整图重画，除非用户明确要求重做。
                """);
        return sb.toString();
    }

    private void appendDatasourceMetadata(StringBuilder sb, Long datasourceId) {
        if (datasourceId == null || tableMetadataMapper == null || fieldMetadataMapper == null) {
            sb.append("未选择数据源；只能给出通用 ETL 设计建议。\n");
            return;
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .last("LIMIT " + (MAX_TABLES + 1))
        );
        if (tables == null || tables.isEmpty()) {
            sb.append("数据源 ID：").append(datasourceId).append("；未找到已采集的表元数据。\n");
            return;
        }
        sb.append("数据源 ID：").append(datasourceId).append("\n");
        if (tables.size() > MAX_TABLES) {
            sb.append("元数据已截断：仅注入前 ").append(MAX_TABLES).append(" 张表。\n");
            tables = tables.subList(0, MAX_TABLES);
        }
        for (TableMetadata table : tables) {
            appendTable(sb, table);
        }
    }

    private void appendTable(StringBuilder sb, TableMetadata table) {
        sb.append("- 表：");
        if (table.getSchemaName() != null && !table.getSchemaName().isBlank()) {
            sb.append(table.getSchemaName()).append(".");
        }
        sb.append(table.getTableName());
        if (table.getTableComment() != null && !table.getTableComment().isBlank()) {
            sb.append("（").append(table.getTableComment()).append("）");
        }
        sb.append("\n");
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .eq(FieldMetadata::getTableMetadataId, table.getId())
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(FieldMetadata::getOrdinalPosition)
                        .last("LIMIT " + (MAX_FIELDS_PER_TABLE + 1))
        );
        if (fields == null) {
            return;
        }
        if (fields.size() > MAX_FIELDS_PER_TABLE) {
            sb.append("  - 字段已截断：仅注入前 ").append(MAX_FIELDS_PER_TABLE).append(" 个字段。\n");
            fields = fields.subList(0, MAX_FIELDS_PER_TABLE);
        }
        for (FieldMetadata field : fields) {
            sb.append("  - ")
                    .append(field.getFieldName())
                    .append(" ")
                    .append(field.getFieldType() == null ? "" : field.getFieldType());
            if (Boolean.TRUE.equals(field.getPrimaryKey())) {
                sb.append(" PK");
            }
            if (Boolean.TRUE.equals(field.getForeignKey())) {
                sb.append(" FK->")
                        .append(field.getForeignTableName())
                        .append(".")
                        .append(field.getForeignFieldName());
            }
            if (field.getFieldComment() != null && !field.getFieldComment().isBlank()) {
                sb.append("：").append(field.getFieldComment());
            }
            sb.append("\n");
        }
    }

    private void appendClarification(StringBuilder sb, AiChatDtos.ClarificationAnswer answer) {
        if (answer == null) {
            return;
        }
        sb.append("\n## 用户已确认的澄清答案\n")
                .append("- 类型：").append(nullToEmpty(answer.getMemoryType())).append("\n")
                .append("- 选择：").append(nullToEmpty(answer.getSelectedLabel()))
                .append(" = ").append(nullToEmpty(answer.getSelectedValue())).append("\n");
    }

    private void appendCanvasGraph(StringBuilder sb, String canvasSnapshot) {
        if (canvasSnapshot == null || canvasSnapshot.isBlank()) {
            return;
        }
        if (canvasSnapshotService == null) {
            return;
        }
        Object graph = canvasSnapshotService.toGraph(canvasSnapshot);
        sb.append("\n## 当前画布语义图\n")
                .append("以下内容从当前请求携带的最新画布清洗得到，只保留节点、组件类型、表单和连线；不要使用历史对话中的画布。\n");
        try {
            ObjectMapper mapper = objectMapper == null ? new ObjectMapper() : objectMapper;
            sb.append(mapper.writeValueAsString(graph)).append("\n");
        } catch (Exception error) {
            sb.append(String.valueOf(graph)).append("\n");
        }
    }

    private void appendTransparency(StringBuilder sb, String transparencyLevel) {
        String level = transparencyLevel == null || transparencyLevel.isBlank()
                ? "standard" : transparencyLevel;
        sb.append("\n## AI模式\n");
        if ("summary".equals(level)) {
            sb.append("简易模式：输出 3-5 个业务里程碑，节点数量保持精简，优先给出可执行主流程。\n");
        } else if ("detailed".equals(level)) {
            sb.append("专家模式：展开子步骤、字段映射说明、规则依据和风险提示。\n");
        } else {
            sb.append("标准模式：输出常规 Kettle 步骤序列，并解释关键业务判断。\n");
        }
    }

    /**
     * 为节点级 AI 对话构建紧凑的元数据目录（Phase 3）。
     * 限制 15 表 x 25 字段，适合注入到节点对话框提示词中。
     */
    public String buildCompactCatalog(Long datasourceId) {
        return buildCompactCatalog(datasourceId, null);
    }

    /**
     * 为节点级 AI 对话构建紧凑的元数据目录。
     * queryText 存在时先走 Chroma 语义召回候选表，再加载字段。
     */
    public String buildCompactCatalog(Long datasourceId, String queryText) {
        if (datasourceId == null || tableMetadataMapper == null || fieldMetadataMapper == null) {
            return "未选择数据源，无法提供元数据。\n";
        }
        List<TableMetadata> tables = queryText != null && !queryText.isBlank() && metadataVectorRecallService != null
                ? metadataVectorRecallService.recallTables(datasourceId, queryText)
                : tableMetadataMapper.selectList(
                        new LambdaQueryWrapper<TableMetadata>()
                                .eq(TableMetadata::getDatasourceId, datasourceId)
                                .eq(TableMetadata::getStatus, Constant.ACTIVE)
                                .orderByAsc(TableMetadata::getTableName)
                                .last("LIMIT 15"));
        if (tables == null || tables.isEmpty()) {
            return "数据源 ID：" + datasourceId + "；未找到已采集的表元数据。\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("数据源 ID：").append(datasourceId).append("\n");
        if (queryText != null && !queryText.isBlank() && metadataVectorRecallService != null) {
            sb.append("以下表由 Chroma 根据全局需求和当前节点职责召回，仅作为候选；生成建议时必须基于真实字段，不确定时请说明需要用户确认。\n");
        }
        for (TableMetadata table : tables) {
            sb.append("- 表：");
            if (table.getSchemaName() != null && !table.getSchemaName().isBlank()) {
                sb.append(table.getSchemaName()).append(".");
            }
            sb.append(table.getTableName());
            if (table.getTableComment() != null && !table.getTableComment().isBlank()) {
                sb.append("（").append(table.getTableComment()).append("）");
            }
            sb.append("\n");
            List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                    new LambdaQueryWrapper<FieldMetadata>()
                            .eq(FieldMetadata::getTableMetadataId, table.getId())
                            .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                            .orderByAsc(FieldMetadata::getOrdinalPosition)
                            .last("LIMIT 25"));
            if (fields == null) continue;
            for (FieldMetadata field : fields) {
                sb.append("  - ")
                        .append(field.getFieldName())
                        .append(" ")
                        .append(field.getFieldType() == null ? "" : field.getFieldType());
                if (Boolean.TRUE.equals(field.getPrimaryKey())) {
                    sb.append(" PK");
                }
                if (Boolean.TRUE.equals(field.getForeignKey())) {
                    sb.append(" FK->")
                            .append(field.getForeignTableName())
                            .append(".")
                            .append(field.getForeignFieldName());
                }
                if (field.getFieldComment() != null && !field.getFieldComment().isBlank()) {
                    sb.append("：").append(field.getFieldComment());
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
