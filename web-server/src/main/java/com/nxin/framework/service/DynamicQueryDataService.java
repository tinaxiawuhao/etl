package com.nxin.framework.service;

import com.nxin.framework.enums.Constant;
import com.nxin.framework.service.basic.DatasourceService;
import com.nxin.framework.utils.DatabaseMetaUtils;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.database.Database;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.database.DatabaseMetaInformation;
import org.pentaho.di.core.database.SqlScriptStatement;
import org.pentaho.di.core.encryption.Encr;
import org.pentaho.di.core.exception.KettlePluginException;
import org.pentaho.di.core.logging.LoggingObjectType;
import org.pentaho.di.core.logging.SimpleLoggingObject;
import org.pentaho.di.core.row.RowMeta;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.core.row.ValueMetaInterface;
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.core.row.value.ValueMetaNone;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.sql.ResultSet;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Service
public class DynamicQueryDataService {
    private static final Pattern READ_ONLY_PREVIEW_SQL = Pattern.compile("(?is)^(select|show|desc|describe|explain)\\b.*");
    private static final Pattern WRITE_OR_SCRIPT_SQL = Pattern.compile("(?is).*\\b(insert|update|delete|merge|replace|truncate|drop|alter|create|grant|revoke|call|exec|execute)\\b.*");

    @Autowired
    private DatasourceService datasourceService;

    public Map<String, Object> preview(DatabaseInfo databaseInfo, String sql) throws Exception {
        validateReadOnlyPreviewSql(sql);
        Map<String, Object> result = new HashMap<>(0);
        List<String> headers = new ArrayList<>(0);
        List<Map<String, String>> records = new ArrayList<>(0);
        DatabaseMeta databaseMeta = DatabaseMetaUtils.init(databaseInfo.name, databaseInfo.category, databaseInfo.host, databaseInfo.schemaName, databaseInfo.port, databaseInfo.username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(databaseInfo.password), databaseInfo.url, databaseInfo.driver);
//        DatabaseMeta databaseMeta = new DatabaseMeta(name, DatasourceType.getValue(category), "JDBC", host, schemaName, port, username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(password));
        List<SqlScriptStatement> statements = databaseMeta.getDatabaseInterface().getSqlScriptStatements(sql + Const.CR);
        Database db = new Database(new SimpleLoggingObject("Spoon", LoggingObjectType.SPOON, null), databaseMeta);
        try {
            db.connect();
            for (SqlScriptStatement sss : statements) {
                List<Object[]> rows = db.getRows(sss.getStatement(), 20);
                RowMetaInterface rowMeta = db.getReturnRowMeta();
                for (int i = 0; i < rowMeta.size(); i++) {
                    ValueMetaInterface v = rowMeta.getValueMeta(i);
                    headers.add(v.getName());
                }
                for (Object[] row : rows) {
                    Map<String, String> record = new HashMap<>(0);
                    for (int c = 0; c < rowMeta.size(); c++) {
                        ValueMetaInterface v = rowMeta.getValueMeta(c);
                        record.put(v.getName(), v.getString(row[c]));
                    }
                    records.add(record);
                }
            }
            result.put("headers", headers);
            result.put("records", records);
            return result;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw e;
        } finally {
            db.close();
        }
    }

