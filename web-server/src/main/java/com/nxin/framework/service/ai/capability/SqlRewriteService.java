package com.nxin.framework.service.ai.capability;

import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * SQL fast path for sql.generate_sql.
 * This service only applies deterministic, low-risk patch-style rewrites such as LIMIT replacement
 * and appending explicit WHERE conditions. It is not the LLM-based SQL rewrite engine.
 */
@Service
public class SqlRewriteService {
    private static final Pattern TAIL_LIMIT = Pattern.compile("(?is)\\s+limit\\s+\\d+(\\s*,\\s*\\d+)?\\s*$");

    public RewriteResult rewrite(String currentSql, Integer limit, List<String> conditions) {
        String original = trimSql(currentSql);
        if (original.isBlank()) {
            return new RewriteResult(currentSql, false);
        }

        String sql = stripTailSemicolon(original);
        String before = sql;
        if (conditions != null && !conditions.isEmpty()) {
            sql = addConditions(sql, conditions);
        }
        if (limit != null && limit > 0) {
            sql = replaceLimit(sql, limit);
        }
        return new RewriteResult(sql, !sql.equals(before));
    }

    private String addConditions(String sql, List<String> conditions) {
        List<String> cleanConditions = conditions.stream()
                .filter(condition -> condition != null && !condition.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (cleanConditions.isEmpty()) {
            return sql;
        }

        int insertAt = firstTrailingClauseIndex(sql);
        String head = insertAt < 0 ? sql : sql.substring(0, insertAt).stripTrailing();
        String tail = insertAt < 0 ? "" : sql.substring(insertAt).stripLeading();
        String conditionSql = String.join("\n  AND ", cleanConditions);
        String rewrittenHead = containsWhere(head)
                ? head + "\n  AND " + conditionSql
                : head + "\nWHERE " + conditionSql;
        return tail.isBlank() ? rewrittenHead : rewrittenHead + "\n" + tail;
    }

    private String replaceLimit(String sql, int limit) {
        String withoutLimit = TAIL_LIMIT.matcher(sql.stripTrailing()).replaceFirst("");
        return withoutLimit.stripTrailing() + "\nLIMIT " + limit;
    }

    private int firstTrailingClauseIndex(String sql) {
        String normalized = " " + sql.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ") + " ";
        List<ClauseIndex> indexes = List.of(
                clauseIndex(sql, normalized, " group by "),
                clauseIndex(sql, normalized, " having "),
                clauseIndex(sql, normalized, " order by "),
                clauseIndex(sql, normalized, " limit "));
        return indexes.stream()
                .filter(index -> index.index >= 0)
                .min(Comparator.comparingInt(index -> index.index))
                .map(index -> index.index)
                .orElse(-1);
    }

    private ClauseIndex clauseIndex(String sql, String normalized, String clause) {
        int normalizedIndex = normalized.indexOf(clause);
        if (normalizedIndex < 0) {
            return new ClauseIndex(clause, -1);
        }
        String prefix = normalized.substring(1, normalizedIndex).stripTrailing();
        int index = 0;
        int consumed = 0;
        while (index < sql.length() && consumed < prefix.length()) {
            if (Character.isWhitespace(sql.charAt(index))) {
                while (index < sql.length() && Character.isWhitespace(sql.charAt(index))) {
                    index++;
                }
                if (consumed < prefix.length() && Character.isWhitespace(prefix.charAt(consumed))) {
                    consumed++;
                }
            } else {
                index++;
                consumed++;
            }
        }
        while (index < sql.length() && Character.isWhitespace(sql.charAt(index))) {
            index++;
        }
        return new ClauseIndex(clause, index);
    }

    private boolean containsWhere(String sql) {
        return Pattern.compile("(?is)\\bwhere\\b").matcher(sql).find();
    }

    private String trimSql(String sql) {
        return sql == null ? "" : sql.trim();
    }

    private String stripTailSemicolon(String sql) {
        String text = sql.stripTrailing();
        while (text.endsWith(";")) {
            text = text.substring(0, text.length() - 1).stripTrailing();
        }
        return text;
    }

    private record ClauseIndex(String clause, int index) {
    }

    public record RewriteResult(String sql, boolean changed) {
    }
}
