package com.nxin.framework.service.ai.capability.mapping;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.kettle.StepFields;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import com.nxin.framework.service.ai.capability.AiCapabilityTool;
import com.nxin.framework.service.ai.capability.AiToolCall;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolMetadata;
import com.nxin.framework.service.ai.capability.AiToolResult;
import com.nxin.framework.service.ai.capability.RuntimeFactBindings;
import com.nxin.framework.service.ai.lineage.SqlColumnSourceResolver.EnrichedField;
import com.nxin.framework.service.ai.lineage.UpstreamFieldResolver;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.service.kettle.StepFieldPreviewService;
import com.nxin.framework.utils.ZipUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 字段映射建议工具：自动匹配源字段（上游节点输出）与目标字段（当前节点目标表）。
 *
 * 工具执行流程：
 * 1. 从 lineageState.availableFields 或 SqlColumnSourceResolver 兜底解析获取源字段（富化后）
 * 2. 通过 RuntimeFactBindings 拿 B 节点 datasource + tableName，查 metadata 获取目标表字段
 * 3. 调用 FieldMappingMatcher 执行匹配算法
 * 4. 输出 fieldMappingData patch，通过 form.suggest_patch 通道应用
 *
 * 覆盖组件：TableOutputMeta / InsertUpdateMeta / UpdateMeta / SynchronizeAfterMergeMeta /
 *          DimensionLookupMeta / CombinationLookupMeta
 */
@Component
public class MappingSuggestMappingTool implements AiCapabilityTool {

    private static final Logger log = LoggerFactory.getLogger(MappingSuggestMappingTool.class);

    private static final List<String> SUPPORTED_COMPONENTS = List.of(
            "TableOutputMeta",
            "InsertUpdateMeta",
            "UpdateMeta",
            "SynchronizeAfterMergeMeta",
            "DimensionLookupMeta",
            "CombinationLookupMeta"
    );
    private static final String FIELD_MAPPING_PATH = "$.fieldMappingData";

    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private NodeRuntimeFactResolver runtimeFactResolver;
    @Autowired
    private UpstreamFieldResolver upstreamFieldResolver;
    @Autowired
    private FieldMappingMatcher fieldMappingMatcher;
    @Autowired(required = false)
    private FieldMappingLlmFallback llmFallback;
    @Autowired(required = false)
    private ShellService shellService;
    @Autowired(required = false)
    private StepFieldPreviewService stepFieldPreviewService;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "mapping.suggest_mapping",
                """
                自动匹配当前节点（表输出/插入更新/更新/维表查询等）的源字段与目标字段映射。

                参数：
                - sourceFields：可选。当上下文 lineageState.availableFields 已富化时，由后端自动填充；LLM 无需显式提供。
                - targetTable：可选。目标表名，默认从当前表单 tableName 读取。

                边界：只生成 fieldMappingData 表单修改建议；不执行 SQL、不修改其他节点、不访问业务表数据。
                匹配策略：comment 精确匹配优先 → comment 语义相似次之 → name 子串/同义词匹配 → type 兼容兜底。
                """,
                Map.of(
                        "sourceFields", "可选。源字段列表，后端自动从 lineageState 富化；LLM 不需要显式提供。",
                        "targetTable", "可选。目标表名，默认从当前表单 tableName 读取。"
                ),
                new AiToolMetadata(
                        "NODE_FORM", "form", "SUGGEST_MAPPING",
                        List.of("CURRENT_COMPONENT"), List.of("FORM_SCHEMA_PATH"),
                        false, false, 65,
                        List.of("自动匹配字段映射、字段对应关系、fieldMapping 时使用。"),
                        List.of("CURRENT_COMPONENT", "DATASOURCE", "TABLE"),
                        List.of("DATASOURCE", "TABLE"),
                        "node_form_suggestion",
                        List.of()
                )
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        String componentType = componentType(context);
        if (componentType == null || componentType.isBlank()) {
            return false;
        }
        return SUPPORTED_COMPONENTS.contains(componentType);
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        String componentType = componentType(context);
        // 1. 获取目标表字段
        Long datasourceId = RuntimeFactBindings.longFact(runtimeFactResolver, context, "datasource");
        if (datasourceId == null) {
            return emptySuggestion("当前节点还没有绑定数据源，无法查询目标表字段。请先选择数据源。");
        }
        String tableName = RuntimeFactBindings.textFact(runtimeFactResolver, context, "table");
        if (tableName == null || tableName.isBlank()) {
            return emptySuggestion("当前节点还没有选择目标表，无法查询目标表字段。请先选择目标表。");
        }
        List<FieldMetadata> targetFieldMetas = loadTargetFields(datasourceId, tableName);
        if (targetFieldMetas.isEmpty()) {
            return emptySuggestion("目标表 `" + tableName + "` 在元数据中没有字段记录。请先同步该表的元数据。");
        }
        List<FieldMappingMatcher.TargetField> targetFields = targetFieldMetas.stream()
                .map(field -> FieldMappingMatcher.TargetField.of(
                        field.getFieldName(),
                        field.getFieldComment(),
                        field.getFieldType()))
                .toList();

