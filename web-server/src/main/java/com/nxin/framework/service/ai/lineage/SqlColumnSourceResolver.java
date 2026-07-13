package com.nxin.framework.service.ai.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.ExpressionVisitorAdapter;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.FromItem;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.statement.select.AllColumns;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * SQL 字段溯源解析器：把 select 列映射回 (源表, 源字段)，并从 basic_field_metadata 富化注释。
 *
 * 三条分流路径（基于 jsqlparser 的 SelectItem.getExpression() 类型）：
 * 1. Column（含别名、表别名前缀）→ SQL 解析反溯源 → 查 metadata 拿 comment（HIGH/METADATA）
 * 2. AllColumns（*）→ 查源表 metadata 补全所有字段（HIGH/METADATA）
 * 3. Function/CaseExpression 等表达式 → 抽取内嵌 Column 反溯源 → 喂 LLM 推理（MEDIUM/LOW/LLM_INFERRED）
 *
 * 该服务作为节点 AI 上下文构建的基础设施，对所有工具透明共享。
 */
@Service
public class SqlColumnSourceResolver {

    private static final Logger log = LoggerFactory.getLogger(SqlColumnSourceResolver.class);

    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired(required = false)
    private ColumnCommentInferencer commentInferencer;

    /**
     * 解析 SQL 的 select 列，输出富字段列表。
     *
     * @param sql         A 节点的 SQL（通常是 TableInputMeta 的 select 语句）
     * @param datasourceId 数据源 ID（用于查询 basic_field_metadata）
     * @return 富字段列表，按 select 列顺序；解析失败返回空列表
     */
    public List<EnrichedField> resolve(String sql, Long datasourceId) {
        if (sql == null || sql.isBlank() || datasourceId == null) {
            return List.of();
        }
        try {
            Statement statement = CCJSqlParserUtil.parse(sql);
            if (!(statement instanceof Select select)) {
                return List.of();
            }
            PlainSelect plainSelect = select.getPlainSelect();
            if (plainSelect == null) {
                return List.of();
            }
            Map<String, Long> tableAliases = collectTableAliases(plainSelect, datasourceId);
            if (tableAliases.isEmpty()) {
                return List.of();
            }
            Map<Long, List<FieldMetadata>> fieldsByTableId = loadFieldsByTable(tableAliases.values());
            List<EnrichedField> result = new ArrayList<>();
            for (SelectItem<?> item : plainSelect.getSelectItems()) {
                result.addAll(resolveSelectItem(item, tableAliases, fieldsByTableId));
            }
            return result;
        } catch (JSQLParserException e) {
            log.warn("SQL 解析失败, sql={}, error={}", abbreviate(sql), e.getMessage());
            return List.of();
        }
    }

    private List<EnrichedField> resolveSelectItem(SelectItem<?> item,
                                                     Map<String, Long> tableAliases,
                                                     Map<Long, List<FieldMetadata>> fieldsByTableId) {
        String alias = item.getUnquotedAliasName();
        Expression expression = item.getExpression();
        if (expression == null) {
            return List.of();
        }
        // 路径1: AllColumns（select *）
        if (expression instanceof AllColumns) {
            return resolveAllColumns(tableAliases, fieldsByTableId);
        }
        // 路径2: Column（明确字段引用，含别名）
        if (expression instanceof Column column) {
            return List.of(resolveColumn(column, alias, tableAliases, fieldsByTableId));
        }
        // 路径3: 表达式（Function/CaseExpression/Binary 等）
        return resolveExpression(expression, alias, tableAliases, fieldsByTableId);
    }

    private EnrichedField resolveColumn(Column column,
                                          String alias,
                                          Map<String, Long> tableAliases,
                                          Map<Long, List<FieldMetadata>> fieldsByTableId) {
        String fieldName = column.getColumnName() == null ? "" : column.getColumnName().trim();
        String qualifier = column.getTable() == null ? "" : column.getTable().getName();
        if (qualifier == null) {
            qualifier = "";
        }
        qualifier = qualifier.trim();
        Long tableId = resolveTableId(qualifier, tableAliases);
        String outputName = (alias != null && !alias.isBlank()) ? alias : fieldName;
        if (tableId == null) {
            return EnrichedField.unknown(outputName, fieldName, "");
        }
        FieldMetadata field = findField(tableId, fieldName, fieldsByTableId);
        if (field == null) {
            return EnrichedField.unknown(outputName, fieldName, tableNameForId(tableId, tableAliases));
        }
        return EnrichedField.fromMetadata(outputName, fieldName, field, tableNameForId(tableId, tableAliases));
    }

