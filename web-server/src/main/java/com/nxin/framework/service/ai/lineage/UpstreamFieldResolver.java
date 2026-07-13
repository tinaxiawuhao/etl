package com.nxin.framework.service.ai.lineage;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.service.ai.CanvasSnapshotService;
import com.nxin.framework.service.ai.lineage.SqlColumnSourceResolver.EnrichedField;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 上游字段溯源解析器：从画布上游节点追溯字段注释。
 *
 * DAG 保证拓扑无环，但仍用 visited set 防御脏画布/自引用/重复 incoming 等异常结构。
 * maxNodes=50 作为性能保护，覆盖 95% 真实场景，超出则优雅降级（返回部分结果）。
 *
 * 按上游组件 componentType 分派四类策略：
 * 1. TableInputMeta → 调 SqlColumnSourceResolver 解析 SQL 反溯源 basic_field_metadata（HIGH/METADATA）
 * 2. 重命名型（SelectValues/SetValueField/ReplaceString/StringCut/ValueMapper/JavaScript(rename=N)）→
 *    解析 form 内 source→target 映射，递归向上找 source 的 comment 挂到 target（HIGH/继承）
 * 3. pass-through（FilterRows/SwitchCase/SortRows/UniqueRows 等）→ 递归向上找（继承上游 comment）
 * 4. 新建字段型（Constant/Calculator/DataGrid/RowGenerator/RandomValue/GetVariable 等）→
 *    读 form 字段名，无 comment（LOW/NONE）
 * 5. 文件输入型（CsvInput/ExcelInput/JsonInput）→ 读 form 字段名，无 comment（LOW/NONE）
 */
@Service
public class UpstreamFieldResolver {

    private static final Logger log = LoggerFactory.getLogger(UpstreamFieldResolver.class);

    /** 性能保护：递归访问节点总数上限，超出后优雅降级。 */
    private static final int MAX_NODES = 50;

    /** TableInput 类组件：通过 SQL 解析反溯源。 */
    private static final Set<String> SQL_SOURCE_COMPONENTS = Set.of("TableInputMeta");

    /** pass-through 组件：字段透传，递归向上游追溯。 */
    private static final Set<String> PASSTHROUGH_COMPONENTS = Set.of(
            "FilterRowsMeta", "SwitchCaseMeta", "SortRowsMeta", "UniqueRowsMeta",
            "UniqueRowsByHashSetMeta", "DummyTransMeta", "DetectEmptyStreamMeta",
            "DetectLastRowMeta", "WriteToLogMeta", "BlockUntilStepsFinishMeta",
            "AppendMeta", "MergeRowsMeta", "SortedMergeMeta"
    );

    /** 重命名型组件：form 内有 source→target 映射，需要解析后递归追溯 source。 */
    private static final Set<String> RENAME_COMPONENTS = Set.of(
            "SelectValuesMeta", "SetValueFieldMeta", "ReplaceStringMeta",
            "StringCutMeta", "ValueMapperMeta", "JavaScriptMeta"
    );

    /** 新建字段型组件：form 内有字段名声明，但无 comment 可追溯。 */
    private static final Set<String> GENERATED_FIELD_COMPONENTS = Set.of(
            "ConstantMeta", "CalculatorMeta", "DataGridMeta", "RowGeneratorMeta",
            "RandomValueMeta", "GetVariableMeta", "ConcatFieldsMeta",
            "SplitFieldToRowsMeta", "FieldSplitterMeta"
    );

    /** 文件输入型组件：字段来自文件，无 comment 概念。 */
    private static final Set<String> FILE_INPUT_COMPONENTS = Set.of(
            "CsvInputMeta", "ExcelInputMeta", "JsonInputMeta", "ParGzipCsvInputMeta"
    );

    @Autowired
    private CanvasSnapshotService canvasSnapshotService;
    @Autowired
    private SqlColumnSourceResolver sqlColumnSourceResolver;