    public List<Map<String, Object>> structure(DatabaseInfo databaseInfo) throws Exception {
        List<Map<String, Object>> response = new ArrayList<>(0);
        DatabaseMeta databaseMeta = DatabaseMetaUtils.init(databaseInfo.name, databaseInfo.category, databaseInfo.host, databaseInfo.schemaName, databaseInfo.port, databaseInfo.username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(databaseInfo.password), databaseInfo.url, databaseInfo.driver);
//        DatabaseMeta databaseMeta = new DatabaseMeta(name, DatasourceType.getValue(category), "JDBC", host, schemaName, port, username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(password));
        Database db = new Database(new SimpleLoggingObject("Spoon", LoggingObjectType.SPOON, null), databaseMeta);
        try {
            db.connect();
            String key;
            boolean hasSchema = databaseInfo.schemaName != null && !databaseInfo.schemaName.isEmpty();
            if (hasSchema && Arrays.asList(db.getCatalogs()).contains(databaseInfo.schemaName)) {
                key = databaseInfo.schemaName;
            } else if (hasSchema && Arrays.asList(db.getSchemas()).contains(databaseInfo.schemaName)) {
                key = databaseInfo.schemaName;
            } else if (hasSchema) {
                key = databaseInfo.schemaName;
            } else {
                key = null;
            }
            DatabaseMetaInformation databaseMetaInformation = new DatabaseMetaInformation(databaseMeta);
            databaseMetaInformation.setDbInfo(db.getDatabaseMeta());
            databaseMetaInformation.getData(new SimpleLoggingObject("Spoon", LoggingObjectType.SPOON, null), null);
            Map<String, Collection<String>> tableMap = databaseMetaInformation.getTableMap();
            if (!CollectionUtils.isEmpty(tableMap)) {
                List<String> tableKeys = new ArrayList<>(0);
                if (tableMap.containsKey(key)) {
                    tableKeys.add(key);
                } else if (key == null) {
                    tableKeys.addAll(tableMap.keySet());
                }
                Collections.sort(tableKeys);
                for (String schema : tableKeys) {
                    if (tableMap.containsKey(schema)) {
                        List<String> tables = new ArrayList<>(tableMap.get(schema));
                        Collections.sort(tables);
                        for (String table : tables) {
                            Map<String, Object> result = new HashMap<>(0);
                            result.put("name", schema.concat(".").concat(table));
                            result.put("type", "TABLE");
                            response.add(result);
                        }
                    }
                }
            }
            Map<String, Collection<String>> viewMap = databaseMetaInformation.getViewMap();
            if (!CollectionUtils.isEmpty(viewMap)) {
                List<String> viewKeys = new ArrayList<>(0);
                if (viewMap.containsKey(key)) {
                    viewKeys.add(key);
                } else if (key == null) {
                    viewKeys.addAll(viewMap.keySet());
                }
                Collections.sort(viewKeys);
                for (String schema : viewKeys) {
                    if (viewMap.containsKey(schema)) {
                        List<String> views = new ArrayList<>(viewMap.get(schema));
                        Collections.sort(views);
                        for (String view : views) {
                            Map<String, Object> result = new HashMap<>(0);
                            result.put("name", schema.concat(".").concat(view));
                            result.put("type", "VIEW");
                            response.add(result);
                        }
                    }
                }
            }
            return response;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw e;
        } finally {
            db.close();
        }
    }

    public List<Map<String, Object>> structure(DatabaseInfo databaseInfo, String tableName) throws Exception {
        List<Map<String, Object>> response = new ArrayList<>(0);
        DatabaseMeta databaseMeta = DatabaseMetaUtils.init(databaseInfo.name, databaseInfo.category, databaseInfo.host, databaseInfo.schemaName, databaseInfo.port, databaseInfo.username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(databaseInfo.password), databaseInfo.url, databaseInfo.driver);
        Database db = new Database(new SimpleLoggingObject("Spoon", LoggingObjectType.SPOON, null), databaseMeta);
        try {
            db.connect();
            db.getFirstRows(tableName, 1);
            RowMetaInterface rowMeta = db.getReturnRowMeta();
            for (int i = 0; i < rowMeta.size(); i++) {
                Map<String, Object> meta = new HashMap<>(2);
                ValueMetaInterface v = rowMeta.getValueMeta(i);
                meta.put("name", v.getName());
                meta.put("info", v.toStringMeta());
                response.add(meta);
            }
            return response;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw e;
        } finally {
            db.close();
        }
    }

