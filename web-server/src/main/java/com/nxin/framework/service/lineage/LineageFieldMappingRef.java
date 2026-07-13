package com.nxin.framework.service.lineage;

public class LineageFieldMappingRef {
    private Long projectId;
    private Long shellId;
    private Long rootShellId;
    private String sourceAssetKey;
    private String sourceField;
    private String targetAssetKey;
    private String targetField;
    private String stepName;
    private String stepType;
    private String mappingType = "DIRECT";
    private String expression;
    private String confidence = LineageConfidence.HIGH.name();
    private String evidence;

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Long getShellId() {
        return shellId;
    }

    public void setShellId(Long shellId) {
        this.shellId = shellId;
    }

    public Long getRootShellId() {
        return rootShellId;
    }

    public void setRootShellId(Long rootShellId) {
        this.rootShellId = rootShellId;
    }

    public String getSourceAssetKey() {
        return sourceAssetKey;
    }

    public void setSourceAssetKey(String sourceAssetKey) {
        this.sourceAssetKey = sourceAssetKey;
    }

    public String getSourceField() {
        return sourceField;
    }

    public void setSourceField(String sourceField) {
        this.sourceField = sourceField;
    }

    public String getTargetAssetKey() {
        return targetAssetKey;
    }

    public void setTargetAssetKey(String targetAssetKey) {
        this.targetAssetKey = targetAssetKey;
    }

    public String getTargetField() {
        return targetField;
    }

    public void setTargetField(String targetField) {
        this.targetField = targetField;
    }

    public String getStepName() {
        return stepName;
    }

    public void setStepName(String stepName) {
        this.stepName = stepName;
    }

    public String getStepType() {
        return stepType;
    }

    public void setStepType(String stepType) {
        this.stepType = stepType;
    }

    public String getMappingType() {
        return mappingType;
    }

    public void setMappingType(String mappingType) {
        this.mappingType = mappingType;
    }

    public String getExpression() {
        return expression;
    }

    public void setExpression(String expression) {
        this.expression = expression;
    }

    public String getConfidence() {
        return confidence;
    }

    public void setConfidence(String confidence) {
        this.confidence = confidence;
    }

    public String getEvidence() {
        return evidence;
    }

    public void setEvidence(String evidence) {
        this.evidence = evidence;
    }
}
