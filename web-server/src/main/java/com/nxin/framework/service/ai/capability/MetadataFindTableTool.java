package com.nxin.framework.service.ai.capability;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class MetadataFindTableTool implements AiCapabilityTool {
    private static final Pattern TOKEN_SPLITTER = Pattern.compile("[\\s,，、/|;；:：()（）]+");

    @Autowired(required = false)
    private TableMetadataMapper tableMetadataMapper;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "metadata.find_table",
                """
                在用户不知道物理表名时，根据业务关键词在当前数据源元数据中查找候选物理表。

                参数：
                - keyword：业务关键词或候选表名片段。

                边界：只读元数据；不执行 SQL、不修改表单。缺少 keyword 时返回澄清文本。
                """,
                Map.of("keyword", "业务关键词或候选表名片段。只在用户不知道明确物理表名时填写。"),
                new AiToolMetadata(
                        "READ_ONLY", "metadata", "FIND_TABLE",
                        List.of("CURRENT_DATASOURCE"), List.of("TEXT"),
                        false, false, 68,
                        List.of("用户不知道物理表名，需要按业务关键词找候选表时使用。"),
                        List.of("DATASOURCE"),
                        List.of(),
                        "text",
                        List.of("keyword")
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
            return AiToolResult.text("当前上下文还没有数据源，暂时无法查找候选表。");
        }
        if (tableMetadataMapper == null) {
            return AiToolResult.text("元数据表查询服务不可用，暂时无法查找候选表。");
        }
        String keyword = firstNonBlank(
                stringValue(call.arguments().get("keyword")),
                stringValue(call.arguments().get("tableHint"))
        );
        if (keyword == null || keyword.isBlank()) {
            return AiToolResult.text("请先告诉我要查找哪类业务表，例如输入业务主题或表名片段。");
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(TableMetadata::getTableName));
        List<String> tokens = tokens(keyword);
        List<TableMetadata> candidates = tables == null ? List.of() : tables.stream()
                .filter(table -> matches(table, tokens))
                .limit(8)
                .toList();
        if (candidates.isEmpty()) {
            return AiToolResult.text(fallbackTableCatalog(keyword, tables));
        }
        StringBuilder answer = new StringBuilder("与 `").append(keyword).append("` 相关的候选表有：\n\n");
        for (TableMetadata table : candidates) {
            answer.append("- `").append(table.getTableName()).append("`");
            if (table.getTableComment() != null && !table.getTableComment().isBlank()) {
                answer.append("：").append(table.getTableComment());
            }
            answer.append("\n");
        }
        return AiToolResult.text(answer.toString());
    }

    private String fallbackTableCatalog(String keyword, List<TableMetadata> tables) {
        if (tables == null || tables.isEmpty()) {
            return "当前数据源里没有找到与 `" + keyword + "` 明显相关的候选表，且暂时没有已同步的表元数据。可以先刷新该数据源的元数据。";
        }
        StringBuilder answer = new StringBuilder("当前数据源里没有找到与 `")
                .append(keyword)
                .append("` 明显相关的候选表。下面列出部分已同步表，请选择更贴近业务目标的表或换一个关键词继续筛选：\n\n");
        tables.stream().limit(20).forEach(table -> {
            answer.append("- `").append(table.getTableName()).append("`");
            if (table.getTableComment() != null && !table.getTableComment().isBlank()) {
                answer.append("：").append(table.getTableComment());
            }
            answer.append("\n");
        });
        if (tables.size() > 20) {
            answer.append("\n这里只展示前 20 张表。");
        }
        return answer.toString();
    }

    private boolean matches(TableMetadata table, List<String> tokens) {
        if (tokens.isEmpty()) {
            return false;
        }
        String haystack = normalize(table.getTableName()) + " " + normalize(table.getTableComment());
        for (String token : tokens) {
            if (haystack.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private List<String> tokens(String keyword) {
        String normalized = normalize(keyword);
        if (normalized.isBlank()) {
            return List.of();
        }
        Set<String> tokens = new java.util.LinkedHashSet<>();
        for (String item : TOKEN_SPLITTER.split(normalized)) {
            if (item.length() >= 2) {
                tokens.add(item);
                addCjkNgrams(tokens, item);
            }
        }
        tokens.add(normalized);
        addCjkNgrams(tokens, normalized);
        return tokens.stream().toList();
    }

    private void addCjkNgrams(Set<String> tokens, String text) {
        String cjk = text == null ? "" : text.replaceAll("[^\\p{IsHan}]", "");
        if (cjk.length() < 2) {
            return;
        }
        int max = Math.min(6, cjk.length());
        for (int size = 2; size <= max; size++) {
            for (int index = 0; index <= cjk.length() - size; index++) {
                tokens.add(cjk.substring(index, index + size));
            }
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String firstNonBlank(String primary, String fallback) {
        return primary == null || primary.isBlank() ? fallback : primary;
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

}
