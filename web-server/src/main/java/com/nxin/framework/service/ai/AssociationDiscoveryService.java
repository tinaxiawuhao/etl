package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.vo.ai.BusinessModelVos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AssociationDiscoveryService {
    private static final BigDecimal FOREIGN_KEY_CONFIDENCE = new BigDecimal("0.9500");
    private static final BigDecimal SAME_NAME_CONFIDENCE = new BigDecimal("0.8500");
    private static final BigDecimal ID_PAIR_CONFIDENCE = new BigDecimal("0.7000");
    private static final Set<String> NUMERIC_TYPES = Set.of(
            "TINYINT", "SMALLINT", "MEDIUMINT", "INT", "INTEGER", "BIGINT", "DECIMAL", "NUMERIC", "NUMBER"
    );

    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;

    public List<BusinessModelVos.AssociationDiscovery> discover(Long datasourceId) {
        List<TableMetadata> tables = tableMetadataMapper.selectList(new LambdaQueryWrapper<TableMetadata>()
                .eq(TableMetadata::getDatasourceId, datasourceId)
                .eq(TableMetadata::getStatus, Constant.ACTIVE)
                .orderByAsc(TableMetadata::getTableName));
        if (tables.isEmpty()) {
            return List.of();
        }

        List<Long> tableIds = tables.stream().map(TableMetadata::getId).filter(Objects::nonNull).toList();
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(new LambdaQueryWrapper<FieldMetadata>()
                .in(!tableIds.isEmpty(), FieldMetadata::getTableMetadataId, tableIds)
                .eq(FieldMetadata::getStatus, Constant.ACTIVE)
                .orderByAsc(FieldMetadata::getTableMetadataId)
                .orderByAsc(FieldMetadata::getOrdinalPosition));

        Map<Long, TableMetadata> tablesById = tables.stream()
                .filter(table -> table.getId() != null)
                .collect(Collectors.toMap(TableMetadata::getId, Function.identity(), (left, right) -> left, LinkedHashMap::new));
        Map<String, TableMetadata> tablesByName = tables.stream()
                .collect(Collectors.toMap(table -> normalize(table.getTableName()), Function.identity(), (left, right) -> left, LinkedHashMap::new));
        Map<Long, List<FieldMetadata>> fieldsByTableId = fields.stream()
                .collect(Collectors.groupingBy(FieldMetadata::getTableMetadataId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, Map<String, FieldMetadata>> fieldsByNameByTableId = fieldsByTableId.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().stream()
                        .collect(Collectors.toMap(field -> normalize(field.getFieldName()), Function.identity(), (left, right) -> left, LinkedHashMap::new))));

        LinkedHashMap<String, BusinessModelVos.AssociationDiscovery> discoveries = new LinkedHashMap<>();
        discoverForeignKeys(datasourceId, fields, tablesById, tablesByName, fieldsByNameByTableId, discoveries);
        discoverSameNameFields(datasourceId, tables, fieldsByTableId, discoveries);
        discoverIdPairs(datasourceId, tablesById, tablesByName, fieldsByTableId, discoveries);
        return new ArrayList<>(discoveries.values());
    }

    private void discoverForeignKeys(Long datasourceId,
                                     List<FieldMetadata> fields,
                                     Map<Long, TableMetadata> tablesById,
                                     Map<String, TableMetadata> tablesByName,
                                     Map<Long, Map<String, FieldMetadata>> fieldsByNameByTableId,
                                     LinkedHashMap<String, BusinessModelVos.AssociationDiscovery> discoveries) {
        for (FieldMetadata sourceField : fields) {
            if (!Boolean.TRUE.equals(sourceField.getForeignKey())
                    || !StringUtils.hasText(sourceField.getForeignTableName())
                    || !StringUtils.hasText(sourceField.getForeignFieldName())) {
                continue;
            }
            TableMetadata sourceTable = tablesById.get(sourceField.getTableMetadataId());
            TableMetadata targetTable = tablesByName.get(normalize(sourceField.getForeignTableName()));
            if (sourceTable == null || targetTable == null) {
                continue;
            }
            FieldMetadata targetField = fieldsByNameByTableId
                    .getOrDefault(targetTable.getId(), Map.of())
                    .get(normalize(sourceField.getForeignFieldName()));
            if (targetField == null || !compatible(sourceField, targetField)) {
                continue;
            }
            put(discoveries, candidate(
                    datasourceId,
                    sourceTable,
                    sourceField,
                    targetTable,
                    targetField,
                    "foreign_key",
                    FOREIGN_KEY_CONFIDENCE,
                    "auto_high",
                    "metadata",
                    sourceTable.getTableName() + "." + sourceField.getFieldName()
                            + " -> " + targetTable.getTableName() + "." + targetField.getFieldName()
            ));
        }
    }

    private void discoverSameNameFields(Long datasourceId,
                                        List<TableMetadata> tables,
                                        Map<Long, List<FieldMetadata>> fieldsByTableId,
                                        LinkedHashMap<String, BusinessModelVos.AssociationDiscovery> discoveries) {
        for (int leftIndex = 0; leftIndex < tables.size(); leftIndex++) {
            TableMetadata leftTable = tables.get(leftIndex);
            List<FieldMetadata> leftFields = fieldsByTableId.getOrDefault(leftTable.getId(), List.of());
            for (int rightIndex = leftIndex + 1; rightIndex < tables.size(); rightIndex++) {
                TableMetadata rightTable = tables.get(rightIndex);
                Map<String, FieldMetadata> rightByName = fieldsByTableId.getOrDefault(rightTable.getId(), List.of()).stream()
                        .collect(Collectors.toMap(field -> normalize(field.getFieldName()), Function.identity(), (left, right) -> left));
                for (FieldMetadata leftField : leftFields) {
                    String fieldName = normalize(leftField.getFieldName());
                    if (!StringUtils.hasText(fieldName) || "id".equals(fieldName)) {
                        continue;
                    }
                    FieldMetadata rightField = rightByName.get(fieldName);
                    if (rightField == null || !compatible(leftField, rightField)) {
                        continue;
                    }
                    put(discoveries, candidate(
                            datasourceId,
                            leftTable,
                            leftField,
                            rightTable,
                            rightField,
                            "same_name_field",
                            SAME_NAME_CONFIDENCE,
                            "auto_high",
                            "metadata",
                            "Same field name: " + leftField.getFieldName()
                    ));
                }
            }
        }
    }

    private void discoverIdPairs(Long datasourceId,
                                 Map<Long, TableMetadata> tablesById,
                                 Map<String, TableMetadata> tablesByName,
                                 Map<Long, List<FieldMetadata>> fieldsByTableId,
                                 LinkedHashMap<String, BusinessModelVos.AssociationDiscovery> discoveries) {
        List<FieldMetadata> allFields = fieldsByTableId.values().stream()
                .flatMap(List::stream)
                .sorted(Comparator.comparing(FieldMetadata::getTableMetadataId, Comparator.nullsLast(Long::compareTo))
                        .thenComparing(FieldMetadata::getFieldName, Comparator.nullsLast(String::compareTo)))
                .toList();
        for (FieldMetadata sourceField : allFields) {
            String sourceFieldName = sourceField.getFieldName();
            if (!StringUtils.hasText(sourceFieldName)
                    || !sourceFieldName.toLowerCase(Locale.ROOT).endsWith("_id")
                    || Boolean.TRUE.equals(sourceField.getForeignKey())) {
                continue;
            }
            TableMetadata sourceTable = tablesById.get(sourceField.getTableMetadataId());
            TableMetadata targetTable = findTableForIdField(sourceFieldName, tablesByName);
            if (sourceTable == null || targetTable == null || Objects.equals(sourceTable.getId(), targetTable.getId())) {
                continue;
            }
            FieldMetadata targetField = fieldsByTableId.getOrDefault(targetTable.getId(), List.of()).stream()
                    .filter(field -> "id".equalsIgnoreCase(field.getFieldName()))
                    .findFirst()
                    .orElse(null);
            if (targetField == null || !compatible(sourceField, targetField)) {
                continue;
            }
            put(discoveries, candidate(
                    datasourceId,
                    sourceTable,
                    sourceField,
                    targetTable,
                    targetField,
                    "id_pair",
                    ID_PAIR_CONFIDENCE,
                    "auto_medium",
                    "metadata",
                    sourceField.getFieldName() + " matches " + targetTable.getTableName() + ".id"
            ));
        }
    }

    private TableMetadata findTableForIdField(String fieldName, Map<String, TableMetadata> tablesByName) {
        String base = fieldName.substring(0, fieldName.length() - 3);
        String normalizedBase = normalize(base);
        TableMetadata exact = tablesByName.get(normalizedBase);
        if (exact != null) {
            return exact;
        }
        String singularBase = singular(normalizedBase);
        for (Map.Entry<String, TableMetadata> entry : tablesByName.entrySet()) {
            if (singular(entry.getKey()).equals(singularBase)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private BusinessModelVos.AssociationDiscovery candidate(Long datasourceId,
                                                            TableMetadata sourceTable,
                                                            FieldMetadata sourceField,
                                                            TableMetadata targetTable,
                                                            FieldMetadata targetField,
                                                            String associationType,
                                                            BigDecimal confidence,
                                                            String confidenceLevel,
                                                            String sourceType,
                                                            String description) {
        BusinessModelVos.AssociationDiscovery target = new BusinessModelVos.AssociationDiscovery();
        target.setDatasourceId(datasourceId);
        target.setSourceTableMetadataId(sourceTable.getId());
        target.setSourceFieldMetadataId(sourceField.getId());
        target.setSourceTableName(sourceTable.getTableName());
        target.setSourceFieldName(sourceField.getFieldName());
        target.setTargetTableMetadataId(targetTable.getId());
        target.setTargetFieldMetadataId(targetField.getId());
        target.setTargetTableName(targetTable.getTableName());
        target.setTargetFieldName(targetField.getFieldName());
        target.setAssociationType(associationType);
        target.setJoinType("LEFT");
        target.setConfidence(confidence);
        target.setConfidenceLevel(confidenceLevel);
        target.setSourceType(sourceType);
        target.setDescription(description);
        return target;
    }

    private void put(LinkedHashMap<String, BusinessModelVos.AssociationDiscovery> discoveries,
                     BusinessModelVos.AssociationDiscovery discovery) {
        discoveries.putIfAbsent(discovery.getSourceFieldMetadataId() + ":" + discovery.getTargetFieldMetadataId(), discovery);
    }

    private boolean compatible(FieldMetadata source, FieldMetadata target) {
        String sourceType = normalizeType(source.getFieldType());
        String targetType = normalizeType(target.getFieldType());
        if (!StringUtils.hasText(sourceType) || !StringUtils.hasText(targetType)) {
            return true;
        }
        return sourceType.equals(targetType) || NUMERIC_TYPES.contains(sourceType) && NUMERIC_TYPES.contains(targetType);
    }

    private String normalizeType(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String normalized = value.toUpperCase(Locale.ROOT);
        int paren = normalized.indexOf('(');
        return paren >= 0 ? normalized.substring(0, paren) : normalized;
    }

    private String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).replace("_", "");
    }

    private String singular(String value) {
        if (value.endsWith("s") && value.length() > 1) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }
}
