package com.nxin.framework.service.task;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.task.LogHistory;
import com.nxin.framework.mapper.task.LogHistoryMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class LogHistoryService extends ServiceImpl<LogHistoryMapper, LogHistory> {

    public void save(Long shellPublishId, Long shellId, Long projectId, String logChannelId, String content) {
        LogHistory logHistory = new LogHistory();
        logHistory.setShellPublishId(shellPublishId);
        logHistory.setShellId(shellId);
        logHistory.setProjectId(projectId);
        logHistory.setLogChannelId(logChannelId);
        logHistory.setContent(content);
        logHistory.setCreateTime(LocalDateTime.now());
        logHistory.setVersion(1);
        save(logHistory);
    }
}
