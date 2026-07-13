package com.nxin.framework.service.task;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.mapper.task.EtlRunMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Service
public class EtlRunService {
    private final EtlRunMapper etlRunMapper;

    public EtlRunService(EtlRunMapper etlRunMapper) {
        this.etlRunMapper = etlRunMapper;
    }

    public EtlRun getById(Long id) {
        return id == null ? null : etlRunMapper.selectById(id);
    }

    public EtlRun createDispatching(Long projectId,
                                    Long shellId,
                                    Long shellPublishId,
                                    String scheduleTaskId,
                                    LocalDateTime fireTime) {
        return createDispatching(
                projectId,
                shellId,
                shellPublishId,
                scheduleTaskId,
                fireTime,
                EtlRun.RUN_TYPE_SCHEDULED);
    }

    public EtlRun createDispatching(Long projectId,
                                    Long shellId,
                                    Long shellPublishId,
                                    String scheduleTaskId,
                                    LocalDateTime fireTime,
                                    String runType) {
        return createRun(projectId, shellId, shellPublishId, scheduleTaskId, fireTime, runType, EtlRun.STATUS_DISPATCHING);
    }

    public EtlRun createPending(Long projectId,
                                Long shellId,
                                Long shellPublishId,
                                String scheduleTaskId,
                                LocalDateTime fireTime) {
        return createPending(projectId, shellId, shellPublishId, scheduleTaskId, fireTime, EtlRun.RUN_TYPE_SCHEDULED);
    }

    public EtlRun createPending(Long projectId,
                                Long shellId,
                                Long shellPublishId,
                                String scheduleTaskId,
                                LocalDateTime fireTime,
                                String runType) {
        return createRun(projectId, shellId, shellPublishId, scheduleTaskId, fireTime, runType, EtlRun.STATUS_PENDING);
    }

    private EtlRun createRun(Long projectId,
                             Long shellId,
                             Long shellPublishId,
                             String scheduleTaskId,
                             LocalDateTime fireTime,
                             String runType,
                             String status) {
        EtlRun run = new EtlRun();
        run.setProjectId(projectId);
        run.setShellId(shellId);
        run.setShellPublishId(shellPublishId);
        run.setScheduleTaskId(scheduleTaskId);
        run.setQuartzFireTime(fireTime);
        run.setStatus(status);
        run.setRunType(runType);
        run.setRetryCount(0);
        run.setVersion(1);
        etlRunMapper.insert(run);
        return run;
    }