    public List<String> fields(DatabaseInfo databaseInfo, String sql, List<DatabaseParameter> databaseParameters) throws Exception {
        List<String> response = new ArrayList<>(0);
        DatabaseMeta databaseMeta = DatabaseMetaUtils.init(databaseInfo.name, databaseInfo.category, databaseInfo.host, databaseInfo.schemaName, databaseInfo.port, databaseInfo.username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(databaseInfo.password), databaseInfo.url, databaseInfo.driver);
        Database db = new Database(new SimpleLoggingObject("Spoon", LoggingObjectType.SPOON, null), databaseMeta);
        try {
            db.connect();
            String newSql = db.environmentSubstitute(sql);
            RowMetaInterface fields;
            if (CollectionUtils.isEmpty(databaseParameters)) {
                fields = db.getQueryFields(newSql, false);
            } else {
                RowMetaInterface param = new RowMeta();
                for (DatabaseParameter databaseParameter : databaseParameters) {
                    ValueMetaInterface v;
                    try {
                        v = ValueMetaFactory.createValueMeta(databaseParameter.field, ValueMetaFactory.getIdForValueMeta(databaseParameter.category));
                    } catch (KettlePluginException e) {
                        v = new ValueMetaNone(databaseParameter.field);
                    }
                    param.addValueMeta(v);
                }
                fields = db.getQueryFields(newSql, true, param, new Object[param.size()]);
            }
            for (int i = 0; i < fields.size(); i++) {
                ValueMetaInterface v = fields.getValueMeta(i);
                response.add(v.getName());
            }
            return response;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw e;
        } finally {
            db.close();
        }
    }

    public Map<String, Object> query(DatabaseInfo databaseInfo, String sql) throws Exception {
        validateReadOnlyPreviewSql(sql);
        Map<String, Object> result = new HashMap<>(0);
        List<String> headers = new ArrayList<>(0);
        List<Map<String, Object>> records = new ArrayList<>(0);
        DatabaseMeta databaseMeta = DatabaseMetaUtils.init(databaseInfo.name, databaseInfo.category, databaseInfo.host, databaseInfo.schemaName, databaseInfo.port, databaseInfo.username, Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(databaseInfo.password), databaseInfo.url, databaseInfo.driver);
        Database db = new Database(new SimpleLoggingObject("Spoon", LoggingObjectType.SPOON, null), databaseMeta);
        try {
            db.connect();
            ResultSet rs = db.openQuery(sql + Const.CR);
            RowMetaInterface rowMeta = db.getReturnRowMeta();
            for (int i = 0; i < rowMeta.size(); i++) {
                ValueMetaInterface v = rowMeta.getValueMeta(i);
                headers.add(v.getName());
            }
            while (rs.next()) {
                Map<String, Object> record = new HashMap<>(0);
                for (String header : headers) {
                    record.put(header, rs.getObject(header));
                }
                records.add(record);
            }
            result.put("headers", headers);
            result.put("records", records);
            return result;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw e;
        } finally {
            db.close();
        }
    }

    public static void validateReadOnlyPreviewSql(String sql) {
        if (!StringUtils.hasText(sql)) {
            throw new IllegalArgumentException("SQL不能为空");
        }
        String normalized = sql.trim();
        if (normalized.contains("--") || normalized.contains("/*") || normalized.contains("*/")) {
            throw new IllegalArgumentException("预览SQL不允许包含注释");
        }
        if (normalized.endsWith(";")) {
            normalized = normalized.substring(0, normalized.length() - 1).trim();
        }
        if (normalized.contains(";")) {
            throw new IllegalArgumentException("预览SQL只允许单条只读语句");
        }
        if (!READ_ONLY_PREVIEW_SQL.matcher(normalized).matches() || WRITE_OR_SCRIPT_SQL.matcher(normalized).matches()) {
            throw new IllegalArgumentException("预览SQL只允许只读查询语句");
        }
    }

    public static class DatabaseInfo implements Serializable {
        private String name;
        private String category;
        private String host;
        private String schemaName;
        private String port;
        private String username;
        private String password;
        private String url;
        private String driver;

        public DatabaseInfo(String name, String category, String host, String schemaName, String port, String username, String password, String url, String driver) {
            this.name = name;
            this.category = category;
            this.host = host;
            this.schemaName = schemaName;
            this.port = port;
            this.username = username;
            this.password = password;
            this.url = url;
            this.driver = driver;
        }
    }

    public static class DatabaseParameter implements Serializable {
        private String field;
        private String category;
    }
}
