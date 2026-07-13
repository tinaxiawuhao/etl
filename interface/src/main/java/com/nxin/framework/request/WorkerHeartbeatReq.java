package com.nxin.framework.request;

import lombok.Data;

import java.io.Serializable;

@Data
public class WorkerHeartbeatReq implements Serializable {
    private Long etlRunId;
    private String workerId;
    private String instanceId;
}
