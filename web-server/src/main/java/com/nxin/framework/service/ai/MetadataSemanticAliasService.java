package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.entity.ai.AiMetadataAlias;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.ai.AiMetadataAliasMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MetadataSemanticAliasService {
    private static final int MAX_FIELDS_PER_PROMPT = 80;
    private static final int MAX_TABLE_ALIASES = 10;
    private static final int MAX_FIELD_ALIASES = 6;
    private static final int MAX_ALIAS_LENGTH = 128;

    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private AiMetadataAliasMapper aliasMapper;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    public void generateForTables(List<TableMetadata> tables, List<FieldMetadata> fields) {
        generateForTables(tables, fields, "SYSTEM");
    }

    public void generateForTables(List<TableMetadata> tables, List<FieldMetadata> fields, String operator) {
        if (tables == null || tables.isEmpty()) {
            return;
        }
        String auditUser = StringUtils.hasText(operator) ? operator : "SYSTEM";
        List<TableMetadata> activeTables = tables.stream()
                .filter(table -> table.getId() != null)
                .filter(table -> Constant.ACTIVE.equals(table.getStatus()))
                .toList();
        if (activeTables.isEmpty()) {
            return;
        }
        List<Long> tableIds = activeTables.stream()
                .map(TableMetadata::getId)
                .distinct()
                .toList();
        Map<Long, List<FieldMetadata>> fieldsByTable = fields == null ? Map.of() : fields.stream()
                .filter(field -> field.getTableMetadataId() != null)
                .collect(Collectors.groupingBy(FieldMetadata::getTableMetadataId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, List<AiMetadataAlias>> activeAliasesByTable = loadActiveAliases(tableIds);
        List<AiMetadataAlias> pendingAliases = new ArrayList<>();
        List<Long> refreshedTableIds = new ArrayList<>();
        for (TableMetadata table : activeTables) {
            try {
                pendingAliases.addAll(prepareAliasesForTable(table, fieldsByTable.getOrDefault(table.getId(), List.of()),
                        activeAliasesByTable.getOrDefault(table.getId(), List.of())));
                refreshedTableIds.add(table.getId());
            } catch (Exception error) {
                log.warn("生成元数据同义词失败, tableMetadataId={}, tableName={}",
                        table.getId(), table.getTableName(), error);
            }
        }
        deleteGeneratedAliases(refreshedTableIds);
        batchInsertAliases(pendingAliases, auditUser);
    }

    private List<AiMetadataAlias> prepareAliasesForTable(TableMetadata table,
                                                         List<FieldMetadata> fields,
                                                         List<AiMetadataAlias> activeAliases) throws Exception {
        List<FieldMetadata> activeFields = fields.stream()
                .filter(field -> field.getId() != null)
                .filter(field -> Constant.ACTIVE.equals(field.getStatus()))
                .limit(MAX_FIELDS_PER_PROMPT)
                .toList();
        JsonNode root = objectMapper.readTree(extractJson(modelClient.complete(buildPrompt(table, activeFields), "")));
        Map<String, List<String>> aliases = parseAliases(root, activeFields);
        return buildAliases(table, activeFields, aliases, protectedAliasKeys(activeAliases));
    }

    private String buildPrompt(TableMetadata table, List<FieldMetadata> fields) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("datasourceName", table.getDatasourceName());
        payload.put("catalogName", table.getCatalogName());
        payload.put("schemaName", table.getSchemaName());
        payload.put("tableName", table.getTableName());
        payload.put("tableComment", table.getTableComment());
        payload.put("fields", fields.stream().map(field -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("fieldName", field.getFieldName());
            item.put("fieldComment", field.getFieldComment());
            item.put("fieldType", field.getFieldType());
            item.put("primaryKey", field.getPrimaryKey());
            item.put("foreignKey", field.getForeignKey());
            return item;
        }).toList());
        return """
                你是私有业务数据库元数据语义同义词生成器。
                请根据表名、表注释、字段名、字段注释，为 Chroma 向量召回生成业务人员可能会说的同义词。
                规则：
                1. 只返回 JSON。
                2. tableAliases 返回 5-10 个中文业务短语，可包含常见英文缩写。
                3. fieldAliases 每个字段最多 3-6 个中文业务短语。
                4. 不要生成 SQL，不要返回表名/字段名本身的简单重复。
                5. 如果无法判断，返回空数组。
                JSON 格式：
                {"tableAliases":["..."],"fieldAliases":[{"fieldName":"...","aliases":["..."]}]}

                元数据：
                %s
                """.formatted(objectMapper.writeValueAsString(payload));
    }

    private Map<String, List<String>> parseAliases(JsonNode root, List<FieldMetadata> fields) {
        Set<String> fieldNames = fields.stream()
                .map(FieldMetadata::getFieldName)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        Map<String, List<String>> result = new LinkedHashMap<>();
        result.put("__table__", cleanAliasArray(root.path("tableAliases"), MAX_TABLE_ALIASES));
        JsonNode fieldAliases = root.path("fieldAliases");
        if (fieldAliases.isArray()) {
            for (JsonNode item : fieldAliases) {
                String fieldName = item.path("fieldName").asText("");
                if (!fieldNames.contains(fieldName)) {
                    continue;
                }
                List<String> aliases = cleanAliasArray(item.path("aliases"), MAX_FIELD_ALIASES);
                if (!aliases.isEmpty()) {
                    result.put(fieldName, aliases);
                }
            }
        }
        return result;
    }

    private List<String> cleanAliasArray(JsonNode array, int limit) {
        if (!array.isArray()) {
            return List.of();
        }
        Set<String> aliases = new LinkedHashSet<>();
        for (JsonNode item : array) {
            String alias = cleanAlias(item.asText(""));
            if (StringUtils.hasText(alias)) {
                aliases.add(alias);
            }
            if (aliases.size() >= limit) {
                break;
            }
        }
        return new ArrayList<>(aliases);
    }

    private String cleanAlias(String alias) {
        if (alias == null) {
            return "";
        }
        String cleaned = alias.trim()
                .replaceAll("[\\r\\n\\t]+", " ")
                .replaceAll("\\s{2,}", " ");
        return cleaned.length() > MAX_ALIAS_LENGTH ? cleaned.substring(0, MAX_ALIAS_LENGTH) : cleaned;
    }

    private Map<Long, List<AiMetadataAlias>> loadActiveAliases(List<Long> tableIds) {
        if (tableIds.isEmpty()) {
            return Map.of();
        }
        return aliasMapper.selectList(new LambdaQueryWrapper<AiMetadataAlias>()
                        .in(AiMetadataAlias::getTableMetadataId, tableIds)
                        .eq(AiMetadataAlias::getStatus, Constant.ACTIVE))
                .stream()
                .collect(Collectors.groupingBy(AiMetadataAlias::getTableMetadataId, LinkedHashMap::new, Collectors.toList()));
    }

    private Set<String> protectedAliasKeys(List<AiMetadataAlias> activeAliases) {
        return activeAliases.stream()
                .filter(alias -> !"generated".equals(alias.getAliasType()))
                .filter(alias -> StringUtils.hasText(alias.getAlias()))
                .map(this::aliasKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private void deleteGeneratedAliases(List<Long> tableIds) {
        if (tableIds.isEmpty()) {
            return;
        }
        int deleted = aliasMapper.delete(new LambdaQueryWrapper<AiMetadataAlias>()
                .in(AiMetadataAlias::getTableMetadataId, tableIds)
                .eq(AiMetadataAlias::getAliasType, "generated"));
        log.info("批量删除旧生成同义词完成, tableCount={}, deleted={}", tableIds.size(), deleted);
    }

    private List<AiMetadataAlias> buildAliases(TableMetadata table,
                                               List<FieldMetadata> fields,
                                               Map<String, List<String>> aliases,
                                               Set<String> existingActiveAliases) {
        Set<String> inserted = new LinkedHashSet<>(existingActiveAliases);
        List<AiMetadataAlias> pending = new ArrayList<>();
        for (String alias : aliases.getOrDefault("__table__", List.of())) {
            addAliasIfAbsent(table, null, alias, "table", inserted, pending);
        }
        Map<String, FieldMetadata> fieldByName = fields.stream()
                .filter(field -> StringUtils.hasText(field.getFieldName()))
                .collect(Collectors.toMap(FieldMetadata::getFieldName, field -> field,
                        (left, right) -> left, LinkedHashMap::new));
        for (Map.Entry<String, List<String>> entry : aliases.entrySet()) {
            if ("__table__".equals(entry.getKey())) {
                continue;
            }
            FieldMetadata field = fieldByName.get(entry.getKey());
            if (field == null) {
                continue;
            }
            for (String alias : entry.getValue()) {
                addAliasIfAbsent(table, field, alias, "field", inserted, pending);
            }
        }
        return pending;
    }

    private void addAliasIfAbsent(TableMetadata table,
                                  FieldMetadata field,
                                  String alias,
                                  String aliasScope,
                                  Set<String> inserted,
                                  List<AiMetadataAlias> pending) {
        String key = aliasKey(table.getDatasourceId(), table.getId(),
                field == null ? 0L : field.getId(), alias, Constant.ACTIVE);
        if (!inserted.add(key)) {
            return;
        }
        AiMetadataAlias entity = new AiMetadataAlias();
        entity.setDatasourceId(table.getDatasourceId());
        entity.setTableMetadataId(table.getId());
        entity.setFieldMetadataId(field == null ? 0L : field.getId());
        entity.setTableName(table.getTableName());
        entity.setFieldName(field == null ? "" : field.getFieldName());
        entity.setAlias(alias);
        entity.setAliasScope(aliasScope);
        entity.setAliasType("generated");
        entity.setConfidence(new BigDecimal("0.8000"));
        entity.setStatus(Constant.ACTIVE);
        entity.setVersion(1);
        pending.add(entity);
    }

    private void batchInsertAliases(List<AiMetadataAlias> aliases, String auditUser) {
        if (aliases.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        String sql = "INSERT INTO ai_metadata_alias (datasource_id, table_metadata_id, field_metadata_id, " +
                "table_name, field_name, alias, alias_scope, alias_type, confidence, status, version, " +
                "creator, modifier, create_time, modify_time) " +
                "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                AiMetadataAlias alias = aliases.get(i);
                ps.setLong(1, alias.getDatasourceId());
                ps.setLong(2, alias.getTableMetadataId());
                ps.setLong(3, alias.getFieldMetadataId());
                ps.setString(4, alias.getTableName());
                ps.setString(5, alias.getFieldName());
                ps.setString(6, alias.getAlias());
                ps.setString(7, alias.getAliasScope());
                ps.setString(8, alias.getAliasType());
                ps.setBigDecimal(9, alias.getConfidence());
                ps.setString(10, alias.getStatus());
                ps.setInt(11, alias.getVersion());
                ps.setString(12, auditUser);
                ps.setString(13, auditUser);
                ps.setTimestamp(14, Timestamp.valueOf(now));
                ps.setTimestamp(15, Timestamp.valueOf(now));
            }

            @Override
            public int getBatchSize() {
                return aliases.size();
            }
        });
        log.info("批量写入元数据同义词完成, count={}, affectedRows={}", aliases.size(), affectedRows(results));
    }

    private int affectedRows(int[] results) {
        int total = 0;
        for (int result : results) {
            if (result > 0) {
                total += result;
            }
        }
        return total;
    }

    private String aliasKey(AiMetadataAlias alias) {
        Long fieldId = alias.getFieldMetadataId() == null ? 0L : alias.getFieldMetadataId();
        return aliasKey(alias.getDatasourceId(), alias.getTableMetadataId(), fieldId, alias.getAlias(), alias.getStatus());
    }

    private String aliasKey(Long datasourceId, Long tableMetadataId, Long fieldMetadataId, String alias, String status) {
        return (datasourceId == null ? 0L : datasourceId)
                + ":" + (tableMetadataId == null ? 0L : tableMetadataId)
                + ":" + (fieldMetadataId == null ? 0L : fieldMetadataId)
                + ":" + safeKey(alias)
                + ":" + safeKey(status);
    }

    private String safeKey(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private String extractJson(String response) {
        if (response == null || response.isBlank()) {
            return "{}";
        }
        String text = response.trim();
        int codeBlock = text.indexOf("```json");
        if (codeBlock >= 0) {
            int start = text.indexOf('\n', codeBlock);
            int end = text.indexOf("```", start + 1);
            if (start >= 0 && end > start) {
                return text.substring(start + 1, end).trim();
            }
        }
        int braceStart = text.indexOf('{');
        int braceEnd = text.lastIndexOf('}');
        if (braceStart >= 0 && braceEnd > braceStart) {
            return text.substring(braceStart, braceEnd + 1);
        }
        return text;
    }
}