        // 2. 获取源字段（优先从 lineageState 已富化数据，兜底走 SqlColumnSourceResolver）
        List<EnrichedField> sourceFields = resolveSourceFields(context, datasourceId);
        if (sourceFields.isEmpty()) {
            return emptySuggestion("无法获取上游节点的字段信息。请确保上游节点（如 TableInput）已配置 SQL 并选择数据源。");
        }

        // 3. 执行匹配
        List<FieldMappingMatcher.FieldMatch> matches = fieldMappingMatcher.match(sourceFields, targetFields);
        int algorithmMatched = (int) matches.stream().filter(FieldMappingMatcher.FieldMatch::matched).count();
        // 3.1 LLM 兜底：对算法未匹配的残差字段，调用 LLM 语义匹配
        matches = mergeLlmFallback(matches, sourceFields, targetFields);
        long matchedCount = matches.stream().filter(FieldMappingMatcher.FieldMatch::matched).count();
        long unmatchedCount = matches.size() - matchedCount;
        long llmMatched = matchedCount - algorithmMatched;

        // 4. 构造 fieldMappingData（仅保留已匹配项，未匹配项不生成空行）
        List<Map<String, Object>> fieldMappingData = new ArrayList<>();
        for (FieldMappingMatcher.FieldMatch match : matches) {
            if (!match.matched()) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("source", match.sourceField());
            row.put("target", match.targetField());
            fieldMappingData.add(row);
        }

        // 5. 输出 patch
        StringBuilder explanation = new StringBuilder();
        explanation.append("已匹配 ").append(matchedCount).append("/").append(matches.size()).append(" 个字段。");
        if (llmMatched > 0) {
            explanation.append("其中 ").append(llmMatched).append(" 个由 LLM 语义匹配补充。");
        }
        if (unmatchedCount > 0) {
            explanation.append("其中 ").append(unmatchedCount).append(" 个未找到匹配目标字段。");
        }
        explanation.append("\n匹配策略：comment 精确匹配 -> comment 语义相似 -> name 子串匹配 -> type 兼容");
        if (llmMatched > 0) {
            explanation.append(" -> LLM 语义兜底。");
        } else {
            explanation.append("。");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("suggestions", List.of(new FormSuggestionResult.Item(
                "自动匹配字段映射",
                FIELD_MAPPING_PATH,
                fieldMappingData,
                "",
                call.confidence()
        )));
        payload.put("explanation", explanation.toString());
        payload.put("confidence", call.confidence());
        payload.put("hasMetadata", false);
        payload.put("matchDetails", matches.stream()
                .map(FieldMappingMatcher.FieldMatch::toMap)
                .toList());
        return AiToolResult.formSuggestion("", payload);
    }

