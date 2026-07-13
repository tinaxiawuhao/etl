package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class SqlSafetySuggestionValidator implements AiSuggestionValidator {
    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null
                && context != null
                && propertyDeclaresSqlValidation(item.getTargetPath(), context.propertyPaths())
                && item.getValue() instanceof String;
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        String sql = String.valueOf(item.getValue()).strip();
        if (sql.isBlank()) {
            return AiSuggestionValidationResult.reject(item, "SQL 为空");
        }
        String normalized = sql.toLowerCase(Locale.ROOT);
        if (isExecutionSqlMode(item.getTargetPath(), context.propertyPaths())) {
            return validateExecutionSql(item, normalized);
        }
        return validateQuerySql(item, normalized);
    }

    private AiSuggestionValidationResult validateQuerySql(FormSuggestionResult.Item item, String normalized) {
        if (!startsWithAny(normalized, "select ", "select\n", "with ")) {
            return AiSuggestionValidationResult.reject(item, "查询 SQL 只能是 SELECT/WITH");
        }
        if (containsQueryStatementBoundary(normalized)) {
            return AiSuggestionValidationResult.reject(item, "SQL 包含多语句或危险语句边界");
        }
        return AiSuggestionValidationResult.accept(item);
    }

    private AiSuggestionValidationResult validateExecutionSql(FormSuggestionResult.Item item, String normalized) {
        if (!startsWithAny(normalized, "select ", "select\n", "with ", "insert ", "update ", "delete ", "merge ")) {
            return AiSuggestionValidationResult.reject(item, "执行型 SQL 只允许单条 SELECT/WITH/INSERT/UPDATE/DELETE/MERGE");
        }
        if (containsExecutionStatementBoundary(normalized)) {
            return AiSuggestionValidationResult.reject(item, "执行型 SQL 包含多语句或高危 DDL 边界");
        }
        return AiSuggestionValidationResult.accept(item);
    }

    private boolean propertyDeclaresSqlValidation(String targetPath, List<Map<String, Object>> propertyPaths) {
        Map<String, Object> property = propertyForPath(targetPath, propertyPaths);
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return booleanValue(firstPresent(
                ai.get("validateSql"),
                ai.get("validate_sql"),
                ai.get("sqlValidation"),
                ai.get("sql_validation")
        )) || !sqlMode(targetPath, propertyPaths).isBlank();
    }

    private boolean isExecutionSqlMode(String targetPath, List<Map<String, Object>> propertyPaths) {
        return "execution".equalsIgnoreCase(sqlMode(targetPath, propertyPaths));
    }

    private String sqlMode(String targetPath, List<Map<String, Object>> propertyPaths) {
        Map<String, Object> property = propertyForPath(targetPath, propertyPaths);
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return stringValue(firstPresent(
                ai.get("sqlMode"),
                ai.get("sql_mode"),
                ai.get("sqlValidationMode"),
                ai.get("sql_validation_mode"),
                constraints.get("sqlMode"),
                constraints.get("sql_mode")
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

    private boolean containsQueryStatementBoundary(String sql) {
        return sql.contains(";")
                || sql.matches("(?s).*(\\binsert\\b|\\bupdate\\b|\\bdelete\\b|\\bmerge\\b|\\bdrop\\b|\\balter\\b|\\btruncate\\b|\\bcreate\\b).*");
    }

    private boolean containsExecutionStatementBoundary(String sql) {
        return sql.contains(";")
                || sql.matches("(?s).*(\\bdrop\\b|\\balter\\b|\\btruncate\\b|\\bcreate\\b).*");
    }

    private boolean startsWithAny(String text, String... prefixes) {
        for (String prefix : prefixes) {
            if (text.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
