package com.nxin.framework.message;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class WorkerControlMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String COMMAND_STOP = "STOP";

    private String messageId;
    private String command;
    private String workerId;
    private Long etlRunId;
    private Long runningProcessId;
    private Long projectId;
    private Long shellId;
    private Long shellPublishId;
    private String instanceId;
    private String instanceName;
    private String category;
    private LocalDateTime publishTime;
}
