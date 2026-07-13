package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.FormSuggestionRequest;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MetadataVectorRecallService {

    @Autowired
    private EmbeddingClient embeddingClient;
    @Autowired
    private VectorConfigService vectorConfigService;
    @Autowired
    private PgVectorClient pgVectorClient;
    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private ObjectMapper objectMapper;

    public List<TableMetadata> recallTables(FormSuggestionRequest request) {
        return recallTables(request.getDatasourceId(), buildQueryText(request));
    }

    public List<TableMetadata> recallTables(Long datasourceId, String queryText) {
        if (datasourceId == null) {
            return List.of();
        }
        List<Float> queryEmbedding = embeddingClient.embedOne(queryText);
        Map<String, Object> where = Map.of(
                "$and", List.of(
                        Map.of("kind", Map.of("$eq", "table")),
                        Map.of("datasourceId", Map.of("$eq", datasourceId)),
                        Map.of("status", Map.of("$eq", Constant.ACTIVE))
                )
        );
        List<PgVectorClient.SearchResult> results = pgVectorClient.query(
                vectorConfigService.tableCollection(),
                queryEmbedding,
                where,
                Math.max(1, vectorConfigService.tableRecallTopK()));
        List<Long> tableIds = results.stream()
                .map(result -> result.metadata().get("tableMetadataId"))
                .map(this::toLong)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (tableIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> rank = new LinkedHashMap<>();
        for (int i = 0; i < tableIds.size(); i++) {
            rank.put(tableIds.get(i), i);
        }
        return tableMetadataMapper.selectList(new LambdaQueryWrapper<TableMetadata>()
                        .in(TableMetadata::getId, tableIds)
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .eq(TableMetadata::getStatus, Constant.ACTIVE))
                .stream()
                .sorted((left, right) -> Integer.compare(
                        rank.getOrDefault(left.getId(), Integer.MAX_VALUE),
                        rank.getOrDefault(right.getId(), Integer.MAX_VALUE)))
                .toList();
    }

    private String buildQueryText(FormSuggestionRequest request) {
        return """
                用户本轮节点配置要求: %s
                用户最初需求: %s
                当前组件类型: %s
                流程规划原因: %s
                当前步骤目的: %s
                全局流程上下文: %s
                当前节点上下文: %s
                当前表单配置: %s
                """.formatted(
                safe(request.getUserMessage()),
                safe(request.getOriginalUserMessage()),
                safe(request.getComponentType()),
                safe(request.getFlowPlanReason()),
                safe(request.getFlowStepPurpose()),
                toJson(request.getFlowPlanContext()),
                toJson(request.getNodeContext()),
                toJson(request.getCurrentForm()));
    }

    private String toJson(Object value) {
        if (value == null) {
            return "";
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
