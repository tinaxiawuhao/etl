package com.nxin.framework.entity.task;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("etl_run")
public class EtlRun implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String STATUS_CREATED = "CREATED";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_DISPATCHING = "DISPATCHING";
    public static final String STATUS_DISPATCHED = "DISPATCHED";
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_SKIPPED_RUNNING = "SKIPPED_RUNNING";
    public static final String STATUS_TIMEOUT = "TIMEOUT";
    public static final String STATUS_SHUTDOWN = "SHUTDOWN";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String RUN_TYPE_SCHEDULED = "SCHEDULED";
    public static final String RUN_TYPE_MANUAL = "MANUAL";
    public static final String RUN_TYPE_STREAMING = "STREAMING";
    public static final String RUN_TYPE_DESIGN = "DESIGN";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long projectId;
    private Long shellId;
    private Long shellPublishId;
    private String scheduleTaskId;
    private LocalDateTime quartzFireTime;
    private LocalDateTime dispatchTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;
    private String runType;
    private String workerId;
    private String instanceId;
    private Long runningProcessId;
    private String logChannelId;
    private Integer retryCount;
    private LocalDateTime heartbeatTime;
    private String errorMessage;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
    @Version
    private Integer version;
}
