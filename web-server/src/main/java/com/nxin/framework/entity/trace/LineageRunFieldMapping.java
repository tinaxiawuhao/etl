package com.nxin.framework.entity.trace;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

@TableName("lineage_run_field_mapping")
public class LineageRunFieldMapping implements Serializable {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long lineageRunId;
    private Long lineageFieldMappingId;
    private Long lineageRunRelationId;
    private Long projectId;
    private Long shellId;
    private Long rootShellId;
    private Long sourceAssetId;
    private String sourceField;
    private Long targetAssetId;
    private String targetField;
    private String stepName;
    private String stepType;
    private String mappingType;
    private String expression;
    private String confidence;
    private String evidence;
    private String statusFlag;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT)
    private String creator;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String modifier;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
    @Version
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getLineageRunId() { return lineageRunId; }
    public void setLineageRunId(Long lineageRunId) { this.lineageRunId = lineageRunId; }
    public Long getLineageFieldMappingId() { return lineageFieldMappingId; }
    public void setLineageFieldMappingId(Long lineageFieldMappingId) { this.lineageFieldMappingId = lineageFieldMappingId; }
    public Long getLineageRunRelationId() { return lineageRunRelationId; }
    public void setLineageRunRelationId(Long lineageRunRelationId) { this.lineageRunRelationId = lineageRunRelationId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getShellId() { return shellId; }
    public void setShellId(Long shellId) { this.shellId = shellId; }
    public Long getRootShellId() { return rootShellId; }
    public void setRootShellId(Long rootShellId) { this.rootShellId = rootShellId; }
    public Long getSourceAssetId() { return sourceAssetId; }
    public void setSourceAssetId(Long sourceAssetId) { this.sourceAssetId = sourceAssetId; }
    public String getSourceField() { return sourceField; }
    public void setSourceField(String sourceField) { this.sourceField = sourceField; }
    public Long getTargetAssetId() { return targetAssetId; }
    public void setTargetAssetId(Long targetAssetId) { this.targetAssetId = targetAssetId; }
    public String getTargetField() { return targetField; }
    public void setTargetField(String targetField) { this.targetField = targetField; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getStepType() { return stepType; }
    public void setStepType(String stepType) { this.stepType = stepType; }
    public String getMappingType() { return mappingType; }
    public void setMappingType(String mappingType) { this.mappingType = mappingType; }
    public String getExpression() { return expression; }
    public void setExpression(String expression) { this.expression = expression; }
    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
    public String getStatusFlag() { return statusFlag; }
    public void setStatusFlag(String statusFlag) { this.statusFlag = statusFlag; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getCreator() { return creator; }
    public void setCreator(String creator) { this.creator = creator; }
    public String getModifier() { return modifier; }
    public void setModifier(String modifier) { this.modifier = modifier; }
    public LocalDateTime getModifyTime() { return modifyTime; }
    public void setModifyTime(LocalDateTime modifyTime) { this.modifyTime = modifyTime; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
