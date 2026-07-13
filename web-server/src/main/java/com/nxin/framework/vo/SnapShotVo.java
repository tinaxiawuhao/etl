package com.nxin.framework.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class SnapShotVo implements Serializable {
    private int id;
    private String name;
    private List<PerformanceVo> performanceVos;
}