    /**
     * 对算法未匹配的残差字段调用 LLM 语义兜底，合并结果。
     *
     * 策略：
     * 1. 从算法匹配结果中分离已匹配/未匹配
     * 2. 收集未匹配的源字段（EnrichedField）和未被占用的目标字段
     * 3. 调 FieldMappingLlmFallback 对残差做批量 LLM 语义匹配
     * 4. 将 LLM 匹配结果替换对应的 unmatched 条目，算法已匹配项保持不变
     *
     * @param algorithmMatches 算法匹配结果（含 matched 和 unmatched）
     * @param sourceFields     原始源字段列表（用于查找 unmatched 的 EnrichedField）
     * @param targetFields     全部目标字段（用于筛选未被占用的候选）
     * @return 合并后的匹配结果
     */
    public List<FieldMappingMatcher.FieldMatch> mergeLlmFallback(
            List<FieldMappingMatcher.FieldMatch> algorithmMatches,
            List<EnrichedField> sourceFields,
            List<FieldMappingMatcher.TargetField> targetFields) {
        if (llmFallback == null) {
            return algorithmMatches;
        }
        Set<String> matchedSources = new HashSet<>();
        Set<String> occupiedTargets = new HashSet<>();
        for (FieldMappingMatcher.FieldMatch match : algorithmMatches) {
            if (match.matched()) {
                matchedSources.add(match.sourceField());
                occupiedTargets.add(match.targetField());
            }
        }
        List<EnrichedField> unmatchedSources = sourceFields.stream()
                .filter(f -> !matchedSources.contains(f.name()))
                .toList();
        if (unmatchedSources.isEmpty()) {
            return algorithmMatches;
        }
        List<FieldMappingMatcher.TargetField> unoccupiedTargets = targetFields.stream()
                .filter(t -> !occupiedTargets.contains(t.name()))
                .toList();
        List<FieldMappingMatcher.FieldMatch> llmMatches =
                llmFallback.matchResidual(unmatchedSources, unoccupiedTargets);
        if (llmMatches.isEmpty()) {
            return algorithmMatches;
        }
        Map<String, FieldMappingMatcher.FieldMatch> llmBySource = new LinkedHashMap<>();
        for (FieldMappingMatcher.FieldMatch llmMatch : llmMatches) {
            llmBySource.put(llmMatch.sourceField(), llmMatch);
        }
        List<FieldMappingMatcher.FieldMatch> merged = new ArrayList<>();
        for (FieldMappingMatcher.FieldMatch match : algorithmMatches) {
            FieldMappingMatcher.FieldMatch llmMatch = llmBySource.get(match.sourceField());
            merged.add(llmMatch != null ? llmMatch : match);
        }
        return merged;
    }

