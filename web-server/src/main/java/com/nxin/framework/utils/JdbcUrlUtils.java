package com.nxin.framework.utils;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JDBC URL 解析工具，从 Generic 模式的 JDBC URL 中提取 host、port、database 信息
 */
public final class JdbcUrlUtils {

    private JdbcUrlUtils() {
    }

    /**
     * 解析 JDBC URL，提取 host、port、database
     * 支持常见格式：
     * - jdbc:mysql://host:port/database?params
     * - jdbc:postgresql://host:port/database?params
     * - jdbc:oracle:thin:@host:port:SID
     * - jdbc:oracle:thin:@//host:port/service
     * - jdbc:sqlserver://host:port;databaseName=xxx
     * - jdbc:dm://host:port/database
     * - jdbc:kingbase8://host:port/database
     */
    public static Map<String, String> parse(String url) {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("host", "");
        result.put("port", "");
        result.put("database", "");

        if (url == null || !url.startsWith("jdbc:")) {
            return result;
        }

        String stripped = url.substring("jdbc:".length());

        // Oracle thin @//host:port/service
        if (stripped.startsWith("oracle:thin:@//")) {
            parseOracleThinLong(stripped, result);
            return result;
        }
        // Oracle thin @host:port:SID
        if (stripped.startsWith("oracle:thin:@")) {
            parseOracleThinShort(stripped, result);
            return result;
        }

        // 标准格式: mysql://host:port/db?params  postgresql://host:port/db?params 等
        int slashSlash = stripped.indexOf("://");
        if (slashSlash >= 0) {
            parseStandardFormat(stripped, slashSlash, result);
        }

        return result;
    }

    private static void parseStandardFormat(String stripped, int schemeEnd, Map<String, String> result) {
        String afterScheme = stripped.substring(schemeEnd + "://".length());

        // 去掉 query 和 fragment
        int queryIdx = afterScheme.indexOf('?');
        if (queryIdx >= 0) {
            afterScheme = afterScheme.substring(0, queryIdx);
        }
        int fragmentIdx = afterScheme.indexOf('#');
        if (fragmentIdx >= 0) {
            afterScheme = afterScheme.substring(0, fragmentIdx);
        }

        // SQL Server 用分号分隔参数
        if (afterScheme.contains(";")) {
            parseSqlServerFormat(afterScheme, result);
            return;
        }

        // host:port/database
        String hostPortDb = afterScheme;
        int slashIdx = hostPortDb.indexOf('/');
        String hostPort;
        String database = "";
        if (slashIdx >= 0) {
            hostPort = hostPortDb.substring(0, slashIdx);
            database = hostPortDb.substring(slashIdx + 1);
        } else {
            hostPort = hostPortDb;
        }

        parseHostPort(hostPort, result);
        if (!database.isEmpty()) {
            result.put("database", database);
        }
    }

    private static void parseSqlServerFormat(String afterScheme, Map<String, String> result) {
        int semiIdx = afterScheme.indexOf(';');
        String hostPort = afterScheme.substring(0, semiIdx);
        String params = afterScheme.substring(semiIdx + 1);

        parseHostPort(hostPort, result);

        // 从参数中提取 databaseName
        for (String param : params.split(";")) {
            String[] kv = param.split("=", 2);
            if (kv.length == 2) {
                String key = kv[0].trim();
                String value = kv[1].trim();
                if ("databaseName".equalsIgnoreCase(key) || "database".equalsIgnoreCase(key)) {
                    result.put("database", value);
                }
            }
        }
    }

    private static void parseOracleThinLong(String stripped, Map<String, String> result) {
        // oracle:thin:@//host:port/service
        String rest = stripped.substring("oracle:thin:@//".length());
        int slashIdx = rest.indexOf('/');
        String hostPort;
        if (slashIdx >= 0) {
            hostPort = rest.substring(0, slashIdx);
            result.put("database", rest.substring(slashIdx + 1));
        } else {
            hostPort = rest;
        }
        parseHostPort(hostPort, result);
    }

    private static void parseOracleThinShort(String stripped, Map<String, String> result) {
        // oracle:thin:@host:port:SID
        String rest = stripped.substring("oracle:thin:@".length());
        String[] parts = rest.split(":");
        if (parts.length >= 1) result.put("host", parts[0]);
        if (parts.length >= 2) result.put("port", parts[1]);
        if (parts.length >= 3) result.put("database", parts[2]);
    }

    private static void parseHostPort(String hostPort, Map<String, String> result) {
        // IPv6: [::1]:3306
        if (hostPort.startsWith("[")) {
            int bracketEnd = hostPort.indexOf(']');
            if (bracketEnd >= 0) {
                result.put("host", hostPort.substring(1, bracketEnd));
                if (bracketEnd + 1 < hostPort.length() && hostPort.charAt(bracketEnd + 1) == ':') {
                    result.put("port", hostPort.substring(bracketEnd + 2));
                }
            }
            return;
        }
        // host:port
        int colonIdx = hostPort.lastIndexOf(':');
        if (colonIdx >= 0) {
            result.put("host", hostPort.substring(0, colonIdx));
            result.put("port", hostPort.substring(colonIdx + 1));
        } else {
            result.put("host", hostPort);
        }
    }
}
