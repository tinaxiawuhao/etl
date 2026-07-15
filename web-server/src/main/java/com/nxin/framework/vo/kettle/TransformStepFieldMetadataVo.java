package com.nxin.framework.vo.kettle;

import java.util.ArrayList;
import java.util.List;

public class TransformStepFieldMetadataVo {

    private Long shellId;
    private Long shellPublishId;
    private String shellName;
    private List<StepFieldMetadataGroupVo> steps = new ArrayList<>();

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

    public String getShellName() {
        return shellName;
    }

    public void setShellName(String shellName) {
        this.shellName = shellName;
    }

    public List<StepFieldMetadataGroupVo> getSteps() {
        return steps;
    }

    public void setSteps(List<StepFieldMetadataGroupVo> steps) {
        this.steps = steps;
    }
}
