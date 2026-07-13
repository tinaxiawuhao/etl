package com.nxin.framework.service.ai.capability;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class SqlDiffService {

    public String buildExplanation(String originalSql, String rewrittenSql, String baseExplanation, List<String> changedParts) {
        List<String> parts = new ArrayList<>();
        if (baseExplanation != null && !baseExplanation.isBlank()) {
            parts.add(baseExplanation.trim());
        }
        List<String> distinctChanges = changedParts == null ? List.of() : changedParts.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (!distinctChanges.isEmpty()) {
            parts.add("变更：" + String.join("；", distinctChanges));
        }
        List<String> kept = stableProjectionAndTables(originalSql, rewrittenSql);
        if (!kept.isEmpty()) {
            parts.add("保持不变：" + String.join("、", kept));
        }
        return String.join("\n", parts);
    }

    private List<String> stableProjectionAndTables(String originalSql, String rewrittenSql) {
        try {
            Set<String> originalTables = normalizeTables(TablesNamesFinder.findTables(originalSql));
            Set<String> rewrittenTables = normalizeTables(TablesNamesFinder.findTables(rewrittenSql));
            Set<String> stableTables = new LinkedHashSet<>(originalTables);
            stableTables.retainAll(rewrittenTables);

            Set<String> originalSelectItems = selectItems(originalSql);
            Set<String> rewrittenSelectItems = selectItems(rewrittenSql);
            Set<String> stableItems = new LinkedHashSet<>(originalSelectItems);
            stableItems.retainAll(rewrittenSelectItems);

            List<String> result = new ArrayList<>();
            if (!stableTables.isEmpty()) {
                result.add("核心表 " + String.join(", ", stableTables));
            }
            if (!stableItems.isEmpty()) {
                result.add("SELECT 字段 " + String.join(", ", stableItems));
            }
            return result;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private Set<String> normalizeTables(Collection<String> tables) {
        Set<String> result = new LinkedHashSet<>();
        if (tables == null) {
            return result;
        }
        for (String table : tables) {
            if (table == null || table.isBlank()) {
                continue;
            }
            String value = table.replace("`", "").replace("\"", "").trim();
            int dot = value.lastIndexOf('.');
            if (dot >= 0 && dot < value.length() - 1) {
                value = value.substring(dot + 1);
            }
            result.add(value.toLowerCase(Locale.ROOT));
        }
        return result;
    }

    private Set<String> selectItems(String sql) throws JSQLParserException {
        Statement statement = CCJSqlParserUtil.parse(sql);
        if (!(statement instanceof Select select)) {
            return Set.of();
        }
        PlainSelect plainSelect = select.getPlainSelect();
        if (plainSelect == null) {
            return Set.of();
        }
        Set<String> items = new LinkedHashSet<>();
        plainSelect.getSelectItems().forEach(item -> items.add(item.toString()));
        return items;
    }
}
