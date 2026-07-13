package com.nxin.framework.vo.lineage;

public class LineageAssetVo {
    private Long id;
    private String assetType;
    private String assetKey;
    private String assetName;
    private String datasourceName;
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
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
}
