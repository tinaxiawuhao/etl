package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.ai.AiMetadataAlias;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.ai.AiMetadataAliasMapper;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MetadataVectorIndexService {

    @Autowired
    private MetadataVectorDocumentBuilder documentBuilder;
    @Autowired
    private VectorConfigService vectorConfigService;
    @Autowired
    private EmbeddingClient embeddingClient;
    @Autowired
    private PgVectorClient pgVectorClient;
    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private AiMetadataAliasMapper metadataAliasMapper;

    public void syncTables(List<TableMetadata> tables) {
        List<TableMetadata> activeTables = tables.stream()
                .filter(table -> table.getId() != null)
                .filter(table -> Constant.ACTIVE.equals(table.getStatus()))
                .toList();
        Map<Long, List<String>> tableAliases = loadTableAliases(activeTables.stream().map(TableMetadata::getId).toList());
        List<MetadataVectorDocumentBuilder.VectorDocument> documents = activeTables.stream()
                .map(table -> documentBuilder.tableDocument(table, tableAliases.getOrDefault(table.getId(), List.of())))
                .toList();
        upsert(vectorConfigService.tableCollection(), documents);
    }

    public void syncFields(List<TableMetadata> tables, List<FieldMetadata> fields) {
        if (tables.isEmpty() || fields.isEmpty()) {
            return;
        }
        Map<Long, TableMetadata> tablesById = tables.stream()
                .filter(table -> table.getId() != null)
                .collect(Collectors.toMap(TableMetadata::getId, Function.identity(), (left, right) -> left, LinkedHashMap::new));
        List<FieldMetadata> activeFields = fields.stream()
                .filter(field -> field.getId() != null)
                .filter(field -> Constant.ACTIVE.equals(field.getStatus()))
                .filter(field -> tablesById.containsKey(field.getTableMetadataId()))
                .toList();
        Map<Long, List<String>> tableAliases = loadTableAliases(tablesById.keySet().stream().toList());
        Map<Long, List<String>> fieldAliases = loadFieldAliases(activeFields.stream().map(FieldMetadata::getId).toList());
        List<MetadataVectorDocumentBuilder.VectorDocument> documents = activeFields.stream()
                .map(field -> documentBuilder.fieldDocument(
                        tablesById.get(field.getTableMetadataId()),
                        field,
                        tableAliases.getOrDefault(field.getTableMetadataId(), List.of()),
                        fieldAliases.getOrDefault(field.getId(), List.of())))
                .toList();
        upsert(vectorConfigService.fieldCollection(), documents);
    }

    public void syncTableById(Long tableMetadataId) {
        if (tableMetadataId == null) {
            return;
        }
        TableMetadata table = tableMetadataMapper.selectById(tableMetadataId);
        if (table == null || !Constant.ACTIVE.equals(table.getStatus())) {
            deleteTables(List.of(tableMetadataId));
            return;
        }
        syncTables(List.of(table));
        syncFieldsForTables(List.of(tableMetadataId));
    }

    public void syncFieldById(Long fieldMetadataId) {
        if (fieldMetadataId == null) {
            return;
        }
        FieldMetadata field = fieldMetadataMapper.selectById(fieldMetadataId);
        if (field == null || !Constant.ACTIVE.equals(field.getStatus())) {
            deleteFields(List.of(fieldMetadataId));
            return;
        }
        TableMetadata table = tableMetadataMapper.selectById(field.getTableMetadataId());
        if (table == null || !Constant.ACTIVE.equals(table.getStatus())) {
            deleteFields(List.of(fieldMetadataId));
            return;
        }
        syncFields(List.of(table), List.of(field));
    }

    public void syncFieldsForTables(List<Long> tableMetadataIds) {
        if (tableMetadataIds == null || tableMetadataIds.isEmpty()) {
            return;
        }
        List<TableMetadata> tables = tableMetadataMapper.selectBatchIds(tableMetadataIds).stream()
                .filter(table -> Constant.ACTIVE.equals(table.getStatus()))
                .toList();
        if (tables.isEmpty()) {
            return;
        }
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(new LambdaQueryWrapper<FieldMetadata>()
                .in(FieldMetadata::getTableMetadataId, tables.stream().map(TableMetadata::getId).toList())
                .eq(FieldMetadata::getStatus, Constant.ACTIVE));
        syncFields(tables, fields);
    }

    public void deleteTables(List<Long> tableMetadataIds) {
        if (tableMetadataIds == null || tableMetadataIds.isEmpty()) {
            return;
        }
        pgVectorClient.deleteByIds(vectorConfigService.tableCollection(),
                tableMetadataIds.stream().map(id -> "table:" + id).toList());
    }

    public void deleteFields(List<Long> fieldMetadataIds) {
        if (fieldMetadataIds == null || fieldMetadataIds.isEmpty()) {
            return;
        }
        pgVectorClient.deleteByIds(vectorConfigService.fieldCollection(),
                fieldMetadataIds.stream().map(id -> "field:" + id).toList());
    }

    private void upsert(String collectionName, List<MetadataVectorDocumentBuilder.VectorDocument> documents) {
        if (documents.isEmpty()) {
            return;
        }
        List<String> texts = documents.stream().map(MetadataVectorDocumentBuilder.VectorDocument::text).toList();
        List<List<Float>> embeddings = embeddingClient.embed(texts);
        List<String> ids = new ArrayList<>();
        List<String> rawDocuments = new ArrayList<>();
        List<Map<String, Object>> metadatas = new ArrayList<>();
        for (MetadataVectorDocumentBuilder.VectorDocument document : documents) {
            ids.add(document.id());
            rawDocuments.add(document.text());
            metadatas.add(document.metadata());
        }
        pgVectorClient.upsert(collectionName, ids, embeddings, rawDocuments, metadatas);
    }

    private Map<Long, List<String>> loadTableAliases(List<Long> tableMetadataIds) {
        if (tableMetadataIds == null || tableMetadataIds.isEmpty()) {
            return Map.of();
        }
        return metadataAliasMapper.selectList(new LambdaQueryWrapper<AiMetadataAlias>()
                        .in(AiMetadataAlias::getTableMetadataId, tableMetadataIds)
                        .eq(AiMetadataAlias::getAliasScope, "table")
                        .eq(AiMetadataAlias::getStatus, Constant.ACTIVE)
                        .orderByDesc(AiMetadataAlias::getAliasType)
                        .orderByAsc(AiMetadataAlias::getAlias))
                .stream()
                .collect(Collectors.groupingBy(AiMetadataAlias::getTableMetadataId,
                        LinkedHashMap::new,
                        Collectors.mapping(AiMetadataAlias::getAlias, Collectors.toList())));
    }

    private Map<Long, List<String>> loadFieldAliases(List<Long> fieldMetadataIds) {
        if (fieldMetadataIds == null || fieldMetadataIds.isEmpty()) {
            return Map.of();
        }
        return metadataAliasMapper.selectList(new LambdaQueryWrapper<AiMetadataAlias>()
                        .in(AiMetadataAlias::getFieldMetadataId, fieldMetadataIds)
                        .eq(AiMetadataAlias::getAliasScope, "field")
                        .eq(AiMetadataAlias::getStatus, Constant.ACTIVE)
                        .orderByDesc(AiMetadataAlias::getAliasType)
                        .orderByAsc(AiMetadataAlias::getAlias))
                .stream()
                .collect(Collectors.groupingBy(AiMetadataAlias::getFieldMetadataId,
                        LinkedHashMap::new,
                        Collectors.mapping(AiMetadataAlias::getAlias, Collectors.toList())));
    }
}