    /**
     * 解析上游字段：从 nodeContext.upstreamNodeIds 出发，DFS 追溯每个上游节点的输出字段。
     *
     * @param request             AI 请求（含 canvasSnapshot）
     * @param upstreamNodeIds     上游节点 ID 列表（来自 nodeContext）
     * @param fallbackDatasourceId 兜底数据源 ID（上游节点未声明时用）
     * @return 富字段列表；解析失败或超限时返回部分结果
     */
    public List<EnrichedField> resolve(AiChatDtos.Chat request,
                                         List<String> upstreamNodeIds,
                                         Long fallbackDatasourceId) {
        if (upstreamNodeIds == null || upstreamNodeIds.isEmpty() || request == null) {
            return List.of();
        }
        String snapshot = request.getCanvasSnapshot();
        if (snapshot == null || snapshot.isBlank()) {
            return List.of();
        }
        Map<String, Object> canvasGraph;
        try {
            canvasGraph = canvasSnapshotService.toGraph(snapshot);
        } catch (RuntimeException error) {
            log.warn("解析画布失败，无法追溯上游字段 requestId={}", request.getRequestId(), error);
            return List.of();
        }
        Map<String, Map<String, Object>> nodeIndex = indexNodes(canvasGraph);
        if (nodeIndex.isEmpty()) {
            return List.of();
        }
        ResolveContext ctx = new ResolveContext(nodeIndex, fallbackDatasourceId);
        List<EnrichedField> merged = new ArrayList<>();
        for (String upstreamId : upstreamNodeIds) {
            merged.addAll(resolveNode(upstreamId, ctx));
        }
        return dedupByName(merged);
    }