    /**
     * 获取源字段：用 Kettle API 拿权威字段名，再用 UpstreamFieldResolver 补 comment。
     *
     * 策略：
     * 1. 通过 StepFieldPreviewService（Kettle API）获取上游节点真实输出字段名（authoritative）
     * 2. 调 UpstreamFieldResolver 从画布上游追溯 comment（沿重命名链路回溯到 SQL 列注释）
     * 3. 合并：以 Kettle API 字段为基准，能追溯到 comment 的覆盖到对应字段
     * 4. Kettle API 不可用时降级到 lineageState.availableFields 兜底字段名
     */
    @SuppressWarnings("unchecked")
    private List<EnrichedField> resolveSourceFields(AiToolContext context, Long datasourceId) {
        Map<String, Object> nodeContext = context.nodeContext();
        // 1. 解析 upstreamNodeIds + lineageState 兜底字段名
        List<EnrichedField> lineageFields = new ArrayList<>();
        List<String> upstreamNodeIds = List.of();
        if (nodeContext != null) {
            Object lineageStateRaw = nodeContext.get("lineageState");
            if (lineageStateRaw instanceof Map<?, ?> lineageState) {
                Object availableFieldsRaw = lineageState.get("availableFields");
                List<EnrichedField> enriched = parseEnrichedFields(availableFieldsRaw);
                if (!enriched.isEmpty()) {
                    lineageFields.addAll(enriched);
                } else {
                    lineageFields.addAll(parsePlainFields(availableFieldsRaw));
                }
                if (upstreamNodeIds.isEmpty()) {
                    upstreamNodeIds = parseStringList(lineageState.get("upstreamNodeIds"));
                }
            }
            if (upstreamNodeIds.isEmpty()) {
                upstreamNodeIds = parseStringList(nodeContext.get("upstreamNodeIds"));
            }
            if (upstreamNodeIds.isEmpty() && context.request() != null) {
                String nodeId = textOrEmpty(nodeContext.get("nodeId"));
                if (!nodeId.isBlank()) {
                    upstreamNodeIds = upstreamFieldResolver.upstreamNodeIdsOf(
                            context.request(), nodeId);
                }
            }
        }
        // 2. Kettle API 获取权威字段名（替代 lineageState 字段名推导）
        List<EnrichedField> kettleFields = resolveSourceFieldsViaKettleApi(context, upstreamNodeIds);
        // 3. UpstreamFieldResolver 追溯 comment
        List<EnrichedField> resolvedFields = List.of();
        if (!upstreamNodeIds.isEmpty() && context.request() != null) {
            try {
                resolvedFields = upstreamFieldResolver.resolve(
                        context.request(), upstreamNodeIds, datasourceId);
            } catch (RuntimeException error) {
                log.warn("上游字段追溯失败，降级为 lineageState 兜底 requestId={}",
                        context.request().getRequestId(), error);
            }
        }
        // 4. 合并：优先 Kettle API 字段名，Kettle API 为空时降级到 lineageState
        List<EnrichedField> baseFields = kettleFields.isEmpty() ? lineageFields : kettleFields;
        if (baseFields.isEmpty()) {
            return resolvedFields;
        }
        Map<String, EnrichedField> resolvedByName = new LinkedHashMap<>();
        for (EnrichedField field : resolvedFields) {
            resolvedByName.put(normalize(field.name()), field);
        }
        List<EnrichedField> merged = new ArrayList<>();
        for (EnrichedField baseField : baseFields) {
            EnrichedField resolved = resolvedByName.get(normalize(baseField.name()));
            if (resolved != null && hasBetterComment(resolved, baseField)) {
                merged.add(resolved);
            } else {
                merged.add(baseField);
            }
        }
        return merged;
    }

    /**
     * 通过 Kettle API（StepFieldPreviewService）获取上游节点真实输出字段名。
     *
     * Kettle API 调用 StepMeta.getFields() 拿到节点输出的权威字段名（含重命名后的名字），
     * 替代 UpstreamFieldResolver 的字段名推导（避免逆向工程 Kettle 语义）。
     *
     * 降级条件：session 无 shellId、request 无 canvasSnapshot、Shell 不存在、
     *          Kettle 生成失败、preview 返回错误 → 返回空列表（由调用方降级到 lineageState）
     */
    private List<EnrichedField> resolveSourceFieldsViaKettleApi(AiToolContext context,
                                                                  List<String> upstreamNodeIds) {
        if (shellService == null || stepFieldPreviewService == null) {
            return List.of();
        }
        if (context.session() == null || context.session().getShellId() == null) {
            return List.of();
        }
        if (context.request() == null || context.request().getCanvasSnapshot() == null
                || context.request().getCanvasSnapshot().isBlank()) {
            return List.of();
        }
        if (upstreamNodeIds == null || upstreamNodeIds.isEmpty()) {
            return List.of();
        }
        Shell shell = shellService.activeById(context.session().getShellId());
        if (shell == null) {
            return List.of();
        }
        shell.setContent(toCompressedContent(context.request().getCanvasSnapshot()));
        Map<String, StepFields> preview;
        try {
            preview = stepFieldPreviewService.preview(shell);
        } catch (RuntimeException error) {
            log.warn("Kettle API 字段预览失败，降级到 lineageState shellId={}",
                    context.session().getShellId(), error);
            return List.of();
        }
        List<EnrichedField> result = new ArrayList<>();
        for (String nodeId : upstreamNodeIds) {
            StepFields fields = preview.get(nodeId);
            if (fields == null) {
                continue;
            }
            if (fields.error() != null && !fields.error().isBlank()) {
                log.debug("节点 {} 字段预览有错误: {}", nodeId, fields.error());
                continue;
            }
            if (fields.outputFields() == null) {
                continue;
            }
            for (String fieldName : fields.outputFields()) {
                if (fieldName != null && !fieldName.isBlank()) {
                    result.add(EnrichedField.unknown(fieldName, fieldName, ""));
                }
            }
        }
        return result;
    }

