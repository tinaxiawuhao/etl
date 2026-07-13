package com.nxin.framework.vo.trace;

import java.io.Serializable;

public class TraceRunRelationVo implements Serializable {
    private Long id;
    private Long lineageRelationId;
    private Long sourceAssetId;
    private Long targetAssetId;
    private TraceAssetVo sourceAsset;
    private TraceAssetVo targetAsset;
    private String stepName;
    private String stepType;
    private String relationType;
    private String confidence;
    private String evidence;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getLineageRelationId() { return lineageRelationId; }
    public void setLineageRelationId(Long lineageRelationId) { this.lineageRelationId = lineageRelationId; }
    public Long getSourceAssetId() { return sourceAssetId; }
    public void setSourceAssetId(Long sourceAssetId) { this.sourceAssetId = sourceAssetId; }
    public Long getTargetAssetId() { return targetAssetId; }
    public void setTargetAssetId(Long targetAssetId) { this.targetAssetId = targetAssetId; }
    public TraceAssetVo getSourceAsset() { return sourceAsset; }
    public void setSourceAsset(TraceAssetVo sourceAsset) { this.sourceAsset = sourceAsset; }
    public TraceAssetVo getTargetAsset() { return targetAsset; }
    public void setTargetAsset(TraceAssetVo targetAsset) { this.targetAsset = targetAsset; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getStepType() { return stepType; }
    public void setStepType(String stepType) { this.stepType = stepType; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
}