    private List<EnrichedField> resolveAllColumns(Map<String, Long> tableAliases,
                                                     Map<Long, List<FieldMetadata>> fieldsByTableId) {
        // select *：展开所有引用表的字段
        List<EnrichedField> result = new ArrayList<>();
        for (Long tableId : tableAliases.values()) {
            List<FieldMetadata> fields = fieldsByTableId.getOrDefault(tableId, List.of());
            String tableName = tableNameForId(tableId, tableAliases);
            for (FieldMetadata field : fields) {
                result.add(EnrichedField.fromMetadata(
                        field.getFieldName(), field.getFieldName(), field, tableName));
            }
        }
        return result;
    }

    private List<EnrichedField> resolveExpression(Expression expression,
                                                     String alias,
                                                     Map<String, Long> tableAliases,
                                                     Map<Long, List<FieldMetadata>> fieldsByTableId) {
        String outputName = (alias != null && !alias.isBlank()) ? alias : expression.toString();
        // 抽取内嵌 Column
        List<Column> innerColumns = new ArrayList<>();
        expression.accept(new ExpressionVisitorAdapter<Void>() {
            @Override
            public <S> Void visit(Column column, S context) {
                if (column.getColumnName() != null && !"*".equals(column.getColumnName().trim())) {
                    innerColumns.add(column);
                }
                return null;
            }
        }, null);
        if (innerColumns.isEmpty()) {
            // 无内嵌 Column（常量、无字段引用的表达式）→ LOW confidence
            return List.of(EnrichedField.inferred(outputName, "", "", "", "LOW"));
        }
        // 收集内嵌 Column 的 comment
        List<InnerFieldRef> innerRefs = new ArrayList<>();
        for (Column column : innerColumns) {
            String fieldName = column.getColumnName().trim();
            String qualifier = column.getTable() == null ? "" : column.getTable().getName();
            if (qualifier == null) {
                qualifier = "";
            }
            qualifier = qualifier.trim();
            Long tableId = resolveTableId(qualifier, tableAliases);
            if (tableId == null) {
                innerRefs.add(new InnerFieldRef(fieldName, "", ""));
                continue;
            }
            FieldMetadata field = findField(tableId, fieldName, fieldsByTableId);
            if (field == null) {
                innerRefs.add(new InnerFieldRef(fieldName, "", tableNameForId(tableId, tableAliases)));
            } else {
                innerRefs.add(new InnerFieldRef(fieldName,
                        field.getFieldComment() == null ? "" : field.getFieldComment(),
                        tableNameForId(tableId, tableAliases)));
            }
        }
        // LLM 推理分支
        if (commentInferencer != null) {
            try {
                String inferredComment = commentInferencer.inferComment(outputName, expression.toString(), innerRefs);
                String confidence = innerRefs.isEmpty() ? "LOW" : "MEDIUM";
                return List.of(EnrichedField.inferred(outputName, inferredComment, "", "", confidence));
            } catch (Exception e) {
                log.warn("LLM 推理注释失败, alias={}, error={}", outputName, e.getMessage());
            }
        }
        // 无 LLM 推理器时，降级为 LOW confidence
        return List.of(EnrichedField.inferred(outputName, "", "", "", "LOW"));
    }

    private Map<String, Long> collectTableAliases(PlainSelect plainSelect, Long datasourceId) {
        Map<String, Long> aliases = new HashMap<>();
        // 查询 SQL 引用的所有表名 → tableId 映射
        Set<String> tableNames = extractTableNames(plainSelect);
        if (tableNames.isEmpty()) {
            return aliases;
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .in(TableMetadata::getTableName, tableNames));
        if (tables == null || tables.isEmpty()) {
            return aliases;
        }
        Map<String, Long> tableNameToId = tables.stream()
                .collect(Collectors.toMap(
                        table -> normalizeIdentifier(table.getTableName()),
                        TableMetadata::getId,
                        (left, right) -> left));
        collectTableAlias(plainSelect.getFromItem(), tableNameToId, aliases);
        if (plainSelect.getJoins() != null) {
            for (Join join : plainSelect.getJoins()) {
                collectTableAlias(join.getRightItem(), tableNameToId, aliases);
            }
        }
        return aliases;
    }

    private void collectTableAlias(FromItem fromItem,
                                     Map<String, Long> tableNameToId,
                                     Map<String, Long> aliases) {
        if (!(fromItem instanceof Table table)) {
            return;
        }
        String normalized = normalizeIdentifier(table.getName());
        Long tableId = tableNameToId.get(normalized);
        if (tableId == null) {
            return;
        }
        aliases.put(normalized, tableId);
        if (table.getAlias() != null && table.getAlias().getName() != null && !table.getAlias().getName().isBlank()) {
            aliases.put(normalizeIdentifier(table.getAlias().getName()), tableId);
        }
    }

