package com.nxin.framework.vo.kettle;

import java.util.ArrayList;
import java.util.List;

public class StepFieldMetadataGroupVo {

    private String stepId;
    private String stepName;
    private String stepType;
    private List<StepFieldMetadataVo> inputFields = new ArrayList<>();
    private List<StepFieldMetadataVo> outputFields = new ArrayList<>();
    private String errorMessage;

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

    public List<StepFieldMetadataVo> getInputFields() {
        return inputFields;
    }

    public void setInputFields(List<StepFieldMetadataVo> inputFields) {
        this.inputFields = inputFields;
    }

    public List<StepFieldMetadataVo> getOutputFields() {
        return outputFields;
    }

    public void setOutputFields(List<StepFieldMetadataVo> outputFields) {
        this.outputFields = outputFields;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
