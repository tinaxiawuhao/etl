package com.nxin.framework.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.encryption.Encr;
import org.pentaho.di.core.database.GenericDatabaseMeta;

import java.util.List;
import java.util.Map;
import java.util.Properties;

public final class DatabaseMetaUtils {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private DatabaseMetaUtils() {
    }

    public static DatabaseMeta init(String name, String category, String host, String db, String port, String user, String pass, String url, String driver) {
        DatabaseMeta databaseMeta = new DatabaseMeta(name, category.toUpperCase(), null, host, db, port, user, pass);
        if (Constant.GENERIC.equals(category)) {
            Properties properties = new Properties();
            properties.put(GenericDatabaseMeta.ATRRIBUTE_CUSTOM_URL, url);
            properties.put(GenericDatabaseMeta.ATRRIBUTE_CUSTOM_DRIVER_CLASS, driver);
            databaseMeta.getDatabaseInterface().setAttributes(properties);
        }
        return databaseMeta;
    }

    public static DatabaseMeta init(Datasource datasource) throws JsonProcessingException {
        DatabaseMeta databaseMeta = initBase(datasource);
        applyDatasourceOptions(databaseMeta, datasource);
        return databaseMeta;
    }

    public static DatabaseMeta initForMetadataExtraction(Datasource datasource) throws JsonProcessingException {
        DatabaseMeta databaseMeta = initBase(datasource);
        applyDatasourceOptions(databaseMeta, datasource);
        return databaseMeta;
    }

    private static DatabaseMeta initBase(Datasource datasource) {
        return init(
                datasource.getName(),
                Boolean.TRUE.equals(datasource.getGeneric()) ? Constant.GENERIC : datasource.getCategory(),
                datasource.getHost(),
                datasource.getSchemaName(),
                datasource.getPort() == null ? null : String.valueOf(datasource.getPort()),
                datasource.getUsername(),
                Constant.PASSWORD_ENCRYPTED_PREFIX + Encr.encryptPassword(datasource.getPassword()),
                datasource.getUrl(),
                datasource.getDriver()
        );
    }

    public static void applyDatasourceOptions(DatabaseMeta databaseMeta,
                                              Datasource datasource) throws JsonProcessingException {
        databaseMeta.setStreamingResults(Boolean.TRUE.equals(datasource.getUseCursor()));
        Properties properties = new Properties();
        applyCustomOptions(databaseMeta, datasource, properties);

        if (Boolean.TRUE.equals(datasource.getUsePool())) {
            databaseMeta.setUsingConnectionPool(true);
            if (datasource.getPoolInitialSize() != null) {
                databaseMeta.setInitialPoolSize(datasource.getPoolInitialSize());
            }
            if (datasource.getPoolMaxSize() != null) {
                databaseMeta.setMaximumPoolSize(datasource.getPoolMaxSize());
            }
            putIfPresent(properties, "initialSize", datasource.getPoolInitial());
            putIfPresent(properties, "maxActive", datasource.getPoolMaxActive());
            putIfPresent(properties, "maxIdle", datasource.getPoolMaxIdle());
            putIfPresent(properties, "minIdle", datasource.getPoolMinIdle());
            putIfPresent(properties, "maxWait", datasource.getPoolMaxWait());
        }
        databaseMeta.setConnectionPoolingProperties(properties);
    }

    private static void applyCustomOptions(DatabaseMeta databaseMeta,
                                           Datasource datasource,
                                           Properties properties) throws JsonProcessingException {
        if (!hasText(datasource.getParameter())) {
            return;
        }

        List<Map<String, Object>> params = OBJECT_MAPPER.readValue(
                datasource.getParameter(),
                new TypeReference<>() {
                }
        );
        for (Map<String, Object> param : params) {
            String name = stringValue(param.get("name"));
            if (!hasText(name)) {
                continue;
            }
            String value = stringValue(param.get("value"));
            databaseMeta.addExtraOption(databaseMeta.getPluginId(), name, value);
            properties.put(name, value);
        }
    }

    private static void putIfPresent(Properties properties, String key, Object value) {
        if (value != null) {
            properties.put(key, value);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String stringValue(Object value) {
        return value == null ? null : value.toString();
    }
}