    public boolean markDispatched(Long etlRunId, LocalDateTime dispatchTime) {
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_DISPATCHED);
        update.setDispatchTime(dispatchTime == null ? LocalDateTime.now() : dispatchTime);
        return guardedUpdate(etlRunId, update, List.of(EtlRun.STATUS_DISPATCHING, EtlRun.STATUS_PENDING));
    }

    public boolean hasUnfinishedRun(Long shellId, Long excludeEtlRunId) {
        if (shellId == null) {
            return false;
        }
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EtlRun::getShellId, shellId);
        if (excludeEtlRunId != null) {
            wrapper.ne(EtlRun::getId, excludeEtlRunId);
            wrapper.lt(EtlRun::getId, excludeEtlRunId);
        }
        wrapper.in(EtlRun::getStatus, unfinishedStatuses());
        wrapper.last("LIMIT 1");
        return etlRunMapper.selectCount(wrapper) > 0;
    }

    public boolean markSkippedRunning(Long etlRunId, String errorMessage) {
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_SKIPPED_RUNNING);
        update.setErrorMessage(errorMessage);
        update.setEndTime(LocalDateTime.now());
        return guardedUpdate(etlRunId, update, List.of(EtlRun.STATUS_DISPATCHING, EtlRun.STATUS_PENDING));
    }

    public boolean markRunning(Long etlRunId,
                               String workerId,
                               String instanceId,
                               Long runningProcessId,
                               String logChannelId) {
        LocalDateTime now = LocalDateTime.now();
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_RUNNING);
        update.setWorkerId(workerId);
        update.setInstanceId(instanceId);
        update.setRunningProcessId(runningProcessId);
        update.setLogChannelId(logChannelId);
        update.setStartTime(now);
        update.setHeartbeatTime(now);
        return guardedUpdate(etlRunId, update, List.of(EtlRun.STATUS_DISPATCHED, EtlRun.STATUS_PENDING));
    }

    public boolean heartbeat(Long etlRunId, String workerId, String instanceId) {
        EtlRun update = new EtlRun();
        update.setWorkerId(workerId);
        update.setInstanceId(instanceId);
        update.setHeartbeatTime(LocalDateTime.now());
        return guardedUpdate(etlRunId, update, List.of(EtlRun.STATUS_RUNNING));
    }

    public boolean markSuccess(Long etlRunId, String logChannelId) {
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_SUCCESS);
        update.setLogChannelId(logChannelId);
        update.setEndTime(LocalDateTime.now());
        return guardedUpdate(etlRunId, update, List.of(EtlRun.STATUS_RUNNING));
    }

    public boolean markFailed(Long etlRunId, String logChannelId, String errorMessage) {
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_FAILED);
        update.setLogChannelId(logChannelId);
        update.setErrorMessage(errorMessage);
        update.setEndTime(LocalDateTime.now());
        return guardedUpdate(etlRunId, update, List.of(
                EtlRun.STATUS_DISPATCHING,
                EtlRun.STATUS_DISPATCHED,
                EtlRun.STATUS_PENDING,
                EtlRun.STATUS_RUNNING));
    }

    public IPage<EtlRun> allByShellPublish(Long shellPublishId, LocalDate begin, LocalDate end, int pageNo, int pageSize) {
        return allByShellPublish(shellPublishId, begin, end, pageNo, pageSize, null);
    }

    public IPage<EtlRun> allByShellPublish(Long shellPublishId, LocalDate begin, LocalDate end, int pageNo, int pageSize, String runType) {
        IPage<EtlRun> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EtlRun::getShellPublishId, shellPublishId);
        if (runType != null && !runType.isBlank()) {
            wrapper.eq(EtlRun::getRunType, runType);
        }
        if (begin != null) {
            wrapper.ge(EtlRun::getQuartzFireTime, begin.atStartOfDay());
        }
        if (end != null) {
            wrapper.lt(EtlRun::getQuartzFireTime, end.plusDays(1).atStartOfDay());
        }
        wrapper.orderByDesc(EtlRun::getQuartzFireTime);
        return etlRunMapper.selectPage(page, wrapper);
    }

    public EtlRun runningByProcessId(Long runningProcessId) {
        if (runningProcessId == null) {
            return null;
        }
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EtlRun::getRunningProcessId, runningProcessId);
        wrapper.eq(EtlRun::getStatus, EtlRun.STATUS_RUNNING);
        wrapper.last("LIMIT 1");
        return etlRunMapper.selectOne(wrapper);
    }

    public List<EtlRun> latestByShellPublishIds(Set<Long> shellPublishIds) {
        if (shellPublishIds == null || shellPublishIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(EtlRun::getShellPublishId, shellPublishIds);
        wrapper.orderByDesc(EtlRun::getQuartzFireTime);
        wrapper.orderByDesc(EtlRun::getId);
        return etlRunMapper.selectList(wrapper);
    }

    public boolean markCancelled(Long etlRunId, String errorMessage) {
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_CANCELLED);
        update.setErrorMessage(errorMessage);
        update.setEndTime(LocalDateTime.now());
        return guardedUpdate(etlRunId, update, List.of(
                EtlRun.STATUS_DISPATCHING,
                EtlRun.STATUS_DISPATCHED,
                EtlRun.STATUS_PENDING,
                EtlRun.STATUS_RUNNING));
    }

    public boolean heartbeatTimedOut(EtlRun etlRun, LocalDateTime heartbeatBefore) {
        if (etlRun == null || heartbeatBefore == null || !EtlRun.STATUS_RUNNING.equals(etlRun.getStatus())) {
            return false;
        }
        return etlRun.getHeartbeatTime() == null || etlRun.getHeartbeatTime().isBefore(heartbeatBefore);
    }

    public boolean markTimeout(Long etlRunId, String errorMessage) {
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_TIMEOUT);
        update.setErrorMessage(errorMessage);
        update.setEndTime(LocalDateTime.now());
        return guardedUpdate(etlRunId, update, List.of(EtlRun.STATUS_RUNNING));
    }

    public List<Long> staleRunningProcessIds(LocalDateTime heartbeatBefore) {
        if (heartbeatBefore == null) {
            return List.of();
        }
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EtlRun::getStatus, EtlRun.STATUS_RUNNING);
        wrapper.isNotNull(EtlRun::getRunningProcessId);
        wrapper.and(item -> item.lt(EtlRun::getHeartbeatTime, heartbeatBefore)
                .or()
                .isNull(EtlRun::getHeartbeatTime));
        return etlRunMapper.selectList(wrapper).stream()
                .map(EtlRun::getRunningProcessId)
                .filter(id -> id != null)
                .toList();
    }

    public int markTimeoutStaleRunning(LocalDateTime heartbeatBefore, String errorMessage) {
        if (heartbeatBefore == null) {
            return 0;
        }
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_TIMEOUT);
        update.setErrorMessage(errorMessage);
        update.setEndTime(LocalDateTime.now());
        LambdaUpdateWrapper<EtlRun> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EtlRun::getStatus, EtlRun.STATUS_RUNNING);
        wrapper.and(item -> item.lt(EtlRun::getHeartbeatTime, heartbeatBefore)
                .or()
                .isNull(EtlRun::getHeartbeatTime));
        return etlRunMapper.update(update, wrapper);
    }

    public List<Long> runningProcessIdsByWorkers(Collection<String> workerIds) {
        if (workerIds == null || workerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EtlRun::getStatus, EtlRun.STATUS_RUNNING);
        wrapper.in(EtlRun::getWorkerId, workerIds);
        wrapper.isNotNull(EtlRun::getRunningProcessId);
        return etlRunMapper.selectList(wrapper).stream()
                .map(EtlRun::getRunningProcessId)
                .filter(id -> id != null)
                .toList();
    }

    public int markTimeoutRunningByWorkers(Collection<String> workerIds, String errorMessage) {
        if (workerIds == null || workerIds.isEmpty()) {
            return 0;
        }
        EtlRun update = new EtlRun();
        update.setStatus(EtlRun.STATUS_TIMEOUT);
        update.setErrorMessage(errorMessage);
        update.setEndTime(LocalDateTime.now());
        LambdaUpdateWrapper<EtlRun> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EtlRun::getStatus, EtlRun.STATUS_RUNNING);
        wrapper.in(EtlRun::getWorkerId, workerIds);
        return etlRunMapper.update(update, wrapper);
    }

    public List<EtlRun> pendingBefore(LocalDateTime createTimeBefore, int limit) {
        if (createTimeBefore == null || limit <= 0) {
            return List.of();
        }
        LambdaQueryWrapper<EtlRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EtlRun::getStatus, EtlRun.STATUS_PENDING);
        wrapper.lt(EtlRun::getCreateTime, createTimeBefore);
        wrapper.orderByAsc(EtlRun::getCreateTime);
        wrapper.last("LIMIT " + limit);
        return etlRunMapper.selectList(wrapper);
    }

    private boolean guardedUpdate(Long etlRunId, EtlRun update, List<String> expectedStatuses) {
        if (etlRunId == null || expectedStatuses == null || expectedStatuses.isEmpty()) {
            return false;
        }
        LambdaUpdateWrapper<EtlRun> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EtlRun::getId, etlRunId);
        wrapper.in(EtlRun::getStatus, expectedStatuses);
        return etlRunMapper.update(update, wrapper) > 0;
    }

    private List<String> unfinishedStatuses() {
        return List.of(
                EtlRun.STATUS_DISPATCHING,
                EtlRun.STATUS_PENDING,
                EtlRun.STATUS_DISPATCHED,
                EtlRun.STATUS_RUNNING);
    }
}
