package com.nxin.framework.service.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nxin.framework.entity.task.WorkerInstance;
import com.nxin.framework.mapper.task.WorkerInstanceMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Service
public class WorkerInstanceService {
    private final WorkerInstanceMapper workerInstanceMapper;

    public WorkerInstanceService(WorkerInstanceMapper workerInstanceMapper) {
        this.workerInstanceMapper = workerInstanceMapper;
    }

    public List<WorkerInstance> aliveWorkers(LocalDateTime heartbeatAfter) {
        LambdaQueryWrapper<WorkerInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WorkerInstance::getStatus, List.of(WorkerInstance.STATUS_ONLINE, WorkerInstance.STATUS_DRAINING));
        if (heartbeatAfter != null) {
            wrapper.ge(WorkerInstance::getLastHeartbeatTime, heartbeatAfter);
        }
        wrapper.orderByAsc(WorkerInstance::getRunningCount);
        wrapper.orderByAsc(WorkerInstance::getWorkerId);
        return workerInstanceMapper.selectList(wrapper);
    }

    public List<WorkerInstance> listWorkers() {
        LambdaQueryWrapper<WorkerInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(WorkerInstance::getStatus);
        wrapper.orderByAsc(WorkerInstance::getWorkerId);
        return workerInstanceMapper.selectList(wrapper);
    }

    public boolean hasDispatchableWorker(LocalDateTime heartbeatAfter) {
        LambdaQueryWrapper<WorkerInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WorkerInstance::getStatus, WorkerInstance.STATUS_ONLINE);
        if (heartbeatAfter != null) {
            wrapper.ge(WorkerInstance::getLastHeartbeatTime, heartbeatAfter);
        }
        wrapper.apply("running_count < max_concurrency");
        wrapper.last("LIMIT 1");
        return workerInstanceMapper.selectCount(wrapper) > 0;
    }

    public boolean hasAliveWorker(String workerId, LocalDateTime heartbeatAfter) {
        if (workerId == null || workerId.isBlank()) {
            return false;
        }
        LambdaQueryWrapper<WorkerInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WorkerInstance::getWorkerId, workerId);
        wrapper.in(WorkerInstance::getStatus, List.of(WorkerInstance.STATUS_ONLINE, WorkerInstance.STATUS_DRAINING));
        if (heartbeatAfter != null) {
            wrapper.ge(WorkerInstance::getLastHeartbeatTime, heartbeatAfter);
        }
        wrapper.last("LIMIT 1");
        return workerInstanceMapper.selectCount(wrapper) > 0;
    }

    public List<String> staleWorkerIds(LocalDateTime heartbeatBefore) {
        LambdaQueryWrapper<WorkerInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WorkerInstance::getStatus, List.of(WorkerInstance.STATUS_ONLINE, WorkerInstance.STATUS_DRAINING));
        if (heartbeatBefore != null) {
            wrapper.and(item -> item.lt(WorkerInstance::getLastHeartbeatTime, heartbeatBefore)
                    .or()
                    .isNull(WorkerInstance::getLastHeartbeatTime));
        }
        return workerInstanceMapper.selectList(wrapper).stream()
                .map(WorkerInstance::getWorkerId)
                .filter(workerId -> workerId != null && !workerId.isBlank())
                .toList();
    }

    public void markStaleWorkersOffline(Collection<String> workerIds, LocalDateTime heartbeatBefore) {
        if (workerIds == null || workerIds.isEmpty()) {
            return;
        }
        WorkerInstance worker = new WorkerInstance();
        worker.setStatus(WorkerInstance.STATUS_OFFLINE);
        LambdaUpdateWrapper<WorkerInstance> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(WorkerInstance::getWorkerId, workerIds);
        if (heartbeatBefore != null) {
            wrapper.and(item -> item.lt(WorkerInstance::getLastHeartbeatTime, heartbeatBefore)
                    .or()
                    .isNull(WorkerInstance::getLastHeartbeatTime));
        }
        workerInstanceMapper.update(worker, wrapper);
    }
}
