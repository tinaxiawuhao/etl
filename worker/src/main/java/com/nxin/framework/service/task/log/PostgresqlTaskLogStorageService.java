package com.nxin.framework.service.task.log;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.nxin.framework.entity.task.LogHistory;
import com.nxin.framework.log.TaskLogRecord;
import com.nxin.framework.log.TaskLogStorageService;
import com.nxin.framework.log.TaskLogStorageType;
import com.nxin.framework.service.task.LogHistoryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@ConditionalOnProperty(prefix = "etl.log", name = "storage", havingValue = TaskLogStorageType.POSTGRESQL, matchIfMissing = true)
public class PostgresqlTaskLogStorageService implements TaskLogStorageService {

    private final LogHistoryService logHistoryService;

    public PostgresqlTaskLogStorageService(LogHistoryService logHistoryService) {
        this.logHistoryService = logHistoryService;
    }

    @Override
    public void save(TaskLogRecord record) {
        LogHistory logHistory = new LogHistory();
        logHistory.setEtlRunId(record.getEtlRunId());
        logHistory.setShellPublishId(record.getShellPublishId());
        logHistory.setShellId(record.getShellId());
        logHistory.setProjectId(record.getProjectId());
        logHistory.setLogChannelId(record.getLogChannelId());
        logHistory.setContent(record.getContent());
        logHistory.setCreateTime(record.getCreateTime() == null ? LocalDateTime.now() : record.getCreateTime());
        logHistory.setVersion(record.getVersion() == null ? 1 : record.getVersion());
        logHistoryService.save(logHistory);
    }

    @Override
    public Optional<TaskLogRecord> findByEtlRunId(Long etlRunId) {
        QueryWrapper<LogHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(LogHistory.ETL_RUN_ID_COLUMN, etlRunId);
        return Optional.ofNullable(logHistoryService.getBaseMapper().selectOne(queryWrapper))
                .map(this::toRecord);
    }

    private TaskLogRecord toRecord(LogHistory logHistory) {
        TaskLogRecord record = new TaskLogRecord();
        record.setId(logHistory.getId());
        record.setEtlRunId(logHistory.getEtlRunId());
        record.setShellPublishId(logHistory.getShellPublishId());
        record.setShellId(logHistory.getShellId());
        record.setProjectId(logHistory.getProjectId());
        record.setLogChannelId(logHistory.getLogChannelId());
        record.setContent(logHistory.getContent());
        record.setCreateTime(logHistory.getCreateTime());
        record.setVersion(logHistory.getVersion());
        return record;
    }
}