    /**
     * 从画布快照中推导当前节点的上游节点 ID 列表。
     *
     * 当 nodeContext 未显式提供 upstreamNodeIds（如用户手动搭建画布、未走 AI 流程编排）时，
     * 作为兜底从画布拓扑推导：解析画布 → 找到当前节点 → 读取其 incoming 边对应的 source 节点 ID。
     *
     * @param request      AI 请求（含 canvasSnapshot）
     * @param currentNodeId 当前节点 ID
     * @return 上游节点 ID 列表；画布缺失或节点不存在时返回空
     */
    public List<String> upstreamNodeIdsOf(AiChatDtos.Chat request, String currentNodeId) {
        if (currentNodeId == null || currentNodeId.isBlank() || request == null) {
            return List.of();
        }
        String snapshot = request.getCanvasSnapshot();
        if (snapshot == null || snapshot.isBlank()) {
            return List.of();
        }
        Map<String, Object> canvasGraph;
        try {
            canvasGraph = canvasSnapshotService.toGraph(snapshot);
        } catch (RuntimeException error) {
            log.warn("解析画布失败，无法推导上游节点 requestId={}", request.getRequestId(), error);
            return List.of();
        }
        Map<String, Map<String, Object>> nodeIndex = indexNodes(canvasGraph);
        if (nodeIndex.isEmpty()) {
            return List.of();
        }
        Map<String, Object> currentNode = nodeIndex.get(currentNodeId);
        if (currentNode == null) {
            return List.of();
        }
        return readUpstreamIds(currentNode);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, Object>> indexNodes(Map<String, Object> canvasGraph) {
        Object nodesRaw = canvasGraph.get("nodes");
        if (!(nodesRaw instanceof List<?> nodesList) || nodesList.isEmpty()) {
            return Map.of();
        }
        Map<String, Map<String, Object>> index = new LinkedHashMap<>();
        for (Object node : nodesList) {
            if (node instanceof Map<?, ?> map && map.get("id") instanceof String id) {
                index.put(id, (Map<String, Object>) map);
            }
        }
        return index;
    }

    /**
     * DFS 解析单个节点：返回该节点输出的富字段列表。
     * visited set 防环；超 maxNodes 后优雅降级（返回空，由调用方从 lineageState 兜底）。
     */
    private List<EnrichedField> resolveNode(String nodeId, ResolveContext ctx) {
        if (nodeId == null || nodeId.isBlank()) {
            return List.of();
        }
        if (ctx.visited.contains(nodeId)) {
            return List.of();
        }
        if (ctx.visited.size() >= MAX_NODES) {
            log.debug("上游节点追溯超过 {} 上限，优雅降级 nodeId={}", MAX_NODES, nodeId);
            return List.of();
        }
        ctx.visited.add(nodeId);
        Map<String, Object> node = ctx.nodeIndex.get(nodeId);
        if (node == null) {
            return List.of();
        }
        String componentType = textOrEmpty(node.get("componentType"));
        Object formRaw = node.get("form");
        Map<String, Object> form = (formRaw instanceof Map<?, ?> map)
                ? uncheckedCast(map)
                : Map.of();
        List<String> upstreamIds = readUpstreamIds(node);

        if (SQL_SOURCE_COMPONENTS.contains(componentType)) {
            return resolveFromSqlSource(form, ctx);
        }
        if (PASSTHROUGH_COMPONENTS.contains(componentType)) {
            return resolveFromPassthrough(upstreamIds, ctx);
        }
        if (RENAME_COMPONENTS.contains(componentType)) {
            return resolveFromRename(componentType, form, upstreamIds, ctx);
        }
        if (GENERATED_FIELD_COMPONENTS.contains(componentType)) {
            return resolveFromGeneratedFields(componentType, form);
        }
        if (FILE_INPUT_COMPONENTS.contains(componentType)) {
            return resolveFromFileInput(form);
        }
        // 未知组件：尝试 pass-through 兜底（递归上游）
        return resolveFromPassthrough(upstreamIds, ctx);
    }

    // ---------- 策略 1: TableInput（SQL 反溯源）----------

    private List<EnrichedField> resolveFromSqlSource(Map<String, Object> form, ResolveContext ctx) {
        String sql = textOrEmpty(form.get("sql"));
        if (sql.isBlank()) {
            return List.of();
        }
        Long datasourceId = parseLong(form.get("datasource"));
        Long effective = datasourceId != null ? datasourceId : ctx.fallbackDatasourceId;
        if (effective == null) {
            return List.of();
        }
        try {
            return sqlColumnSourceResolver.resolve(sql, effective);
        } catch (RuntimeException error) {
            log.warn("SQL 解析失败 sql={}, error={}", abbreviate(sql), error.getMessage());
            return List.of();
        }
    }

    // ---------- 策略 2: pass-through（递归上游）----------

    private List<EnrichedField> resolveFromPassthrough(List<String> upstreamIds, ResolveContext ctx) {
        if (upstreamIds.isEmpty()) {
            return List.of();
        }
        List<EnrichedField> merged = new ArrayList<>();
        for (String upstreamId : upstreamIds) {
            merged.addAll(resolveNode(upstreamId, ctx));
        }
        return merged;
    }

    // ---------- 策略 3: 重命名型（解析 source→target 映射，递归追溯 source）----------

    private List<EnrichedField> resolveFromRename(String componentType,
                                                    Map<String, Object> form,
                                                    List<String> upstreamIds,
                                                    ResolveContext ctx) {
        Map<String, String> targetToSource = collectRenameMapping(componentType, form);
        if (targetToSource.isEmpty()) {
            // 无重命名映射 → 当作 pass-through 处理
            return resolveFromPassthrough(upstreamIds, ctx);
        }
        // 递归拿上游字段（含 comment）
        List<EnrichedField> upstreamFields = resolveFromPassthrough(upstreamIds, ctx);
        // 按映射把 source 的 comment 挂到 target 名下
        List<EnrichedField> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : targetToSource.entrySet()) {
            String target = entry.getKey();
            String source = entry.getValue();
            EnrichedField matched = upstreamFields.stream()
                    .filter(field -> sameIdentifier(field.name(), source))
                    .findFirst()
                    .orElse(null);
            if (matched != null) {
                result.add(new EnrichedField(
                        target,
                        matched.comment(),
                        matched.type(),
                        source,
                        matched.sourceTable(),
                        matched.confidence(),
                        matched.commentSource()
                ));
            } else {
                // 上游找不到对应 source，降级为 LOW
                result.add(EnrichedField.unknown(target, source, ""));
            }
        }
        return result;
    }

