package com.nxin.framework.entity.task;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.time.LocalDateTime;

@TableName("log_history")
@Schema(name = "log_history对象", description = "任务执行日志")
public class LogHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long etlRunId;

    private Long shellPublishId;

    private Long shellId;

    private Long projectId;

    private String logChannelId;

    private String content;

    private LocalDateTime createTime;

    private Integer version;

    public static String ETL_RUN_ID_COLUMN = "etl_run_id";

    public static String LOG_CHANNEL_ID_COLUMN = "log_channel_id";

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEtlRunId() {
        return etlRunId;
    }

    public void setEtlRunId(Long etlRunId) {
        this.etlRunId = etlRunId;
    }

    public Long getShellPublishId() {
        return shellPublishId;
    }

    public void setShellPublishId(Long shellPublishId) {
        this.shellPublishId = shellPublishId;
    }

    public Long getShellId() {
        return shellId;
    }

    public void setShellId(Long shellId) {
        this.shellId = shellId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getLogChannelId() {
        return logChannelId;
    }

    public void setLogChannelId(String logChannelId) {
        this.logChannelId = logChannelId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
