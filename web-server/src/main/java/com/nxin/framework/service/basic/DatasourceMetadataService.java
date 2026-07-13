package com.nxin.framework.service.basic;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.event.DatasourceMetadataSyncEvent;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.utils.DatabaseMetaUtils;
import com.nxin.framework.utils.JdbcUrlUtils;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.database.Database;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.logging.LoggingObjectType;
import org.pentaho.di.core.logging.SimpleLoggingObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class DatasourceMetadataService {

    @Autowired
    private DatasourceService datasourceService;
    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Transactional
    public Map<String, Object> extract(Long datasourceId, String operator) throws JsonProcessingException {
        Datasource datasource = datasourceService.one(datasourceId);
        if (datasource == null) {
            throw new IllegalArgumentException("Datasource不存在或已删除");
        }
        String auditUser = firstNonBlank(operator, "SYSTEM");

        DatabaseMeta databaseMeta = DatabaseMetaUtils.initForMetadataExtraction(datasource);

        Database db = new Database(
                new SimpleLoggingObject("MetadataExtract", LoggingObjectType.SPOON, null),
                databaseMeta
        );

        try {
            db.connect();
            Connection sourceConnection = db.getConnection();
            DatabaseMetaData jdbcMeta = sourceConnection.getMetaData();

            MetadataScope scope = resolveMetadataScope(jdbcMeta, sourceConnection, datasource);
            String catalog = scope.catalog();
            String schema = scope.schema();
            log.info("元数据提取范围, datasourceId={}, datasourceName={}, catalog={}, schema={}, operator={}",
                    datasourceId, datasource.getName(), catalog, schema, auditUser);

            // ── 一次性加载该数据源全部已有元数据 ──
            List<TableMetadata> existingTables = tableMetadataMapper.selectList(
                    new LambdaQueryWrapper<TableMetadata>()
                            .eq(TableMetadata::getDatasourceId, datasourceId)
            );
            Map<String, TableMetadata> existingTableMap = new LinkedHashMap<>();
            Set<Long> existingTableIds = new HashSet<>();
            for (TableMetadata t : existingTables) {
                existingTableMap.put(tableKey(t.getSchemaName(), t.getTableName()), t);
                existingTableIds.add(t.getId());
            }

            // 一次性加载该数据源下所有字段元数据
            Map<Long, Map<String, FieldMetadata>> existingFieldMapByTable = new HashMap<>();
            if (!existingTableIds.isEmpty()) {
                List<FieldMetadata> allFields = fieldMetadataMapper.selectList(
                        new LambdaQueryWrapper<FieldMetadata>()
                                .in(FieldMetadata::getTableMetadataId, existingTableIds)
                );
                for (FieldMetadata f : allFields) {
                    existingFieldMapByTable
                            .computeIfAbsent(f.getTableMetadataId(), k -> new LinkedHashMap<>())
                            .put(f.getFieldName(), f);
                }
            }

            int tableCount = 0;
            int fieldCount = 0;
            Set<String> extractedTableKeys = new HashSet<>();

            // ── 第一阶段：遍历 JDBC 表结果，收集表数据 ──
            List<TableMetadata> tablesToInsert = new ArrayList<>();
            List<TableMetadata> tablesToUpdate = new ArrayList<>();
            // tableKey -> ResultSet 中的 catalog/schema/table 信息，用于后续查字段
            Map<String, TableRef> tableRefs = new LinkedHashMap<>();

            try (ResultSet tablesRs = jdbcMeta.getTables(catalog, schema, null, new String[]{"TABLE", "VIEW", "SYSTEM TABLE"})) {
                while (tablesRs.next()) {
                    String tableCat = firstNonBlank(tablesRs.getString("TABLE_CAT"), catalog);
                    String tableSchem = firstNonBlank(tablesRs.getString("TABLE_SCHEM"), schema);
                    String tableName = tablesRs.getString("TABLE_NAME");
                    String tableType = tablesRs.getString("TABLE_TYPE");
                    String remarks = tablesRs.getString("REMARKS");

                    String schemaName = firstNonBlank(tableSchem, datasource.getSchemaName());
                    String key = tableKey(schemaName, tableName);

                    if (extractedTableKeys.contains(key)) {
                        continue;
                    }
                    extractedTableKeys.add(key);

                    TableMetadata tableMeta = existingTableMap.get(key);
                    if (tableMeta == null) {
                        tableMeta = new TableMetadata();
                        tableMeta.setDatasourceId(datasourceId);
                        tableMeta.setDatasourceName(datasource.getName());
                        tableMeta.setCatalogName(tableCat);
                        tableMeta.setSchemaName(schemaName);
                        tableMeta.setTableName(tableName);
                        tableMeta.setTableType(tableType);
                        tableMeta.setTableComment(remarks != null ? remarks : "");
                        tableMeta.setStatus(Constant.ACTIVE);
                        tableMeta.setVersion(1);
                        tablesToInsert.add(tableMeta);
                    } else {
                        tableMeta.setCatalogName(tableCat);
                        tableMeta.setSchemaName(schemaName);
                        tableMeta.setTableType(tableType);
                        tableMeta.setTableComment(remarks != null ? remarks : "");
                        tableMeta.setStatus(Constant.ACTIVE);
                        tablesToUpdate.add(tableMeta);
                    }
                    tableCount++;
                    // 保存此表对应的 catalog/schema，后续查字段用
                    tableRefs.put(key, new TableRef(tableCat, tableSchem, tableName));
                }
            }
            log.info("元数据表批次准备完成, datasourceId={}, extractedTables={}, insertTables={}, updateTables={}",
                    datasourceId, tableCount, tablesToInsert.size(), tablesToUpdate.size());

            // ── 第二阶段：先写表，让新表获得自增ID ──
            batchInsertTables(tablesToInsert, auditUser);
            batchUpdateTables(tablesToUpdate, auditUser);

            // ── 第三阶段：收集字段（此时所有 tableMeta 都有 ID 了） ──
            List<FieldMetadata> allFieldsToInsert = new ArrayList<>();
            List<FieldMetadata> allFieldsToUpdate = new ArrayList<>();
            Map<String, Set<String>> extractedFieldNamesByTableKey = new HashMap<>();
            Map<Long, List<FieldMetadata>> activeFieldsByTableId = new LinkedHashMap<>();

            for (Map.Entry<String, TableRef> entry : tableRefs.entrySet()) {
                String key = entry.getKey();
                TableRef tableRef = entry.getValue();

                TableMetadata tableMeta = existingTableMap.get(key);
                if (tableMeta == null) {
                    // 从 tablesToInsert 中找到已插入的对象（现在有 ID 了）
                    for (TableMetadata t : tablesToInsert) {
                        if (tableKey(t.getSchemaName(), t.getTableName()).equals(key)) {
                            tableMeta = t;
                            break;
                        }
                    }
                }

                Map<String, FieldMetadata> existingFieldMap =
                        existingFieldMapByTable.getOrDefault(tableMeta.getId(), Collections.emptyMap());

                List<FieldMetadata> fieldsToInsert = new ArrayList<>();
                List<FieldMetadata> fieldsToUpdate = new ArrayList<>();
                Set<String> extractedFieldNames = new HashSet<>();

                collectFields(jdbcMeta, tableRef.catalog(), tableRef.schema(), tableRef.tableName(), tableMeta, existingFieldMap,
                        fieldsToInsert, fieldsToUpdate, extractedFieldNames);

                allFieldsToInsert.addAll(fieldsToInsert);
                allFieldsToUpdate.addAll(fieldsToUpdate);
                List<FieldMetadata> activeFields = new ArrayList<>();
                activeFields.addAll(existingFieldMap.values().stream()
                        .filter(field -> !fieldsToUpdate.contains(field))
                        .filter(field -> Constant.ACTIVE.equals(field.getStatus()))
                        .toList());
                activeFields.addAll(fieldsToInsert);
                activeFields.addAll(fieldsToUpdate);
                activeFieldsByTableId.put(tableMeta.getId(), activeFields);
                extractedFieldNamesByTableKey.put(key, extractedFieldNames);
                fieldCount += fieldsToInsert.size() + fieldsToUpdate.size();
            }

            // ── 第四阶段：JDBC Batch 写字段 + 失效处理 ──
            List<Long> inactiveTableIdList = new ArrayList<>();
            List<Long> inactiveFieldIds = new ArrayList<>();
            // 字段 insert/update
            batchInsertFields(allFieldsToInsert, auditUser);
            batchUpdateFields(allFieldsToUpdate, auditUser);

            // ── 失效处理 ──
            List<Long> inactiveTableIdsToBatchUpdate = new ArrayList<>();
            for (TableMetadata old : existingTables) {
                if (!Constant.ACTIVE.equals(old.getStatus())) {
                    continue;
                }
                String oldKey = tableKey(old.getSchemaName(), old.getTableName());
                if (!extractedTableKeys.contains(oldKey)) {
                    old.setStatus(Constant.INACTIVE);
                    inactiveTableIdsToBatchUpdate.add(old.getId());
                    inactiveTableIdList.add(old.getId());
                    existingFieldMapByTable.getOrDefault(old.getId(), Collections.emptyMap()).values().stream()
                            .map(FieldMetadata::getId)
                            .filter(Objects::nonNull)
                            .forEach(inactiveFieldIds::add);
                }
            }
            // 批量更新失效的表
            if (!inactiveTableIdsToBatchUpdate.isEmpty()) {
                batchUpdateTableStatus(inactiveTableIdsToBatchUpdate, Constant.INACTIVE, auditUser);
            }

            // 批量失效：整表删除对应的字段
            if (!inactiveTableIdList.isEmpty()) {
                batchUpdateFieldStatusByTableIds(inactiveTableIdList, Constant.INACTIVE, auditUser);
            }

            // 批量失效：仍ACTIVE的表内个别字段被删除的
            for (TableMetadata t : existingTables) {
                if (!Constant.ACTIVE.equals(t.getStatus()) || inactiveTableIdList.contains(t.getId())) {
                    continue;
                }
                String tKey = tableKey(t.getSchemaName(), t.getTableName());
                Map<String, FieldMetadata> efm = existingFieldMapByTable.getOrDefault(t.getId(), Collections.emptyMap());
                Set<String> extractedNames = extractedFieldNamesByTableKey.getOrDefault(tKey, Collections.emptySet());
                for (FieldMetadata oldField : efm.values()) {
                    if (Constant.ACTIVE.equals(oldField.getStatus()) && !extractedNames.contains(oldField.getFieldName())) {
                        inactiveFieldIds.add(oldField.getId());
                    }
                }
            }
            if (!inactiveFieldIds.isEmpty()) {
                batchUpdateFieldStatusByIds(inactiveFieldIds, Constant.INACTIVE, auditUser);
            }

            List<TableMetadata> changedTables = new ArrayList<>();
            changedTables.addAll(tablesToInsert);
            changedTables.addAll(tablesToUpdate);
            List<FieldMetadata> aliasContextFields = changedTables.stream()
                    .map(TableMetadata::getId)
                    .filter(Objects::nonNull)
                    .flatMap(tableId -> activeFieldsByTableId.getOrDefault(tableId, List.of()).stream())
                    .toList();
            publishAiMetadataSyncEvent(changedTables, aliasContextFields, inactiveTableIdList, inactiveFieldIds, auditUser);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("datasourceId", datasourceId);
            result.put("tableCount", tableCount);
            result.put("fieldCount", fieldCount);
            return result;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("元数据提取失败, datasourceId={}", datasourceId, e);
            throw new RuntimeException("元数据提取失败: " + e.getMessage(), e);
        } finally {
            db.close();
        }
    }

    // ── Batch Insert: basic_table_metadata ──

    private void batchInsertTables(List<TableMetadata> list, String auditUser) {
        if (list.isEmpty()) {
            log.info("批量插入表元数据跳过, count=0");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        String sql = "INSERT INTO basic_table_metadata (datasource_id, datasource_name, catalog_name, schema_name, " +
                "table_name, table_type, table_comment, status, creator, modifier, create_time, modify_time, version) " +
                "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)";
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                TableMetadata t = list.get(i);
                ps.setLong(1, t.getDatasourceId());
                setNullableString(ps, 2, t.getDatasourceName());
                setNullableString(ps, 3, t.getCatalogName());
                setNullableString(ps, 4, t.getSchemaName());
                ps.setString(5, t.getTableName());
                setNullableString(ps, 6, t.getTableType());
                ps.setString(7, t.getTableComment());
                ps.setString(8, t.getStatus());
                ps.setString(9, auditUser);
                ps.setString(10, auditUser);
                ps.setTimestamp(11, Timestamp.valueOf(now));
                ps.setTimestamp(12, Timestamp.valueOf(now));
                ps.setInt(13, t.getVersion());
            }

            @Override
            public int getBatchSize() {
                return list.size();
            }
        });
        log.info("批量插入表元数据完成, count={}, affectedRows={}", list.size(), affectedRows(results));
        hydrateInsertedTableIds(list);
    }

    // ── Batch Update: basic_table_metadata ──

    private void batchUpdateTables(List<TableMetadata> list, String auditUser) {
        if (list.isEmpty()) {
            log.info("批量更新表元数据跳过, count=0");
            return;
        }
        String sql = "UPDATE basic_table_metadata SET catalog_name=?, schema_name=?, table_type=?, table_comment=?, status=?, " +
                "modifier=?, modify_time=?, version=version+1 WHERE id=? AND version=?";
        LocalDateTime now = LocalDateTime.now();
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                TableMetadata t = list.get(i);
                setNullableString(ps, 1, t.getCatalogName());
                setNullableString(ps, 2, t.getSchemaName());
                setNullableString(ps, 3, t.getTableType());
                ps.setString(4, t.getTableComment());
                ps.setString(5, t.getStatus());
                ps.setString(6, auditUser);
                ps.setTimestamp(7, Timestamp.valueOf(now));
                ps.setLong(8, t.getId());
                ps.setInt(9, t.getVersion());
            }

            @Override
            public int getBatchSize() {
                return list.size();
            }
        });
        applyVersionIncrement(list, results);
        log.info("批量更新表元数据完成, count={}, affectedRows={}", list.size(), affectedRows(results));
        logUpdateMisses("表元数据", list, results);
    }

    // ── Batch Insert: basic_field_metadata ──

    private void batchInsertFields(List<FieldMetadata> list, String auditUser) {
        if (list.isEmpty()) {
            log.info("批量插入字段元数据跳过, count=0");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        String sql = "INSERT INTO basic_field_metadata (table_metadata_id, field_name, field_comment, field_type, " +
                "data_type, column_size, decimal_digits, nullable, ordinal_position, " +
                "primary_key, foreign_key, foreign_table_name, foreign_field_name, " +
                "index_name, index_type, unique_index, status, creator, modifier, create_time, modify_time, version) " +
                "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                FieldMetadata f = list.get(i);
                ps.setLong(1, f.getTableMetadataId());
                ps.setString(2, f.getFieldName());
                ps.setString(3, f.getFieldComment());
                setNullableString(ps, 4, f.getFieldType());
                setNullableInt(ps, 5, f.getDataType());
                setNullableInt(ps, 6, f.getColumnSize());
                setNullableInt(ps, 7, f.getDecimalDigits());
                ps.setBoolean(8, Boolean.TRUE.equals(f.getNullable()));
                setNullableInt(ps, 9, f.getOrdinalPosition());
                ps.setBoolean(10, Boolean.TRUE.equals(f.getPrimaryKey()));
                ps.setBoolean(11, Boolean.TRUE.equals(f.getForeignKey()));
                setNullableString(ps, 12, f.getForeignTableName());
                setNullableString(ps, 13, f.getForeignFieldName());
                setNullableString(ps, 14, f.getIndexName());
                setNullableString(ps, 15, f.getIndexType());
                ps.setBoolean(16, Boolean.TRUE.equals(f.getUniqueIndex()));
                ps.setString(17, f.getStatus());
                ps.setString(18, auditUser);
                ps.setString(19, auditUser);
                ps.setTimestamp(20, Timestamp.valueOf(now));
                ps.setTimestamp(21, Timestamp.valueOf(now));
                ps.setInt(22, f.getVersion());
            }

            @Override
            public int getBatchSize() {
                return list.size();
            }
        });
        log.info("批量插入字段元数据完成, count={}, affectedRows={}", list.size(), affectedRows(results));
        hydrateInsertedFieldIds(list);
    }

    // ── Batch Update: basic_field_metadata ──

    private void batchUpdateFields(List<FieldMetadata> list, String auditUser) {
        if (list.isEmpty()) {
            log.info("批量更新字段元数据跳过, count=0");
            return;
        }
        String sql = "UPDATE basic_field_metadata SET field_comment=?, field_type=?, data_type=?, column_size=?, " +
                "decimal_digits=?, nullable=?, ordinal_position=?, primary_key=?, foreign_key=?, " +
                "foreign_table_name=?, foreign_field_name=?, index_name=?, index_type=?, unique_index=?, " +
                "status=?, modifier=?, modify_time=?, version=version+1 WHERE id=? AND version=?";
        LocalDateTime now = LocalDateTime.now();
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                FieldMetadata f = list.get(i);
                ps.setString(1, f.getFieldComment());
                setNullableString(ps, 2, f.getFieldType());
                setNullableInt(ps, 3, f.getDataType());
                setNullableInt(ps, 4, f.getColumnSize());
                setNullableInt(ps, 5, f.getDecimalDigits());
                ps.setBoolean(6, Boolean.TRUE.equals(f.getNullable()));
                setNullableInt(ps, 7, f.getOrdinalPosition());
                ps.setBoolean(8, Boolean.TRUE.equals(f.getPrimaryKey()));
                ps.setBoolean(9, Boolean.TRUE.equals(f.getForeignKey()));
                setNullableString(ps, 10, f.getForeignTableName());
                setNullableString(ps, 11, f.getForeignFieldName());
                setNullableString(ps, 12, f.getIndexName());
                setNullableString(ps, 13, f.getIndexType());
                ps.setBoolean(14, Boolean.TRUE.equals(f.getUniqueIndex()));
                ps.setString(15, f.getStatus());
                ps.setString(16, auditUser);
                ps.setTimestamp(17, Timestamp.valueOf(now));
                ps.setLong(18, f.getId());
                ps.setInt(19, f.getVersion());
            }

            @Override
            public int getBatchSize() {
                return list.size();
            }
        });
        applyVersionIncrement(list, results);
        log.info("批量更新字段元数据完成, count={}, affectedRows={}", list.size(), affectedRows(results));
        logUpdateMisses("字段元数据", list, results);
    }

    private void publishAiMetadataSyncEvent(List<TableMetadata> changedTables,
                                            List<FieldMetadata> aliasContextFields,
                                            List<Long> inactiveTableIds,
                                            List<Long> inactiveFieldIds,
                                            String auditUser) {
        DatasourceMetadataSyncEvent event = new DatasourceMetadataSyncEvent(
                this,
                new ArrayList<>(changedTables),
                new ArrayList<>(aliasContextFields),
                new ArrayList<>(inactiveTableIds),
                new ArrayList<>(inactiveFieldIds),
                auditUser
        );
        eventPublisher.publishEvent(event);
        log.info("AI元数据索引同步事件已发布, changedTables={}, fields={}, inactiveTables={}, inactiveFields={}",
                changedTables.size(), aliasContextFields.size(), inactiveTableIds.size(), inactiveFieldIds.size());
    }

    private <T> void logUpdateMisses(String label, List<T> rows, int[] results) {
        for (int i = 0; i < rows.size() && i < results.length; i++) {
            if (results[i] != 0) {
                continue;
            }
            Object row = rows.get(i);
            if (row instanceof TableMetadata table) {
                log.warn("{}更新未命中, id={}, schemaName={}, tableName={}, version={}",
                        label, table.getId(), table.getSchemaName(), table.getTableName(), table.getVersion());
            } else if (row instanceof FieldMetadata field) {
                log.warn("{}更新未命中, id={}, tableMetadataId={}, fieldName={}, version={}",
                        label, field.getId(), field.getTableMetadataId(), field.getFieldName(), field.getVersion());
            } else {
                log.warn("{}更新未命中, rowIndex={}", label, i);
            }
        }
    }

    // ── Batch Update Status ──

    private void batchUpdateTableStatus(List<Long> ids, String status, String auditUser) {
        String sql = "UPDATE basic_table_metadata SET status=?, modifier=?, modify_time=? WHERE id=?";
        LocalDateTime now = LocalDateTime.now();
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                ps.setString(1, status);
                ps.setString(2, auditUser);
                ps.setTimestamp(3, Timestamp.valueOf(now));
                ps.setLong(4, ids.get(i));
            }

            @Override
            public int getBatchSize() {
                return ids.size();
            }
        });
        log.info("批量更新失效表元数据完成, count={}, affectedRows={}", ids.size(), affectedRows(results));
    }

    private void batchUpdateFieldStatusByTableIds(List<Long> tableIds, String status, String auditUser) {
        String sql = "UPDATE basic_field_metadata SET status=?, modifier=?, modify_time=? WHERE table_metadata_id=? AND status=?";
        LocalDateTime now = LocalDateTime.now();
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                ps.setString(1, status);
                ps.setString(2, auditUser);
                ps.setTimestamp(3, Timestamp.valueOf(now));
                ps.setLong(4, tableIds.get(i));
                ps.setString(5, Constant.ACTIVE);
            }

            @Override
            public int getBatchSize() {
                return tableIds.size();
            }
        });
        log.info("批量按表失效字段元数据完成, count={}, affectedRows={}", tableIds.size(), affectedRows(results));
    }

    private void batchUpdateFieldStatusByIds(List<Long> ids, String status, String auditUser) {
        String sql = "UPDATE basic_field_metadata SET status=?, modifier=?, modify_time=? WHERE id=?";
        LocalDateTime now = LocalDateTime.now();
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                ps.setString(1, status);
                ps.setString(2, auditUser);
                ps.setTimestamp(3, Timestamp.valueOf(now));
                ps.setLong(4, ids.get(i));
            }

            @Override
            public int getBatchSize() {
                return ids.size();
            }
        });
        log.info("批量按字段失效字段元数据完成, count={}, affectedRows={}", ids.size(), affectedRows(results));
    }

    private <T> void applyVersionIncrement(List<T> rows, int[] results) {
        for (int i = 0; i < rows.size() && i < results.length; i++) {
            if (results[i] <= 0) {
                continue;
            }
            Object row = rows.get(i);
            if (row instanceof TableMetadata table) {
                table.setVersion(table.getVersion() == null ? 1 : table.getVersion() + 1);
            } else if (row instanceof FieldMetadata field) {
                field.setVersion(field.getVersion() == null ? 1 : field.getVersion() + 1);
            }
        }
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

    private void hydrateInsertedTableIds(List<TableMetadata> insertedTables) {
        if (insertedTables.isEmpty()) {
            return;
        }
        Long datasourceId = insertedTables.get(0).getDatasourceId();
        List<TableMetadata> persisted = tableMetadataMapper.selectList(
                new LambdaQueryWrapper<TableMetadata>()
                        .eq(TableMetadata::getDatasourceId, datasourceId)
                        .in(TableMetadata::getTableName, insertedTables.stream()
                                .map(TableMetadata::getTableName)
                                .distinct()
                                .toList())
        );
        Map<String, Long> idsByKey = new HashMap<>();
        for (TableMetadata table : persisted) {
            idsByKey.put(tableKey(table.getSchemaName(), table.getTableName()), table.getId());
        }
        for (TableMetadata table : insertedTables) {
            table.setId(idsByKey.get(tableKey(table.getSchemaName(), table.getTableName())));
            if (table.getId() == null) {
                throw new IllegalStateException("表元数据插入后未能回填ID: "
                        + table.getSchemaName() + "." + table.getTableName());
            }
        }
    }

    private void hydrateInsertedFieldIds(List<FieldMetadata> insertedFields) {
        if (insertedFields.isEmpty()) {
            return;
        }
        List<FieldMetadata> persisted = fieldMetadataMapper.selectList(
                new LambdaQueryWrapper<FieldMetadata>()
                        .in(FieldMetadata::getTableMetadataId, insertedFields.stream()
                                .map(FieldMetadata::getTableMetadataId)
                                .distinct()
                                .toList())
                        .in(FieldMetadata::getFieldName, insertedFields.stream()
                                .map(FieldMetadata::getFieldName)
                                .distinct()
                                .toList())
        );
        Map<String, Long> idsByKey = new HashMap<>();
        for (FieldMetadata field : persisted) {
            idsByKey.put(fieldKey(field.getTableMetadataId(), field.getFieldName()), field.getId());
        }
        for (FieldMetadata field : insertedFields) {
            field.setId(idsByKey.get(fieldKey(field.getTableMetadataId(), field.getFieldName())));
            if (field.getId() == null) {
                throw new IllegalStateException("字段元数据插入后未能回填ID: tableMetadataId="
                        + field.getTableMetadataId() + ", fieldName=" + field.getFieldName());
            }
        }
    }

    // ── JDBC Helper ──

    private void setNullableString(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val != null) {
            ps.setString(idx, val);
        } else {
            ps.setNull(idx, Types.VARCHAR);
        }
    }

    private void setNullableInt(PreparedStatement ps, int idx, Integer val) throws SQLException {
        if (val != null) {
            ps.setInt(idx, val);
        } else {
            ps.setNull(idx, Types.INTEGER);
        }
    }

    // ── 字段收集（不写库） ──

    private void collectFields(DatabaseMetaData jdbcMeta, String catalog, String schema,
                               String tableName, TableMetadata tableMeta,
                               Map<String, FieldMetadata> existingFieldMap,
                               List<FieldMetadata> fieldsToInsert,
                               List<FieldMetadata> fieldsToUpdate,
                               Set<String> extractedFieldNames) throws Exception {

        // 主键
        Set<String> pkFields = new HashSet<>();
        try (ResultSet pkRs = jdbcMeta.getPrimaryKeys(catalog, schema, tableName)) {
            while (pkRs.next()) {
                pkFields.add(pkRs.getString("COLUMN_NAME"));
            }
        }

        // 外键
        Map<String, String[]> fkFields = new HashMap<>();
        try (ResultSet fkRs = jdbcMeta.getImportedKeys(catalog, schema, tableName)) {
            while (fkRs.next()) {
                String fkCol = fkRs.getString("FKCOLUMN_NAME");
                String pkTable = fkRs.getString("PKTABLE_NAME");
                String pkCol = fkRs.getString("PKCOLUMN_NAME");
                fkFields.put(fkCol, new String[]{pkTable, pkCol});
            }
        }

        // 索引（只遍历一次）
        Map<String, IndexDetail> indexDetails = new HashMap<>();
        try (ResultSet idxRs = jdbcMeta.getIndexInfo(catalog, schema, tableName, false, true)) {
            while (idxRs.next()) {
                String colName = idxRs.getString("COLUMN_NAME");
                if (colName == null) {
                    continue;
                };
                String idxName = idxRs.getString("INDEX_NAME");
                boolean unique = !idxRs.getBoolean("NON_UNIQUE");
                String idxType = indexTypeName(idxRs.getShort("TYPE"));
                indexDetails.put(colName, new IndexDetail(idxName, idxType, unique));
            }
        }

        // 字段
        try (ResultSet colRs = jdbcMeta.getColumns(catalog, schema, tableName, null)) {
            while (colRs.next()) {
                String colName = colRs.getString("COLUMN_NAME");
                String remarks = colRs.getString("REMARKS");
                String typeName = colRs.getString("TYPE_NAME");
                int dataType = colRs.getInt("DATA_TYPE");
                int colSize = colRs.getInt("COLUMN_SIZE");
                int decDigits = colRs.getInt("DECIMAL_DIGITS");
                String nullableStr = colRs.getString("IS_NULLABLE");
                int ordinal = colRs.getInt("ORDINAL_POSITION");

                boolean isPk = pkFields.contains(colName);
                String[] fkInfo = fkFields.get(colName);
                boolean isFk = fkInfo != null;
                IndexDetail idxDetail = indexDetails.get(colName);

                extractedFieldNames.add(colName);

                FieldMetadata field = existingFieldMap.get(colName);
                if (field == null) {
                    field = new FieldMetadata();
                    field.setTableMetadataId(tableMeta.getId());
                    field.setFieldName(colName);
                    field.setFieldComment(remarks != null ? remarks : "");
                    field.setFieldType(typeName);
                    field.setDataType(dataType);
                    field.setColumnSize(colSize);
                    field.setDecimalDigits(decDigits);
                    field.setNullable("YES".equalsIgnoreCase(nullableStr));
                    field.setOrdinalPosition(ordinal);
                    field.setPrimaryKey(isPk);
                    field.setForeignKey(isFk);
                    field.setForeignTableName(isFk ? fkInfo[0] : null);
                    field.setForeignFieldName(isFk ? fkInfo[1] : null);
                    field.setIndexName(idxDetail != null ? idxDetail.name : null);
                    field.setIndexType(idxDetail != null ? idxDetail.type : null);
                    field.setUniqueIndex(idxDetail != null && idxDetail.unique);
                    field.setStatus(Constant.ACTIVE);
                    field.setVersion(1);
                    fieldsToInsert.add(field);
                } else {
                    field.setFieldComment(remarks != null ? remarks : "");
                    field.setFieldType(typeName);
                    field.setDataType(dataType);
                    field.setColumnSize(colSize);
                    field.setDecimalDigits(decDigits);
                    field.setNullable("YES".equalsIgnoreCase(nullableStr));
                    field.setOrdinalPosition(ordinal);
                    field.setPrimaryKey(isPk);
                    field.setForeignKey(isFk);
                    field.setForeignTableName(isFk ? fkInfo[0] : null);
                    field.setForeignFieldName(isFk ? fkInfo[1] : null);
                    field.setIndexName(idxDetail != null ? idxDetail.name : null);
                    field.setIndexType(idxDetail != null ? idxDetail.type : null);
                    field.setUniqueIndex(idxDetail != null && idxDetail.unique);
                    field.setStatus(Constant.ACTIVE);
                    fieldsToUpdate.add(field);
                }
            }
        }
    }

    private String resolveCatalog(DatabaseMetaData meta, String schemaName) throws Exception {
        if (schemaName == null) {
            return null;
        }
        try (ResultSet rs = meta.getCatalogs()) {
            while (rs.next()) {
                if (schemaName.equalsIgnoreCase(rs.getString("TABLE_CAT"))) {
                    return rs.getString("TABLE_CAT");
                }
            }
        }
        return null;
    }

    private String resolveSchema(DatabaseMetaData meta, String schemaName) throws Exception {
        if (schemaName == null) return null;
        try (ResultSet rs = meta.getSchemas()) {
            while (rs.next()) {
                if (schemaName.equalsIgnoreCase(rs.getString("TABLE_SCHEM"))) {
                    return rs.getString("TABLE_SCHEM");
                }
            }
        }
        return null;
    }

    MetadataScope resolveMetadataScope(DatabaseMetaData meta,
                                       Connection connection,
                                       Datasource datasource) throws Exception {
        String configured = trimToNull(datasource.getSchemaName());
        String currentCatalog = trimToNull(connection.getCatalog());
        String currentSchema = currentSchema(connection);
        String databaseFromUrl = trimToNull(JdbcUrlUtils.parse(datasource.getUrl()).get("database"));
        String matchedCatalog = resolveCatalog(meta, configured);
        String matchedSchema = resolveSchema(meta, configured);
        String matchedCurrentSchema = resolveSchema(meta, currentSchema);
        String matchedPublicSchema = resolveSchema(meta, "public");
        String category = datasource.getCategory();
        String url = datasource.getUrl();
        boolean catalogDatabase = isCatalogDatabase(category, url);
        boolean configuredIsDatabase = equalsIgnoreCase(configured, currentCatalog)
                || equalsIgnoreCase(configured, databaseFromUrl);

        String catalog;
        String schema;
        if (matchedSchema != null) {
            catalog = firstNonBlank(currentCatalog, databaseFromUrl);
            schema = matchedSchema;
        } else if (matchedCatalog != null) {
            catalog = matchedCatalog;
            schema = firstNonBlank(safeCurrentSchema(currentSchema, matchedCurrentSchema), configured, matchedPublicSchema);
        } else if (catalogDatabase) {
            catalog = firstNonBlank(currentCatalog, databaseFromUrl, configuredIsDatabase ? configured : null);
            if (configuredIsDatabase) {
                schema = firstNonBlank(safeCurrentSchema(currentSchema, matchedCurrentSchema), configured, matchedPublicSchema);
            } else {
                schema = firstNonBlank(resolveSchema(meta, configured), configured, currentSchema,
                        matchedPublicSchema);
            }
        } else {
            catalog = firstNonBlank(matchedCatalog, currentCatalog);
            schema = firstNonBlank(matchedSchema, configured, currentSchema);
        }

        log.info("数据源元数据作用域: datasourceId={}, category={}, configuredSchemaName={}, catalog={}, schema={}",
                datasource.getId(), datasource.getCategory(), datasource.getSchemaName(), catalog, schema);
        return new MetadataScope(catalog, schema);
    }

    private String currentSchema(Connection connection) {
        try {
            return trimToNull(connection.getSchema());
        } catch (Exception ignored) {
            return null;
        }
    }

    private String safeCurrentSchema(String currentSchema, String matchedCurrentSchema) {
        if (currentSchema == null) {
            return null;
        }
        if ("public".equalsIgnoreCase(currentSchema) && matchedCurrentSchema == null) {
            return null;
        }
        return currentSchema;
    }

    private boolean isCatalogDatabase(String category, String url) {
        String text = ((category == null ? "" : category) + " " + (url == null ? "" : url)).toLowerCase(Locale.ROOT);
        return text.contains("postgres")
                || text.contains("kingbase")
                || text.contains("kingbase8");
    }

    private boolean equalsIgnoreCase(String left, String right) {
        return left != null && right != null && left.equalsIgnoreCase(right);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trimToNull(value);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String tableKey(String schema, String table) {
        return (schema != null ? schema : "") + "." + table;
    }

    private String fieldKey(Long tableMetadataId, String fieldName) {
        return tableMetadataId + "." + fieldName;
    }

    private String indexTypeName(short type) {
        return switch (type) {
            case 0 -> "STATISTIC";
            case 1 -> "CLUSTERED";
            case 2 -> "HASHED";
            case 3 -> "OTHER";
            default -> "UNKNOWN";
        };
    }

    record MetadataScope(String catalog, String schema) {}

    private record TableRef(String catalog, String schema, String tableName) {}

    private record IndexDetail(String name, String type, boolean unique) {}
}
