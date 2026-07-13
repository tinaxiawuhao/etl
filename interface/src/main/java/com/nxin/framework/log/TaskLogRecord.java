package com.nxin.framework.log;

import java.io.Serializable;
import java.time.LocalDateTime;

public class TaskLogRecord implements Serializable {
    private Long id;
    private Long etlRunId;
    private Long shellPublishId;
    private Long shellId;
    private Long projectId;
    private String logChannelId;
    private String content;
    private LocalDateTime createTime;
    private Integer version;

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
