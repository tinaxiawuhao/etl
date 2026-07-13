package com.nxin.framework.vo.lineage;

public class LineageRelationVo {
    private Long id;
    private Long sourceAssetId;
    private Long targetAssetId;
    private Long shellId;
    private Long rootShellId;
    private String sourceAssetName;
    private String targetAssetName;
    private String stepName;
    private String stepType;
    private String relationType;
    private String confidence;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSourceAssetId() { return sourceAssetId; }
    public void setSourceAssetId(Long sourceAssetId) { this.sourceAssetId = sourceAssetId; }
    public Long getTargetAssetId() { return targetAssetId; }
    public void setTargetAssetId(Long targetAssetId) { this.targetAssetId = targetAssetId; }
    public Long getShellId() { return shellId; }
    public void setShellId(Long shellId) { this.shellId = shellId; }
    public Long getRootShellId() { return rootShellId; }
    public void setRootShellId(Long rootShellId) { this.rootShellId = rootShellId; }
    public String getSourceAssetName() { return sourceAssetName; }
    public void setSourceAssetName(String sourceAssetName) { this.sourceAssetName = sourceAssetName; }
    public String getTargetAssetName() { return targetAssetName; }
    public void setTargetAssetName(String targetAssetName) { this.targetAssetName = targetAssetName; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getStepType() { return stepType; }
    public void setStepType(String stepType) { this.stepType = stepType; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }
}
