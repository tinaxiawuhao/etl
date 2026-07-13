package com.nxin.framework.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class MetricsVo implements Serializable {
    private String type;
    private String name;
    private List<String> messages;
}