    /**
     * 收集重命名型组件的 target→source 映射。
     * 各组件的 form 结构不同，需要分别解析。
     */
    @SuppressWarnings("unchecked")
    private Map<String, String> collectRenameMapping(String componentType, Map<String, Object> form) {
        Map<String, String> mapping = new LinkedHashMap<>();
        switch (componentType) {
            case "SelectValuesMeta" -> {
                // selects[].source/target，target 为空时回退 source
                Object selectsRaw = form.get("selects");
                if (selectsRaw instanceof List<?> selects) {
                    for (Object item : selects) {
                        if (!(item instanceof Map<?, ?> row)) continue;
                        String source = textOrEmpty(row.get("source"));
                        String target = textOrEmpty(row.get("target"));
                        if (source.isBlank()) continue;
                        String effectiveTarget = target.isBlank() ? source : target;
                        mapping.put(effectiveTarget, source);
                    }
                }
                // metaData[].source/target 也算重命名
                Object metaDataRaw = form.get("metaData");
                if (metaDataRaw instanceof List<?> metaData) {
                    for (Object item : metaData) {
                        if (!(item instanceof Map<?, ?> row)) continue;
                        String source = textOrEmpty(row.get("source"));
                        String target = textOrEmpty(row.get("target"));
                        if (source.isBlank()) continue;
                        String effectiveTarget = target.isBlank() ? source : target;
                        mapping.putIfAbsent(effectiveTarget, source);
                    }
                }
            }
            case "SetValueFieldMeta", "ReplaceStringMeta", "StringCutMeta" -> {
                // parameters[].source/target
                Object paramsRaw = form.get("parameters");
                if (paramsRaw instanceof List<?> params) {
                    for (Object item : params) {
                        if (!(item instanceof Map<?, ?> row)) continue;
                        String source = textOrEmpty(row.get("source"));
                        String target = textOrEmpty(row.get("target"));
                        if (source.isBlank()) continue;
                        String effectiveTarget = target.isBlank() ? source : target;
                        mapping.put(effectiveTarget, source);
                    }
                }
            }
            case "ValueMapperMeta" -> {
                // form.field（上游字段）→ form.target（输出字段）
                String source = textOrEmpty(form.get("field"));
                String target = textOrEmpty(form.get("target"));
                if (!source.isBlank()) {
                    String effectiveTarget = target.isBlank() ? source : target;
                    mapping.put(effectiveTarget, source);
                }
            }
            case "JavaScriptMeta" -> {
                // parameters[].field/name/rename：rename=N 时输出=field（透传）；rename=Y 时输出=name 但可追溯 field
                Object paramsRaw = form.get("parameters");
                if (paramsRaw instanceof List<?> params) {
                    for (Object item : params) {
                        if (!(item instanceof Map<?, ?> row)) continue;
                        String field = textOrEmpty(row.get("field"));
                        if (field.isBlank()) continue;
                        String name = textOrEmpty(row.get("name"));
                        String rename = textOrEmpty(row.get("rename"));
                        if ("Y".equalsIgnoreCase(rename) && !name.isBlank()) {
                            mapping.put(name, field);
                        } else {
                            mapping.put(field, field);
                        }
                    }
                }
            }
            default -> {
                // 未知重命名组件，返回空映射走 pass-through 兜底
            }
        }
        return mapping;
    }

    // ---------- 策略 4: 新建字段型（读 form 字段名，无 comment）----------

