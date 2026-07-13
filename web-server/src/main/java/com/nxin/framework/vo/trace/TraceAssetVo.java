package com.nxin.framework.vo.trace;

import java.io.Serializable;

public class TraceAssetVo implements Serializable {
    private Long id;
    private String assetType;
    private String assetKey;
    private String assetName;
    private String datasourceName;
    private String schemaName;
    private String tableName;
    private String location;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getAssetKey() { return assetKey; }
    public void setAssetKey(String assetKey) { this.assetKey = assetKey; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getDatasourceName() { return datasourceName; }
    public void setDatasourceName(String datasourceName) { this.datasourceName = datasourceName; }
    public String getSchemaName() { return schemaName; }
    public void setSchemaName(String schemaName) { this.schemaName = schemaName; }
    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
}
