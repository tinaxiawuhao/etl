package com.nxin.framework.request;

import lombok.Data;

import java.io.Serializable;

@Data
public class TaskScheduleControlReq implements Serializable {
    public static final String ACTION_PAUSE = "PAUSE";
    public static final String ACTION_RESUME = "RESUME";
    public static final String ACTION_UNSCHEDULE = "UNSCHEDULE";

    private String action;
    private String group;
    private String id;
    private Long shellPublishId;
}
