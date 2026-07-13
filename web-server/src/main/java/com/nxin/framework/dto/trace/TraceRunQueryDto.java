package com.nxin.framework.dto.trace;

import java.io.Serializable;
import java.time.LocalDateTime;

public class TraceRunQueryDto implements Serializable {
    private Long projectId;
    private Long shellId;
    private Long assetId;
    private String keyword;
    private String fieldName;
    private String status;
    private String runType;
    private LocalDateTime startedFrom;
    private LocalDateTime startedTo;
    private int pageNo = 1;
    private int pageSize = 10;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShellId() { return shellId; }
    public void setShellId(Long shellId) { this.shellId = shellId; }
    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRunType() { return runType; }
    public void setRunType(String runType) { this.runType = runType; }
    public LocalDateTime getStartedFrom() { return startedFrom; }
    public void setStartedFrom(LocalDateTime startedFrom) { this.startedFrom = startedFrom; }
    public LocalDateTime getStartedTo() { return startedTo; }
    public void setStartedTo(LocalDateTime startedTo) { this.startedTo = startedTo; }
    public int getPageNo() { return pageNo; }
    public void setPageNo(int pageNo) { this.pageNo = pageNo; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
}
