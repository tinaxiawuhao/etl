package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.ExpressionVisitorAdapter;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.GroupByElement;
import net.sf.jsqlparser.statement.select.FromItem;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.OrderByElement;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class SqlMetadataSuggestionValidator implements AiSuggestionValidator {
    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null
                && context != null
                && propertyDeclaresSqlValidation(item.getTargetPath(), context.propertyPaths())
                && item.getValue() instanceof String
                && context != null;
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        String sql = String.valueOf(item.getValue());
        if (context.tables().isEmpty()) {
            return AiSuggestionValidationResult.reject(item, "SQL 建议缺少可校验的表元数据");
        }
        if (context.fields().isEmpty()) {
            return AiSuggestionValidationResult.reject(item, "SQL 建议缺少可校验的字段元数据");
        }
        Set<String> referencedTables;
        try {
            referencedTables = TablesNamesFinder.findTables(sql);
        } catch (JSQLParserException e) {
            return AiSuggestionValidationResult.reject(item, "SQL 无法解析表引用");
        }
        if (referencedTables == null || referencedTables.isEmpty()) {
            return AiSuggestionValidationResult.reject(item, "SQL 未解析到可校验的表引用");
        }
        Set<String> confirmedTables = context.tables().stream()
                .map(TableMetadata::getTableName)
                .filter(name -> name != null && !name.isBlank())
                .map(this::normalizeIdentifier)
                .collect(Collectors.toSet());
        Map<String, Long> tableIds = context.tables().stream()
                .filter(table -> table.getTableName() != null && table.getId() != null)
                .collect(Collectors.toMap(
                        table -> normalizeIdentifier(table.getTableName()),
                        TableMetadata::getId,
                        (left, right) -> left
                ));
        Set<Long> tablesWithFields = context.fields().stream()
                .map(FieldMetadata::getTableMetadataId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (String referencedTable : referencedTables) {
            String normalized = normalizeIdentifier(referencedTable);
            if (!confirmedTables.contains(normalized)) {
                return AiSuggestionValidationResult.reject(item, "SQL 引用了未被元数据确认的表 `" + referencedTable + "`");
            }
            Long tableId = tableIds.get(normalized);
            if (tableId == null || !tablesWithFields.contains(tableId)) {
                return AiSuggestionValidationResult.reject(item, "元数据未提供表 `" + referencedTable + "` 的字段结构");
            }
        }
        Map<Long, Set<String>> fieldsByTable = context.fields().stream()
                .filter(field -> field.getTableMetadataId() != null)
                .filter(field -> field.getFieldName() != null && !field.getFieldName().isBlank())
                .collect(Collectors.groupingBy(
                        FieldMetadata::getTableMetadataId,
                        Collectors.mapping(field -> normalizeIdentifier(field.getFieldName()), Collectors.toSet())
                ));
        Map<String, Long> aliases = tableAliases(sql, tableIds);
        Set<Long> referencedTableIds = referencedTables.stream()
                .map(table -> tableIds.get(normalizeIdentifier(table)))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (SqlFieldReference referencedField : referencedFields(sql)) {
            if (!fieldBelongsToReferencedTable(referencedField, aliases, referencedTableIds, fieldsByTable)) {
                return AiSuggestionValidationResult.reject(item,
                        "SQL 引用了表 `" + tableNameForMessage(referencedField, referencedTableIds, context.tables())
                                + "` 中未被元数据确认的字段 `" + referencedField.name() + "`");
            }
        }
        return AiSuggestionValidationResult.accept(item);
    }

    private Set<SqlFieldReference> referencedFields(String sql) {
        if (sql == null || sql.isBlank()) {
            return Set.of();
        }
        try {
            Statement statement = CCJSqlParserUtil.parse(sql);
            if (!(statement instanceof Select select)) {
                return Set.of();
            }
            PlainSelect plainSelect = select.getPlainSelect();
            if (plainSelect == null) {
                return Set.of();
            }
            Set<SqlFieldReference> fields = new LinkedHashSet<>();
            Set<String> selectAliases = new LinkedHashSet<>();
            ExpressionVisitorAdapter<Void> visitor = new ExpressionVisitorAdapter<>() {
                @Override
                public <S> Void visit(Column column, S context) {
                    String name = column.getColumnName();
                    if (name != null && !name.isBlank() && !"*".equals(name.trim())) {
                        String qualifier = column.getTable() == null ? "" : column.getTable().getName();
                        fields.add(new SqlFieldReference(name.trim(), qualifier == null ? "" : qualifier.trim()));
                    }
                    return null;
                }
            };
            for (SelectItem<?> item : plainSelect.getSelectItems()) {
                String alias = item.getUnquotedAliasName();
                if (alias != null && !alias.isBlank()) {
                    selectAliases.add(normalizeIdentifier(alias));
                }
                if (item.getExpression() != null) {
                    item.getExpression().accept(visitor, null);
                }
            }
            if (plainSelect.getWhere() != null) {
                plainSelect.getWhere().accept(visitor, null);
            }
            GroupByElement groupBy = plainSelect.getGroupBy();
            if (groupBy != null && groupBy.getGroupByExpressions() != null) {
                ExpressionList<?> expressions = groupBy.getGroupByExpressions();
                for (Object expression : expressions) {
                    if (expression instanceof Expression typed) {
                        typed.accept(visitor, null);
                    }
                }
            }
            if (plainSelect.getOrderByElements() != null) {
                for (OrderByElement orderByElement : plainSelect.getOrderByElements()) {
                    if (orderByElement.getExpression() != null) {
                        orderByElement.getExpression().accept(visitor, null);
                    }
                }
            }
            fields.removeIf(field -> selectAliases.contains(normalizeIdentifier(field.name())));
            return fields;
        } catch (JSQLParserException e) {
            return Set.of();
        }
    }

    private Map<String, Long> tableAliases(String sql, Map<String, Long> tableIds) {
        if (sql == null || sql.isBlank()) {
            return Map.of();
        }
        try {
            Statement statement = CCJSqlParserUtil.parse(sql);
            if (!(statement instanceof Select select) || select.getPlainSelect() == null) {
                return Map.of();
            }
            Map<String, Long> aliases = new HashMap<>();
            PlainSelect plainSelect = select.getPlainSelect();
            collectTableAlias(plainSelect.getFromItem(), tableIds, aliases);
            if (plainSelect.getJoins() != null) {
                for (Join join : plainSelect.getJoins()) {
                    collectTableAlias(join.getRightItem(), tableIds, aliases);
                }
            }
            return aliases;
        } catch (JSQLParserException e) {
            return Map.of();
        }
    }

    private void collectTableAlias(FromItem fromItem, Map<String, Long> tableIds, Map<String, Long> aliases) {
        if (!(fromItem instanceof Table table)) {
            return;
        }
        String tableName = normalizeIdentifier(table.getName());
        Long tableId = tableIds.get(tableName);
        if (tableId == null) {
            return;
        }
        aliases.put(tableName, tableId);
        if (table.getAlias() != null && table.getAlias().getName() != null && !table.getAlias().getName().isBlank()) {
            aliases.put(normalizeIdentifier(table.getAlias().getName()), tableId);
        }
    }

    private boolean fieldBelongsToReferencedTable(SqlFieldReference field,
                                                  Map<String, Long> aliases,
                                                  Set<Long> referencedTableIds,
                                                  Map<Long, Set<String>> fieldsByTable) {
        String fieldName = normalizeIdentifier(field.name());
        String qualifier = normalizeIdentifier(field.qualifier());
        if (!qualifier.isBlank()) {
            Long tableId = aliases.get(qualifier);
            return tableId != null && fieldsByTable.getOrDefault(tableId, Set.of()).contains(fieldName);
        }
        if (referencedTableIds.size() == 1) {
            Long tableId = referencedTableIds.iterator().next();
            return fieldsByTable.getOrDefault(tableId, Set.of()).contains(fieldName);
        }
        return referencedTableIds.stream()
                .map(tableId -> fieldsByTable.getOrDefault(tableId, Set.of()))
                .anyMatch(fields -> fields.contains(fieldName));
    }

    private String tableNameForMessage(SqlFieldReference field, Set<Long> referencedTableIds, List<TableMetadata> tables) {
        String qualifier = normalizeIdentifier(field.qualifier());
        if (!qualifier.isBlank()) {
            return field.qualifier();
        }
        if (referencedTableIds.size() == 1) {
            Long tableId = referencedTableIds.iterator().next();
            return tables.stream()
                    .filter(table -> Objects.equals(table.getId(), tableId))
                    .map(TableMetadata::getTableName)
                    .filter(name -> name != null && !name.isBlank())
                    .findFirst()
                    .orElse(String.valueOf(tableId));
        }
        return "当前 SQL 引用的表";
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

    private boolean propertyDeclaresSqlValidation(String targetPath, List<Map<String, Object>> propertyPaths) {
        Map<String, Object> property = propertyForPath(targetPath, propertyPaths);
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return booleanValue(firstPresent(
                ai.get("validateSqlMetadata"),
                ai.get("validate_sql_metadata"),
                ai.get("sqlMetadataValidation"),
                ai.get("sql_metadata_validation"),
                ai.get("validateSql"),
                ai.get("validate_sql"),
                ai.get("sqlValidation"),
                ai.get("sql_validation")
        ));
    }

    private Map<String, Object> propertyForPath(String targetPath, List<Map<String, Object>> propertyPaths) {
        if (targetPath == null || targetPath.isBlank() || propertyPaths == null) {
            return Map.of();
        }
        for (Map<String, Object> property : propertyPaths) {
            if (targetPath.equals(stringValue(property.get("formJsonPath")))) {
                return property;
            }
        }
        return Map.of();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return (Map<String, Object>) map;
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private record SqlFieldReference(String name, String qualifier) {
    }
}
