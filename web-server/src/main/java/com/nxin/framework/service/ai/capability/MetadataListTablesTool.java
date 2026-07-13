package com.nxin.framework.service.ai.capability;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class MetadataListTablesTool implements AiCapabilityTool {
    private static final int DEFAULT_LIMIT = 30;
    private static final int MAX_LIMIT = 100;

    @Autowired(required = false)
    private TableMetadataMapper tableMetadataMapper;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "metadata.list_tables",
                """
                列出当前节点所选数据源中的物理表元数据，包括表名、表类型和表注释。

                参数：
                - limit：可选。最多返回多少张表，默认 30，最大 100。
                - afterTableName：可选。游标表名，从该表名之后继续列出下一批；用户说"继续看下一批"时使用上一轮返回的 nextAfterTableName。

                边界：只读元数据；不访问业务表数据、不执行 SQL、不修改表单。当前节点没有绑定数据源时返回明确提示，不猜测数据源。
                """,
                Map.of(
                        "limit", "可选。最多返回多少张表，默认 30，最大 100。",
                        "afterTableName", "可选。游标表名，从该表名之后继续列出下一批。"
                ),
                new AiToolMetadata(
                        "READ_ONLY", "metadata", "LIST_TABLES",
                        List.of("CURRENT_DATASOURCE"), List.of("TEXT"),
                        false, false, 65,
                        List.of("用户询问当前所选数据源有哪些表时使用。"),
                        List.of("DATASOURCE"),
                        List.of(),
                        "text",
                        List.of()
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
            return AiToolResult.text("当前节点还没有绑定数据源，无法列出表清单。请先选择数据源。");
        }
        if (tableMetadataMapper == null) {
            return AiToolResult.text("元数据表查询服务不可用，暂时无法列出表清单。");
        }
        int limit = limit(call);
        String afterTableName = firstString(arguments(call).get("afterTableName"), arguments(call).get("after_table_name"));
        LambdaQueryWrapper<TableMetadata> query = new LambdaQueryWrapper<TableMetadata>()
                .eq(TableMetadata::getDatasourceId, datasourceId)
                .eq(TableMetadata::getStatus, Constant.ACTIVE);
        if (afterTableName != null && !afterTableName.isBlank()) {
            query.gt(TableMetadata::getTableName, afterTableName);
        }
        List<TableMetadata> fetchedTables = tableMetadataMapper.selectList(
                query.orderByAsc(TableMetadata::getTableName)
                        .last("limit " + (limit + 1)));
        List<TableMetadata> normalizedTables = fetchedTables == null ? List.of() : fetchedTables;
        boolean hasMore = normalizedTables.size() > limit;
        List<TableMetadata> tables = hasMore ? normalizedTables.subList(0, limit) : normalizedTables;
        if (tables.isEmpty()) {
            String message = afterTableName == null || afterTableName.isBlank()
                    ? "当前数据源暂时没有已同步的表元数据。可以先刷新该数据源的元数据。"
                    : "当前数据源在 `" + afterTableName + "` 之后没有更多已同步表元数据。";
            return AiToolResult.text(message, pagingPayload(List.of(), limit, afterTableName, false, ""));
        }
        StringBuilder answer = new StringBuilder("当前数据源已同步的表包括：\n\n");
        for (TableMetadata table : tables) {
            answer.append("- `").append(table.getTableName()).append("`");
            if (table.getTableType() != null && !table.getTableType().isBlank()) {
                answer.append("，").append(table.getTableType());
            }
            if (table.getTableComment() != null && !table.getTableComment().isBlank()) {
                answer.append("：").append(table.getTableComment());
            }
            answer.append("\n");
        }
        String nextAfterTableName = nextAfterTableName(tables, hasMore);
        if (hasMore) {
            answer.append("\n这里只展示本批 ").append(limit)
                    .append(" 张表。可以继续查看下一批，或告诉我关键词继续筛选。");
        }
        return AiToolResult.text(answer.toString(), pagingPayload(tables, limit, afterTableName, hasMore, nextAfterTableName));
    }

    private int limit(AiToolCall call) {
        Object value = arguments(call).get("limit");
        if (value instanceof Number number) {
            return bounded(number.intValue());
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return bounded(Integer.parseInt(text));
            } catch (NumberFormatException ignored) {
                return DEFAULT_LIMIT;
            }
        }
        return DEFAULT_LIMIT;
    }

    private int bounded(int value) {
        if (value < 1) {
            return DEFAULT_LIMIT;
        }
        return Math.min(value, MAX_LIMIT);
    }

    private String nextAfterTableName(List<TableMetadata> tables, boolean hasMore) {
        if (!hasMore || tables == null || tables.isEmpty()) {
            return "";
        }
        String tableName = tables.get(tables.size() - 1).getTableName();
        return tableName == null ? "" : tableName;
    }

    private Map<String, Object> pagingPayload(List<TableMetadata> tables,
                                              int limit,
                                              String afterTableName,
                                              boolean hasMore,
                                              String nextAfterTableName) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("limit", limit);
        payload.put("afterTableName", afterTableName == null ? "" : afterTableName);
        payload.put("hasMore", hasMore);
        payload.put("nextAfterTableName", nextAfterTableName == null ? "" : nextAfterTableName);
        payload.put("tables", tables.stream().map(this::tablePayload).toList());
        return payload;
    }

    private Map<String, Object> tablePayload(TableMetadata table) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tableName", table.getTableName());
        payload.put("tableType", table.getTableType());
        payload.put("tableComment", table.getTableComment());
        return payload;
    }

    private String firstString(Object... values) {
        for (Object value : values) {
            String text = value == null ? null : String.valueOf(value).trim();
            if (text != null && !text.isBlank()) {
                return text;
            }
        }
        return null;
    }

    private Map<String, Object> arguments(AiToolCall call) {
        return call == null || call.arguments() == null ? Map.of() : call.arguments();
    }
}
