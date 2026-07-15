package com.nxin.framework.vo.kettle;

public class StepFieldMetadataVo {

    private String fieldName;
    private String fieldType;
    private Long fieldLength;
    private Long fieldPrecision;
    private String fieldOrigin;
    private String fieldComment;
    private Integer fieldOrder;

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
}
