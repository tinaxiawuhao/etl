package com.nxin.framework.vo.trace;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TraceRunVo implements Serializable {
    private Long id;
    private Long etlRunId;
    private Long projectId;
    private Long shellId;
    private String shellName;
    private Long rootShellId;
    private Long shellPublishId;
    private String instanceId;
    private String runType;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Long durationMs;
    private String message;
    private int relationCount;
    private int metricCount;
    private Long totalLinesRead;
    private Long totalLinesWritten;
    private Long totalLinesInput;
    private Long totalLinesUpdated;
    private Long totalLinesOutput;
    private Long totalLinesRejected;
    private Long totalErrors;
    private List<TraceAssetVo> sourceAssets = new ArrayList<>();
    private List<TraceAssetVo> targetAssets = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEtlRunId() { return etlRunId; }
    public void setEtlRunId(Long etlRunId) { this.etlRunId = etlRunId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShellId() { return shellId; }
    public void setShellId(Long shellId) { this.shellId = shellId; }
    public String getShellName() { return shellName; }
    public void setShellName(String shellName) { this.shellName = shellName; }
    public Long getRootShellId() { return rootShellId; }
    public void setRootShellId(Long rootShellId) { this.rootShellId = rootShellId; }
    public Long getShellPublishId() { return shellPublishId; }
    public void setShellPublishId(Long shellPublishId) { this.shellPublishId = shellPublishId; }
    public String getInstanceId() { return instanceId; }
    public void setInstanceId(String instanceId) { this.instanceId = instanceId; }
    public String getRunType() { return runType; }
    public void setRunType(String runType) { this.runType = runType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public int getRelationCount() { return relationCount; }
    public void setRelationCount(int relationCount) { this.relationCount = relationCount; }
    public int getMetricCount() { return metricCount; }
    public void setMetricCount(int metricCount) { this.metricCount = metricCount; }
    public Long getTotalLinesRead() { return totalLinesRead; }
    public void setTotalLinesRead(Long totalLinesRead) { this.totalLinesRead = totalLinesRead; }
    public Long getTotalLinesWritten() { return totalLinesWritten; }
    public void setTotalLinesWritten(Long totalLinesWritten) { this.totalLinesWritten = totalLinesWritten; }
    public Long getTotalLinesInput() { return totalLinesInput; }
    public void setTotalLinesInput(Long totalLinesInput) { this.totalLinesInput = totalLinesInput; }
    public Long getTotalLinesUpdated() { return totalLinesUpdated; }
    public void setTotalLinesUpdated(Long totalLinesUpdated) { this.totalLinesUpdated = totalLinesUpdated; }
    public Long getTotalLinesOutput() { return totalLinesOutput; }
    public void setTotalLinesOutput(Long totalLinesOutput) { this.totalLinesOutput = totalLinesOutput; }
    public Long getTotalLinesRejected() { return totalLinesRejected; }
    public void setTotalLinesRejected(Long totalLinesRejected) { this.totalLinesRejected = totalLinesRejected; }
    public Long getTotalErrors() { return totalErrors; }
    public void setTotalErrors(Long totalErrors) { this.totalErrors = totalErrors; }
    public List<TraceAssetVo> getSourceAssets() { return sourceAssets; }
    public void setSourceAssets(List<TraceAssetVo> sourceAssets) { this.sourceAssets = sourceAssets; }
    public List<TraceAssetVo> getTargetAssets() { return targetAssets; }
    public void setTargetAssets(List<TraceAssetVo> targetAssets) { this.targetAssets = targetAssets; }
}
