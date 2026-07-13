package com.nxin.framework.service.lineage;

public class LineageRelationRef {
    private String sourceAssetKey;
    private String targetAssetKey;
    private Long shellId;
    private Long rootShellId;
    private Long projectId;
    private String stepName;
    private String stepType;
    private String relationType = LineageRelationType.DIRECT.name();
    private String confidence = LineageConfidence.HIGH.name();
    private String evidence;

    public String getSourceAssetKey() { return sourceAssetKey; }
    public void setSourceAssetKey(String sourceAssetKey) { this.sourceAssetKey = sourceAssetKey; }
    public String getTargetAssetKey() { return targetAssetKey; }
    public void setTargetAssetKey(String targetAssetKey) { this.targetAssetKey = targetAssetKey; }
    public Long getShellId() { return shellId; }
    public void setShellId(Long shellId) { this.shellId = shellId; }
    public Long getRootShellId() { return rootShellId; }
    public void setRootShellId(Long rootShellId) { this.rootShellId = rootShellId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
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
