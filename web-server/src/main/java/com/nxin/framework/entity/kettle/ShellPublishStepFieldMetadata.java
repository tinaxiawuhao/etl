package com.nxin.framework.entity.kettle;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

@TableName("kettle_shell_publish_step_field_metadata")
public class ShellPublishStepFieldMetadata implements Serializable {

    public static final String DIRECTION_INPUT = "INPUT";
    public static final String DIRECTION_OUTPUT = "OUTPUT";
    public static final String RECORD_FIELD = "FIELD";
    public static final String RECORD_STEP_ERROR = "STEP_ERROR";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long projectId;
    private Long shellId;
    private Long shellPublishId;
    private String stepId;
    private String stepName;
    private String stepType;
    private String fieldDirection;
    private String fieldName;
    private String fieldType;
    private Long fieldLength;
    private Long fieldPrecision;
    private String fieldOrigin;
    private String fieldComment;
    private Integer fieldOrder;
    private String recordKind;
    private String errorMessage;
    private LocalDateTime createTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public Long getShellPublishId() {
        return shellPublishId;
    }

    public void setShellPublishId(Long shellPublishId) {
        this.shellPublishId = shellPublishId;
    }

    public String getStepId() {
        return stepId;
    }

    public void setStepId(String stepId) {
        this.stepId = stepId;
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

    public String getFieldDirection() {
        return fieldDirection;
    }

    public void setFieldDirection(String fieldDirection) {
        this.fieldDirection = fieldDirection;
    }

    public String getFieldName() {
        return fieldName;
    }

    public void setFieldName(String fieldName) {
        this.fieldName = fieldName;
    }

    public String getFieldType() {
        return fieldType;
    }

    public void setFieldType(String fieldType) {
        this.fieldType = fieldType;
    }

    public Long getFieldLength() {
        return fieldLength;
    }

    public void setFieldLength(Long fieldLength) {
        this.fieldLength = fieldLength;
    }

    public Long getFieldPrecision() {
        return fieldPrecision;
    }

    public void setFieldPrecision(Long fieldPrecision) {
        this.fieldPrecision = fieldPrecision;
    }

    public String getFieldOrigin() {
        return fieldOrigin;
    }

    public void setFieldOrigin(String fieldOrigin) {
        this.fieldOrigin = fieldOrigin;
    }

    public String getFieldComment() {
        return fieldComment;
    }

    public void setFieldComment(String fieldComment) {
        this.fieldComment = fieldComment;
    }

    public Integer getFieldOrder() {
        return fieldOrder;
    }

    public void setFieldOrder(Integer fieldOrder) {
        this.fieldOrder = fieldOrder;
    }

    public String getRecordKind() {
        return recordKind;
    }

    public void setRecordKind(String recordKind) {
        this.recordKind = recordKind;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
