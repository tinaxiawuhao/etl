package com.nxin.framework.vo.task;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class EtlRunHistoryVo implements Serializable {
    private Long id;
    private Long projectId;
    private Long shellId;
    private Long shellPublishId;
    private String scheduleTaskId;
    private LocalDateTime quartzFireTime;
    private LocalDateTime dispatchTime;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
    private String status;
    private String workerId;
    private String instanceId;
    private Long runningProcessId;
    private String logChannelId;
    private String errorMessage;
}
