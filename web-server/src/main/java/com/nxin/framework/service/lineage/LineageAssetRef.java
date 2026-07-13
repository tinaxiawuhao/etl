package com.nxin.framework.service.lineage;

import java.util.Objects;

public class LineageAssetRef {
    private String assetType;
    private String assetKey;
    private String assetName;
    private Long datasourceId;
    private String datasourceName;
    private String schemaName;
    private String tableName;
    private String location;
    private Long projectId;

    public static LineageAssetRef databaseTable(Long projectId, String datasourceName, String table) {
        LineageAssetRef ref = new LineageAssetRef();
        ref.setAssetType(LineageAssetType.DATABASE_TABLE.name());
        ref.setDatasourceName(datasourceName);
        ref.setProjectId(projectId);
        ref.setAssetName(table);
        ref.setLocation(table);
        ref.setTableName(tableName(table));
        ref.setSchemaName(schemaName(table));
        ref.setAssetKey(ref.getAssetType() + "|" + nullToEmpty(datasourceName) + "|" + nullToEmpty(table));
        return ref;
    }

    private static String tableName(String table) {
        if (table == null) {
            return null;
        }
        int dot = table.lastIndexOf('.');
        return dot >= 0 ? table.substring(dot + 1) : table;
    }

    private static String schemaName(String table) {
        if (table == null) {
            return null;
        }
        int dot = table.lastIndexOf('.');
        return dot > 0 ? table.substring(0, dot) : null;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LineageAssetRef)) return false;
        LineageAssetRef that = (LineageAssetRef) o;
        return Objects.equals(assetType, that.assetType) && Objects.equals(assetKey, that.assetKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(assetType, assetKey);
    }

    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getAssetKey() { return assetKey; }
    public void setAssetKey(String assetKey) { this.assetKey = assetKey; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public Long getDatasourceId() { return datasourceId; }
    public void setDatasourceId(Long datasourceId) { this.datasourceId = datasourceId; }
    public String getDatasourceName() { return datasourceName; }
    public void setDatasourceName(String datasourceName) { this.datasourceName = datasourceName; }
    public String getSchemaName() { return schemaName; }
    public void setSchemaName(String schemaName) { this.schemaName = schemaName; }
    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
}
