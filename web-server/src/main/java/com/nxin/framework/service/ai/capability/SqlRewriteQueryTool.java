package com.nxin.framework.service.ai.capability;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.service.ai.MetadataFieldSelectionService;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SqlRewriteQueryTool implements AiCapabilityTool {
    private static final Logger log = LoggerFactory.getLogger(SqlRewriteQueryTool.class);
    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile("`?([A-Za-z_][A-Za-z0-9_]*)`?\\s*表?");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("`([A-Za-z_][A-Za-z0-9_]*)`|\\b([A-Za-z_][A-Za-z0-9_]*)\\b");
    private static final Set<String> TABLE_NAME_STOPWORDS = Set.of(
            "select", "from", "where", "join", "left", "right", "inner", "outer", "full", "on", "and", "or",
            "group", "order", "by", "limit", "with", "as", "sql", "table", "tables", "view", "views"
    );
    @Autowired
    private SqlRewriteService sqlRewriteService;
    @Autowired(required = false)
    private SqlRewriteLlmService sqlRewriteLlmService;
    @Autowired(required = false)
    private SqlDiffService sqlDiffService;
    @Autowired(required = false)
    private TableMetadataMapper tableMetadataMapper;
    @Autowired(required = false)
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired(required = false)
    private MetadataFieldSelectionService fieldSelectionService;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "sql.generate_sql",
                """
                为当前节点的 SQL 表单字段生成或改写查询 SQL。可基于用户明确的物理表名生成初始 SELECT，也可基于当前表单已有 SQL 做局部改写或调优，返回 node_form_suggestion。

                参数：
                - conditions：可选。追加到 WHERE 的条件数组，只填用户明确表达的条件。
                - limit：可选。用户明确要求写入 SQL LIMIT 子句的行数。
                - tableName：可选。用户明确提到的物理表名。
                - tableNames：可选。多张物理表或视图时填写字符串数组，按用户原始顺序保留。
                - rewriteInstruction：用用户原话概括改写目标。
                - sqlIntent：可选。概括 SQL 改写类型。
                不要填写表单字段路径；不要把"记录限制数"转换成 SQL LIMIT。

                边界：只改写当前组件 SQL 文本建议；不执行 SQL、不预览业务数据、不保存表单、不修改其他节点、不生成画布。当前节点没有 SQL 且没有明确表名时返回空 suggestions 并说明需要先确认表。
                """,
                Map.of(
                        "conditions", "可选。追加到 WHERE 的条件数组，只填用户明确表达的条件。",
                        "limit", "可选。用户明确要求写入 SQL LIMIT 子句的行数。",
                        "tableNames", "可选。用户明确提到多张物理表或视图时填写字符串数组；表名必须来自用户输入或已确认 metadata，不要编造。",
                        "rewriteInstruction", "可选。用户原话中的 SQL 改写要求摘要。",
                        "sqlIntent", "可选。SQL 改写意图摘要。"
                ),
                new AiToolMetadata(
                        "NODE_FORM", "sql", "GENERATE_SQL",
                        List.of("CURRENT_COMPONENT"),
                        List.of("CURRENT_SQL_FORM_PATH", "node_form_suggestion"),
                        true, false, 85,
                        List.of("基于当前已有 SQL 追加条件、LIMIT 或做局部查询改写时使用。"),
                        List.of("DATASOURCE"),
                        List.of("explicitTableNames"),
                        "node_form_suggestion",
                        List.of()
                )
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        NodeRuntimeFactResolver.NodeRuntimeFact sqlFact =
                RuntimeFactBindings.fact(runtimeFactResolver, context, "sql");
        boolean supported = sqlFact.sourcePath() != null && !sqlFact.sourcePath().isBlank();
        log.info("AI SQL工具可用性 requestId={}, componentType={}, supported={}, sqlSourcePath={}, sqlPresent={}",
                requestId(context), componentType(context), supported, sqlFact.sourcePath(), sqlFact.present());
        return supported;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        NodeRuntimeFactResolver.NodeRuntimeFact sqlFact = sqlFact(context);
        String currentSql = firstString(sqlFact.value());
        if (currentSql == null || currentSql.isBlank() || isDefaultSqlTemplate(currentSql)) {
            return generateInitialQuery(context, call, sqlFact);
        }

        Integer limit = intValue(firstPresent(
                call.arguments().get("limit"),
                call.arguments().get("maxRows")
        ));
        List<String> conditions = listValue(call.arguments().get("conditions"));
        String rewriteInstruction = firstString(call.arguments().get("rewriteInstruction"), call.reason(), context.request().getMessage());
        MetadataSnapshot metadata = metadata(context, currentSql);

        if (limit != null || !conditions.isEmpty()) {
            SqlRewriteService.RewriteResult rewrite = sqlRewriteService.rewrite(currentSql, limit, conditions);
            if (!rewrite.changed()) {
                return emptySuggestion("当前 SQL 与识别到的改写要求一致，暂时没有生成新的 SQL 建议。");
            }
            String explanation = explain(
                    currentSql,
                    rewrite.sql(),
                    firstNonBlank(rewriteInstruction, "已根据用户对当前 SQL 的调整要求生成新的表输入 SQL。"),
                    changedParts(limit, conditions)
            );
            return suggestion(sqlFact.sourcePath(), rewrite.sql(), explanation, call.confidence(), metadata);
        }

        if (rewriteInstruction == null || rewriteInstruction.isBlank() || sqlRewriteLlmService == null) {
            return emptySuggestion("我还没有识别到可执行的 SQL 改写参数。请明确要添加的条件、LIMIT 或具体 SQL 调整。");
        }

        SqlRewriteLlmService.RewriteResponse rewrite = sqlRewriteLlmService.rewrite(
                currentSql,
                context.request().getMessage(),
                componentType(context),
                metadata.tables(),
                metadata.fields(),
                rewriteInstruction
        );
        if (rewrite.rewrittenSql() == null || rewrite.rewrittenSql().isBlank()) {
            return emptySuggestion("复杂 SQL 改写没有返回可应用的查询结果。请补充更明确的 SQL 调整要求。");
        }
        String explanation = explain(
                currentSql,
                rewrite.rewrittenSql(),
                firstNonBlank(rewrite.explanation(), "已根据用户要求完成 SQL 改写。"),
                rewrite.changedParts()
        );
        return suggestion(sqlFact.sourcePath(), rewrite.rewrittenSql(), explanation, call.confidence(), metadata);
    }

    private AiToolResult emptySuggestion(String explanation) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("suggestions", List.of());
        payload.put("explanation", explanation);
        payload.put("confidence", 0.0);
        payload.put("hasMetadata", false);
        // text 留空：explanation 由 formSuggestion 卡片承载，避免对话气泡与卡片重复显示同一段文字。
        return AiToolResult.formSuggestion("", payload);
    }

    private AiToolResult suggestion(String targetPath, String sql, String explanation, double confidence, MetadataSnapshot metadata) {
        // 单个建议项的 explanation 留空：顶层 payload.explanation 已是整体说明，
        // item.explanation 再放同一字符串会让前端在卡片标题下和卡片项内重复渲染。
        FormSuggestionResult.Item item = new FormSuggestionResult.Item(
                "调整当前 SQL",
                targetPath,
                sql,
                "",
                confidence
        );
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("suggestions", List.of(item));
        payload.put("explanation", explanation);
        payload.put("confidence", confidence);
        payload.put("hasMetadata", metadata.hasMetadata());
        payload.put("tables", metadata.tables());
        payload.put("fields", metadata.fields());
        // text 留空：explanation 由 formSuggestion 卡片承载，避免对话气泡与卡片重复显示同一段文字。
        return AiToolResult.formSuggestion("", payload);
    }

    private AiToolResult generateInitialQuery(AiToolContext context,
                                              AiToolCall call,
                                              NodeRuntimeFactResolver.NodeRuntimeFact sqlFact) {
        Long datasourceId = RuntimeFactBindings.longFact(runtimeFactResolver, context, "datasource");
        if (datasourceId == null) {
            return emptySuggestion("当前表输入节点还没有绑定数据源，无法根据元数据生成 SQL。请先选择数据源。");
        }
        List<String> tableNames = tableNames(context, call);
        if (tableNames.isEmpty()) {
            return emptySuggestion("当前表输入节点还没有 SQL，也没有识别到明确的物理表名。请先说明要查询哪张表。");
        }
        if (tableNames.size() > 1) {
            return generateMultiTableInitialQuery(context, call, sqlFact, datasourceId, tableNames);
        }
        String tableName = tableNames.get(0);
        MetadataSnapshot metadata = loadMetadata(datasourceId, tableName);
        if (!metadata.hasMetadata()) {
            return emptySuggestion("当前数据源元数据中没有找到表 `" + tableName + "` 或其字段，无法生成可校验 SQL。");
        }
        MetadataFieldSelectionService.QueryFieldBinding binding = metadataFieldSelectionService().bindQuery(
                metadata.tables().get(0),
                metadata.fields(),
                bindingGoal(context, call)
        );
        if (!binding.resolved()) {
            return emptySuggestion(binding.clarificationMessage() == null || binding.clarificationMessage().isBlank()
                    ? "当前字段语义绑定不完整，无法生成可校验 SQL。"
                    : binding.clarificationMessage());
        }
        String sql = buildAggregateSql(metadata.tables().get(0), binding);
        String explanation = buildAggregateExplanation(binding, firstNonBlank(binding.reason(), "已根据用户目标和字段元数据完成语义绑定，并生成表输入 SQL。"));
        return suggestion(sqlFact.sourcePath(), sql, explanation, call.confidence(), metadata);
    }

    private AiToolResult generateMultiTableInitialQuery(AiToolContext context,
                                                        AiToolCall call,
                                                        NodeRuntimeFactResolver.NodeRuntimeFact sqlFact,
                                                        Long datasourceId,
                                                        List<String> tableNames) {
        if (sqlRewriteLlmService == null) {
            return emptySuggestion("多表 SQL 生成需要模型改写能力，当前模型服务不可用。");
        }
        MetadataSnapshot metadata = loadMetadata(datasourceId, tableNames);
        log.info("AI SQL多表生成元数据检查 requestId={}, datasourceId={}, requestedTables={}, foundTables={}, fieldsCount={}",
                requestId(context), datasourceId, tableNames, metadata.tables().size(), metadata.fields().size());
        if (metadata.tables().size() < tableNames.size() || metadata.fields().isEmpty()) {
            return emptySuggestion("当前数据源元数据没有完整覆盖这些表或视图，无法生成可校验的多表 SQL：" + String.join("、", tableNames));
        }
        SqlRewriteLlmService.RewriteResponse rewrite = sqlRewriteLlmService.rewrite(
                "",
                context.request().getMessage(),
                componentType(context),
                metadata.tables(),
                metadata.fields(),
                firstNonBlank(
                        stringValue(call.arguments().get("userGoal")),
                        stringValue(call.arguments().get("rewriteInstruction")),
                        call.reason(),
                        context.request().getMessage()
                )
        );
        if (rewrite.rewrittenSql() == null || rewrite.rewrittenSql().isBlank()) {
            return emptySuggestion("多表 SQL 生成没有返回可应用的查询结果。请补充关联条件或输出字段。");
        }
        String explanation = firstNonBlank(
                rewrite.explanation(),
                "已根据用户指定的多张表/视图和字段元数据生成初始查询 SQL。"
        );
        return suggestion(sqlFact.sourcePath(), rewrite.rewrittenSql(), explanation, call.confidence(), metadata);
    }

    private String bindingGoal(AiToolContext context, AiToolCall call) {
        return firstNonBlank(
                stringValue(call.arguments().get("userGoal")),
                stringValue(call.arguments().get("rewriteInstruction")),
                call.reason(),
                context.request().getMessage()
        );
    }

    private MetadataFieldSelectionService metadataFieldSelectionService() {
        if (fieldSelectionService == null) {
            fieldSelectionService = new MetadataFieldSelectionService();
        }
        return fieldSelectionService;
    }

    private MetadataSnapshot loadMetadata(Long datasourceId, String tableName) {
        if (tableMetadataMapper == null || fieldMetadataMapper == null) {
            return new MetadataSnapshot(List.of(), List.of());
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .eq(TableMetadata::getTableName, tableName));
        if (tables == null || tables.isEmpty()) {
            return new MetadataSnapshot(List.of(), List.of());
        }
        TableMetadata table = tables.stream()
                .max(Comparator.comparingInt(item -> item.getTableName() == null ? 0 : item.getTableName().length()))
                .orElse(tables.get(0));
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .eq(FieldMetadata::getTableMetadataId, table.getId())
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(FieldMetadata::getOrdinalPosition));
        return new MetadataSnapshot(List.of(table), fields == null ? List.of() : fields);
    }

    private MetadataSnapshot loadMetadata(Long datasourceId, List<String> tableNames) {
        if (tableMetadataMapper == null || fieldMetadataMapper == null || tableNames == null || tableNames.isEmpty()) {
            return new MetadataSnapshot(List.of(), List.of());
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .in(TableMetadata::getTableName, tableNames));
        if (tables == null || tables.isEmpty()) {
            return new MetadataSnapshot(List.of(), List.of());
        }
        Map<String, TableMetadata> byName = new LinkedHashMap<>();
        for (TableMetadata table : tables) {
            if (table.getTableName() != null && !table.getTableName().isBlank()) {
                byName.putIfAbsent(table.getTableName(), table);
            }
        }
        List<TableMetadata> ordered = tableNames.stream()
                .map(byName::get)
                .filter(Objects::nonNull)
                .toList();
        List<Long> tableIds = ordered.stream()
                .map(TableMetadata::getId)
                .filter(Objects::nonNull)
                .toList();
        if (tableIds.isEmpty()) {
            return new MetadataSnapshot(ordered, List.of());
        }
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .in(FieldMetadata::getTableMetadataId, tableIds)
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(FieldMetadata::getTableMetadataId)
                        .orderByAsc(FieldMetadata::getOrdinalPosition));
        return new MetadataSnapshot(ordered, fields == null ? List.of() : fields);
    }

    private String buildAggregateSql(TableMetadata table,
                                     MetadataFieldSelectionService.QueryFieldBinding binding) {
        FieldMetadata groupBy = binding.groupBy();
        FieldMetadata measure = binding.measure();
        String aggregation = binding.aggregation() == null || binding.aggregation().isBlank()
                ? "sum" : binding.aggregation().toLowerCase(java.util.Locale.ROOT);
        String alias = aggregateAlias(measure, aggregation);
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT ").append(groupBy.getFieldName())
                .append(", ").append(aggregation.toUpperCase(java.util.Locale.ROOT))
                .append("(").append(measure.getFieldName()).append(") AS ").append(alias)
                .append("\nFROM ").append(table.getTableName());
        List<MetadataFieldSelectionService.QueryFilter> filters = binding.filters() == null ? List.of() : binding.filters();
        for (int index = 0; index < filters.size(); index++) {
            sql.append(index == 0 ? "\nWHERE " : "\n  AND ")
                    .append(renderFilter(filters.get(index)));
        }
        sql.append("\nGROUP BY ").append(groupBy.getFieldName());
        return sql.toString();
    }

    private String aggregateAlias(FieldMetadata measure, String aggregation) {
        // 默认使用 aggregation_fieldName 形式的安全英文标识符，避免中文/特殊字符导致 SQL 方言不兼容。
        // 字段注释只进 explanation，不进 alias。
        String fieldName = measure.getFieldName();
        if (fieldName == null || fieldName.isBlank()) {
            return aggregation;
        }
        return aggregation + "_" + fieldName;
    }

    private String buildAggregateExplanation(MetadataFieldSelectionService.QueryFieldBinding binding, String fallback) {
        if (binding == null || binding.measure() == null) {
            return fallback;
        }
        FieldMetadata measure = binding.measure();
        String comment = measure.getFieldComment();
        if (comment == null || comment.isBlank()) {
            return fallback;
        }
        return fallback + " 度量字段 `" + measure.getFieldName() + "`（" + comment + "）的聚合别名为 `"
                + aggregateAlias(measure, binding.aggregation() == null || binding.aggregation().isBlank()
                        ? "sum" : binding.aggregation().toLowerCase(java.util.Locale.ROOT)) + "`。";
    }

    private String renderFilter(MetadataFieldSelectionService.QueryFilter filter) {
        if ("IN".equalsIgnoreCase(filter.operator())) {
            return filter.fieldName() + " IN " + sqlInLiteral(filter.value());
        }
        return filter.fieldName() + " " + filter.operator() + " " + sqlLiteral(filter.value());
    }

    private String sqlLiteral(String value) {
        if (value == null) {
            return "NULL";
        }
        String text = value.trim();
        if (text.matches("-?\\d+(\\.\\d+)?")) {
            return text;
        }
        if ("null".equalsIgnoreCase(text)) {
            return "NULL";
        }
        if (text.startsWith("'") && text.endsWith("'")) {
            return text;
        }
        return "'" + text.replace("'", "''") + "'";
    }

    private String sqlInLiteral(String value) {
        if (value == null || value.isBlank()) {
            return "(NULL)";
        }
        String text = value.trim();
        if (text.startsWith("(") && text.endsWith(")")) {
            return text;
        }
        return "(" + java.util.Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .map(this::sqlLiteral)
                .reduce((left, right) -> left + ", " + right)
                .orElse("NULL") + ")";
    }

    private String tableNameFromMessage(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        Matcher matcher = TABLE_NAME_PATTERN.matcher(message);
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (candidate != null && candidate.contains("_")) {
                return candidate;
            }
        }
        return null;
    }

    private List<String> tableNames(AiToolContext context, AiToolCall call) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        addNames(names, call.arguments().get("tableNames"));
        addNames(names, call.arguments().get("table_names"));
        addNames(names, call.arguments().get("tables"));
        addNames(names, call.arguments().get("tableName"));
        addNames(names, call.arguments().get("table_name"));
        addNames(names, call.arguments().get("table"));
        addNames(names, RuntimeFactBindings.textFact(runtimeFactResolver, context, "table"));
        addNames(names, firstSemanticValue(context, "confirmed", "tables"));
        addNames(names, tableNamesFromMessage(context.request().getMessage()));
        return names.stream().toList();
    }

    private void addNames(Set<String> names, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                addNames(names, item);
            }
            return;
        }
        String text = stringValue(value);
        if (text == null || text.isBlank()) {
            return;
        }
        for (String item : text.split("[,，、/|;；\\s]+")) {
            String normalized = stripSqlQuote(item);
            if (looksLikeTableName(normalized)) {
                names.add(normalized);
            }
        }
    }

    private List<String> tableNamesFromMessage(String message) {
        if (message == null || message.isBlank()) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        Matcher matcher = IDENTIFIER_PATTERN.matcher(message);
        while (matcher.find()) {
            String candidate = firstNonBlank(matcher.group(1), matcher.group(2));
            if (looksLikeTableName(candidate)) {
                names.add(stripSqlQuote(candidate));
            }
        }
        return names;
    }

    private boolean looksLikeTableName(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String text = stripSqlQuote(value);
        if (!text.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            return false;
        }
        return !TABLE_NAME_STOPWORDS.contains(text.toLowerCase(java.util.Locale.ROOT));
    }

    private String tableNameFromSql(String sql) {
        if (sql == null || sql.isBlank()) {
            return null;
        }
        Matcher matcher = Pattern.compile("(?i)\\bfrom\\s+`?([A-Za-z_][A-Za-z0-9_]*)`?").matcher(sql);
        return matcher.find() ? matcher.group(1) : null;
    }

    private boolean isDefaultSqlTemplate(String sql) {
        if (sql == null || sql.isBlank()) {
            return false;
        }
        String normalized = sql.replaceAll("\\s+", " ").trim().toLowerCase(java.util.Locale.ROOT);
        return normalized.contains("<values>")
                || normalized.contains("<table_name>")
                || normalized.contains("<conditions>")
                || normalized.contains("${table}")
                || normalized.contains("${columns}");
    }

    private String explain(String currentSql, String rewrittenSql, String baseExplanation, List<String> changedParts) {
        if (sqlDiffService == null) {
            return baseExplanation;
        }
        return sqlDiffService.buildExplanation(currentSql, rewrittenSql, baseExplanation, changedParts);
    }

    private List<String> changedParts(Integer limit, List<String> conditions) {
        java.util.ArrayList<String> parts = new java.util.ArrayList<>();
        if (conditions != null && !conditions.isEmpty()) {
            parts.add("增加条件 " + String.join(" AND ", conditions));
        }
        if (limit != null && limit > 0) {
            parts.add("增加 LIMIT " + limit);
        }
        return parts;
    }

    @SuppressWarnings("unchecked")
    private MetadataSnapshot metadata(AiToolContext context, String currentSql) {
        Object rawTables = context.nodeContext().get("metadataTables");
        Object rawFields = context.nodeContext().get("metadataFields");
        List<TableMetadata> tables = rawTables instanceof List<?> list ? (List<TableMetadata>) list : List.of();
        List<FieldMetadata> fields = rawFields instanceof List<?> list ? (List<FieldMetadata>) list : List.of();
        MetadataSnapshot snapshot = new MetadataSnapshot(tables, fields);
        if (snapshot.hasMetadata()) {
            return snapshot;
        }
        Long datasourceId = RuntimeFactBindings.longFact(runtimeFactResolver, context, "datasource");
        String tableName = tableNameFromSql(currentSql);
        if (datasourceId == null || tableName == null || tableName.isBlank()) {
            return snapshot;
        }
        return loadMetadata(datasourceId, tableName);
    }

    private String componentType(AiToolContext context) {
        Object componentType = context.nodeContext().get("componentType");
        if (componentType == null && context.session() != null) {
            componentType = context.session().getComponentType();
        }
        return componentType == null ? "" : String.valueOf(componentType);
    }

    private String requestId(AiToolContext context) {
        return context == null || context.request() == null ? "" : String.valueOf(context.request().getRequestId());
    }

    private List<String> listValue(Object value) {
        if (value instanceof String text) {
            return text.isBlank() ? List.of() : List.of(text.trim());
        }
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(item -> item == null ? "" : String.valueOf(item).trim())
                .filter(item -> !item.isBlank())
                .distinct()
                .toList();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private Integer intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = stringValue(value);
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstSemanticValue(AiToolContext context, String section, String key) {
        Object rawSection = context.semanticState().get(section);
        if (!(rawSection instanceof Map<?, ?> map)) {
            return null;
        }
        Object rawValue = map.get(key);
        if (rawValue instanceof List<?> list && !list.isEmpty()) {
            return stringValue(list.get(0));
        }
        return stringValue(rawValue);
    }

    private String firstString(Object... values) {
        for (Object value : values) {
            String text = stringValue(value);
            if (text != null && !text.isBlank()) {
                return stripSqlQuote(text);
            }
        }
        return null;
    }

    private String stripSqlQuote(String value) {
        String text = value.trim();
        while ((text.startsWith("`") && text.endsWith("`"))
                || (text.startsWith("\"") && text.endsWith("\""))) {
            text = text.substring(1, text.length() - 1).trim();
        }
        return text;
    }

    private NodeRuntimeFactResolver.NodeRuntimeFact sqlFact(AiToolContext context) {
        return RuntimeFactBindings.fact(runtimeFactResolver, context, "sql");
    }

    private String normalizeResource(Object value) {
        String text = stringValue(value);
        return text == null ? "" : text.trim().toLowerCase(java.util.Locale.ROOT).replace("_", "");
    }

    private record MetadataSnapshot(List<TableMetadata> tables, List<FieldMetadata> fields) {
        boolean hasMetadata() {
            return tables != null && !tables.isEmpty() && fields != null && !fields.isEmpty();
        }
    }
}