    /**
     * 将 canvasSnapshot 归一化为 KettleGeneratorService 所需的压缩格式。
     * canvasSnapshot 可能是原始 mxGraph XML 或 Base64+GZIP 压缩串；
     * KettleGeneratorService.getTransMeta 直接调 ZipUtils.unCompress，要求输入为压缩串。
     */
    private String toCompressedContent(String canvasSnapshot) {
        if (canvasSnapshot == null || canvasSnapshot.isBlank()) {
            return null;
        }
        String trimmed = canvasSnapshot.trim();
        if (trimmed.contains("<mxGraphModel")) {
            return ZipUtils.compress(trimmed);
        }
        return trimmed;
    }

    /**
     * 判断 resolved 是否比 lineage 字段有更好的 comment 信息。
     * resolved 来自上游追溯（可能有 comment），lineage 来自 lineageState（通常无 comment）。
     */
    private boolean hasBetterComment(EnrichedField resolved, EnrichedField lineage) {
        boolean resolvedHasComment = !resolved.comment().isBlank();
        boolean lineageHasComment = !lineage.comment().isBlank();
        if (resolvedHasComment && !lineageHasComment) {
            return true;
        }
        if (!resolvedHasComment && lineageHasComment) {
            return false;
        }
        // 都有 comment 或都没有：比较 confidence
        return confidenceRank(resolved.confidence()) > confidenceRank(lineage.confidence());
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

    private String normalize(String value) {
        if (value == null) return "";
        return value.replace("`", "").replace("\"", "").trim().toLowerCase(Locale.ROOT);
    }

    @SuppressWarnings("unchecked")
    private List<EnrichedField> parseEnrichedFields(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return List.of();
        }
        List<EnrichedField> result = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            result.add(new EnrichedField(
                    textOrEmpty(map.get("name")),
                    textOrEmpty(map.get("comment")),
                    textOrEmpty(map.get("type")),
                    textOrEmpty(map.get("sourceField")),
                    textOrEmpty(map.get("sourceTable")),
                    textOrEmpty(map.get("confidence")),
                    textOrEmpty(map.get("commentSource"))
            ));
        }
        return result;
    }

    private List<EnrichedField> parsePlainFields(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return List.of();
        }
        List<EnrichedField> result = new ArrayList<>();
        for (Object item : list) {
            String name = String.valueOf(item).trim();
            if (!name.isEmpty()) {
                result.add(EnrichedField.unknown(name, name, ""));
            }
        }
        return result;
    }

    private List<String> parseStringList(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                String id = String.valueOf(item).trim();
                if (!id.isEmpty()) {
                    result.add(id);
                }
            }
        }
        return result;
    }

    private List<FieldMetadata> loadTargetFields(Long datasourceId, String tableName) {
        List<TableMetadata> tables = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE)
                        .eq(TableMetadata::getTableName, tableName));
        if (tables == null || tables.isEmpty()) {
            return List.of();
        }
        TableMetadata table = tables.stream()
                .max(Comparator.comparingInt(item -> length(item.getTableName())))
                .orElse(tables.get(0));
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .eq(FieldMetadata::getTableMetadataId, table.getId())
                        .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                        .orderByAsc(FieldMetadata::getOrdinalPosition));
        return fields == null ? List.of() : fields;
    }

    private AiToolResult emptySuggestion(String explanation) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("suggestions", List.of());
        payload.put("explanation", explanation);
        payload.put("confidence", 0.0);
        payload.put("hasMetadata", false);
        return AiToolResult.formSuggestion("", payload);
    }

    private String componentType(AiToolContext context) {
        Object type = context.nodeContext().get("componentType");
        if (type == null && context.session() != null) {
            return nullSafe(context.session().getComponentType());
        }
        return nullSafe(type);
    }

    private String nullSafe(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String textOrEmpty(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private int length(String value) {
        return value == null ? 0 : value.length();
    }
}
