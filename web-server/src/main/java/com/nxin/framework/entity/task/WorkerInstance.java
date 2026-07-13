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
@TableName("worker_instance")
public class WorkerInstance implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String STATUS_ONLINE = "ONLINE";
    public static final String STATUS_DRAINING = "DRAINING";
    public static final String STATUS_OFFLINE = "OFFLINE";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String workerId;
    private String host;
    private Integer port;
    private String status;
    private Integer runningCount;
    private Integer maxConcurrency;
    private LocalDateTime lastHeartbeatTime;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime;
    @Version
    private Integer version;
}
