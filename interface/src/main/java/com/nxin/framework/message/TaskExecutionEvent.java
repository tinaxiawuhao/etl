package com.nxin.framework.message;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class TaskExecutionEvent implements Serializable {
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    private String messageId;
    private Long etlRunId;
    private Long shellPublishId;
    private Long shellId;
    private Long projectId;
    private String status;
    private String name;
    private String logChannelId;
    private String instanceId;
    private String message;
    private List<Map<String, Object>> steps;
    private LocalDateTime publishTime;
}