    private List<EnrichedField> resolveFromGeneratedFields(String componentType, Map<String, Object> form) {
        List<String> fieldNames = collectGeneratedFieldNames(componentType, form);
        List<EnrichedField> result = new ArrayList<>();
        for (String name : fieldNames) {
            result.add(EnrichedField.unknown(name, name, "GENERATED"));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<String> collectGeneratedFieldNames(String componentType, Map<String, Object> form) {
        List<String> names = new ArrayList<>();
        switch (componentType) {
            case "ConstantMeta", "DataGridMeta", "RowGeneratorMeta", "RandomValueMeta",
                 "GetVariableMeta", "FieldSplitterMeta" -> {
                Object paramsRaw = form.get("parameters");
                if (paramsRaw instanceof List<?> params) {
                    for (Object item : params) {
                        if (item instanceof Map<?, ?> row) {
                            String name = textOrEmpty(row.get("field"));
                            if (!name.isBlank()) names.add(name);
                        }
                    }
                }
            }
            case "CalculatorMeta" -> {
                Object calcsRaw = form.get("calculations");
                if (calcsRaw instanceof List<?> calcs) {
                    for (Object item : calcs) {
                        if (item instanceof Map<?, ?> row) {
                            String name = textOrEmpty(row.get("fieldName"));
                            if (!name.isBlank()) names.add(name);
                        }
                    }
                }
            }
            case "ConcatFieldsMeta" -> {
                String target = textOrEmpty(form.get("target"));
                if (!target.isBlank()) names.add(target);
            }
            case "SplitFieldToRowsMeta" -> {
                String target = textOrEmpty(form.get("target"));
                if (!target.isBlank()) names.add(target);
                String lineName = textOrEmpty(form.get("lineName"));
                if (!lineName.isBlank()) names.add(lineName);
            }
            default -> {
                // 未知组件：返回空
            }
        }
        return names;
    }

    // ---------- 策略 5: 文件输入型（读 form 字段名，无 comment）----------

    @SuppressWarnings("unchecked")
    private List<EnrichedField> resolveFromFileInput(Map<String, Object> form) {
        Object paramsRaw = form.get("parameters");
        if (!(paramsRaw instanceof List<?> params)) {
            return List.of();
        }
        List<EnrichedField> result = new ArrayList<>();
        for (Object item : params) {
            if (item instanceof Map<?, ?> row) {
                String name = textOrEmpty(row.get("field"));
                if (!name.isBlank()) {
                    result.add(EnrichedField.unknown(name, name, "FILE"));
                }
            }
        }
        return result;
    }

    // ---------- 工具方法 ----------

    @SuppressWarnings("unchecked")
    private List<String> readUpstreamIds(Map<String, Object> node) {
        Object raw = node.get("incoming");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                String id = String.valueOf(item).trim();
                if (!id.isEmpty()) result.add(id);
            }
        }
        return result;
    }

    private List<EnrichedField> dedupByName(List<EnrichedField> fields) {
        Map<String, EnrichedField> byName = new LinkedHashMap<>();
        for (EnrichedField field : fields) {
            byName.merge(field.name(), field, (existing, incoming) -> {
                // 保留 confidence 更高的
                return confidenceRank(incoming.confidence()) > confidenceRank(existing.confidence())
                        ? incoming : existing;
            });
        }
        return new ArrayList<>(byName.values());
    }

    private int confidenceRank(String confidence) {
        if (confidence == null) return 0;
        return switch (confidence.toUpperCase(Locale.ROOT)) {
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            case "LOW" -> 1;
            default -> 0;
        };
    }

    private boolean sameIdentifier(String a, String b) {
        return normalize(a).equals(normalize(b));
    }

    private String normalize(String value) {
        if (value == null) return "";
        return value.replace("`", "").replace("\"", "").trim().toLowerCase(Locale.ROOT);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> uncheckedCast(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    private String textOrEmpty(Object value) {
        if (value == null) return "";
        return String.valueOf(value).trim();
    }

    private Long parseLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) return null;
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String abbreviate(String text) {
        if (text == null) return "";
        return text.length() > 100 ? text.substring(0, 100) + "..." : text;
    }

    /** DFS 递归上下文：visited set + 节点索引 + 兜底数据源。 */
    private static class ResolveContext {
        final Map<String, Map<String, Object>> nodeIndex;
        final Long fallbackDatasourceId;
        final Set<String> visited = new HashSet<>();

        ResolveContext(Map<String, Map<String, Object>> nodeIndex, Long fallbackDatasourceId) {
            this.nodeIndex = nodeIndex;
            this.fallbackDatasourceId = fallbackDatasourceId;
        }
    }
}
