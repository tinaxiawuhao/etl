package com.nxin.framework.vo.trace;

public class TraceRunFieldMappingVo {
    private Long id;
    private Long lineageFieldMappingId;
    private Long lineageRunRelationId;
    private Long projectId;
    private Long shellId;
    private Long sourceAssetId;
    private String sourceField;
    private TraceAssetVo sourceAsset;
    private Long targetAssetId;
    private String targetField;
    private TraceAssetVo targetAsset;
    private String stepName;
    private String stepType;
    private String mappingType;
    private String mappingTypeLabel;
    private String expression;
    private String confidence;
    private String evidence;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getLineageFieldMappingId() { return lineageFieldMappingId; }
    public void setLineageFieldMappingId(Long lineageFieldMappingId) { this.lineageFieldMappingId = lineageFieldMappingId; }
    public Long getLineageRunRelationId() { return lineageRunRelationId; }
    public void setLineageRunRelationId(Long lineageRunRelationId) { this.lineageRunRelationId = lineageRunRelationId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShellId() { return shellId; }
    public void setShellId(Long shellId) { this.shellId = shellId; }
    public Long getSourceAssetId() { return sourceAssetId; }
    public void setSourceAssetId(Long sourceAssetId) { this.sourceAssetId = sourceAssetId; }
    public String getSourceField() { return sourceField; }
    public void setSourceField(String sourceField) { this.sourceField = sourceField; }
    public TraceAssetVo getSourceAsset() { return sourceAsset; }
    public void setSourceAsset(TraceAssetVo sourceAsset) { this.sourceAsset = sourceAsset; }
    public Long getTargetAssetId() { return targetAssetId; }
    public void setTargetAssetId(Long targetAssetId) { this.targetAssetId = targetAssetId; }
    public String getTargetField() { return targetField; }
    public void setTargetField(String targetField) { this.targetField = targetField; }
    public TraceAssetVo getTargetAsset() { return targetAsset; }
    public void setTargetAsset(TraceAssetVo targetAsset) { this.targetAsset = targetAsset; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getStepType() { return stepType; }
    public void setStepType(String stepType) { this.stepType = stepType; }
    public String getMappingType() { return mappingType; }
    public void setMappingType(String mappingType) { this.mappingType = mappingType; }
    public String getMappingTypeLabel() { return mappingTypeLabel; }
    public void setMappingTypeLabel(String mappingTypeLabel) { this.mappingTypeLabel = mappingTypeLabel; }
    public String getExpression() { return expression; }
    public void setExpression(String expression) { this.expression = expression; }
    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
}