    private Set<String> extractTableNames(PlainSelect plainSelect) {
        Set<String> names = new java.util.LinkedHashSet<>();
        if (plainSelect.getFromItem() instanceof Table table && table.getName() != null) {
            names.add(table.getName());
        }
        if (plainSelect.getJoins() != null) {
            for (Join join : plainSelect.getJoins()) {
                if (join.getRightItem() instanceof Table table && table.getName() != null) {
                    names.add(table.getName());
                }
            }
        }
        return names;
    }

    private Map<Long, List<FieldMetadata>> loadFieldsByTable(java.util.Collection<Long> tableIds) {
        if (tableIds == null || tableIds.isEmpty()) {
            return Map.of();
        }
        List<Long> uniqueIds = tableIds.stream().filter(Objects::nonNull).distinct().toList();
        if (uniqueIds.isEmpty()) {
            return Map.of();
        }
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .in(FieldMetadata::getTableMetadataId, uniqueIds)
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(FieldMetadata::getOrdinalPosition));
        if (fields == null || fields.isEmpty()) {
            return Map.of();
        }
        return fields.stream().collect(Collectors.groupingBy(FieldMetadata::getTableMetadataId));
    }

    private Long resolveTableId(String qualifier, Map<String, Long> tableAliases) {
        if (qualifier == null || qualifier.isBlank()) {
            // 无 qualifier：如果只有一个表，归属唯一
            if (tableAliases.size() == 1) {
                return tableAliases.values().iterator().next();
            }
            return null;
        }
        return tableAliases.get(normalizeIdentifier(qualifier));
    }

    private FieldMetadata findField(Long tableId, String fieldName, Map<Long, List<FieldMetadata>> fieldsByTableId) {
        String normalized = normalizeIdentifier(fieldName);
        return fieldsByTableId.getOrDefault(tableId, List.of()).stream()
                .filter(field -> normalizeIdentifier(field.getFieldName()).equals(normalized))
                .findFirst()
                .orElse(null);
    }

    private String tableNameForId(Long tableId, Map<String, Long> tableAliases) {
        return tableAliases.entrySet().stream()
                .filter(entry -> entry.getValue().equals(tableId))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse("");
    }

    private String normalizeIdentifier(String value) {
        if (value == null) {
            return "";
        }
        String text = value.replace("`", "").replace("\"", "").trim();
        int dot = text.lastIndexOf('.');
        if (dot >= 0 && dot < text.length() - 1) {
            text = text.substring(dot + 1);
        }
        return text.toLowerCase(Locale.ROOT);
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 100 ? text.substring(0, 100) + "..." : text;
    }

    /**
     * 富字段记录：带注释、类型、置信度、注释来源。
     */
    public record EnrichedField(
            String name,           // 输出字段名（可能是别名）
            String comment,        // 字段注释
            String type,           // 字段类型
            String sourceField,    // 源字段名（无别名时与 name 相同）
            String sourceTable,    // 源表名
            String confidence,     // HIGH / MEDIUM / LOW
            String commentSource   // METADATA / LLM_INFERRED / NONE
    ) {
        public static EnrichedField fromMetadata(String outputName, String sourceField,
                                                  FieldMetadata field, String sourceTable) {
            return new EnrichedField(
                    outputName,
                    field.getFieldComment() == null ? "" : field.getFieldComment(),
                    field.getFieldType() == null ? "" : field.getFieldType(),
                    sourceField,
                    sourceTable,
                    "HIGH",
                    "METADATA"
            );
        }

        public static EnrichedField inferred(String outputName, String comment, String type,
                                               String sourceTable, String confidence) {
            return new EnrichedField(outputName, comment, type, outputName, sourceTable, confidence, "LLM_INFERRED");
        }

        public static EnrichedField unknown(String outputName, String sourceField, String sourceTable) {
            return new EnrichedField(outputName, "", "", sourceField, sourceTable, "LOW", "NONE");
        }

        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("name", name);
            map.put("comment", comment);
            map.put("type", type);
            map.put("sourceField", sourceField);
            map.put("sourceTable", sourceTable);
            map.put("confidence", confidence);
            map.put("commentSource", commentSource);
            return map;
        }
    }

    /**
     * 内嵌字段引用（用于 LLM 推理输入）。
     */
    public record InnerFieldRef(String fieldName, String comment, String sourceTable) {
    }

    /**
     * LLM 注释推理器接口（可选依赖，未注入时降级为 LOW confidence）。
     */
    public interface ColumnCommentInferencer {
        String inferComment(String alias, String expression, List<InnerFieldRef> innerRefs);
    }
}
