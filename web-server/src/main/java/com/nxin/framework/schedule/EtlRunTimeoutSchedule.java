package com.nxin.framework.schedule;

import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.service.task.WorkerInstanceService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Component
public class EtlRunTimeoutSchedule {
    private final EtlRunService etlRunService;
    private final RunningProcessService runningProcessService;
    private final WorkerControlQueue workerControlQueue;
    private final WorkerInstanceService workerInstanceService;
    private final long timeoutMinutes;
    private final long workerHeartbeatStaleSeconds;

    public EtlRunTimeoutSchedule(EtlRunService etlRunService,
                                 RunningProcessService runningProcessService,
                                 WorkerControlQueue workerControlQueue,
                                 WorkerInstanceService workerInstanceService,
                                 @Value("${etl.run.heartbeat-timeout-minutes:5}") long timeoutMinutes,
                                 @Value("${etl.dispatch.worker-heartbeat-stale-seconds:90}") long workerHeartbeatStaleSeconds) {
        this.etlRunService = etlRunService;
        this.runningProcessService = runningProcessService;
        this.workerControlQueue = workerControlQueue;
        this.workerInstanceService = workerInstanceService;
        this.timeoutMinutes = timeoutMinutes;
        this.workerHeartbeatStaleSeconds = Math.max(1L, workerHeartbeatStaleSeconds);
    }

    @Scheduled(cron = "${etl.run.timeout-scan-cron:0 */1 * * * ?}")
    public void scanTimeouts() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime runHeartbeatBefore = now.minusMinutes(timeoutMinutes);
        LocalDateTime workerHeartbeatBefore = now.minusSeconds(workerHeartbeatStaleSeconds);
        Set<Long> staleRunningProcessIds = new LinkedHashSet<>();

        List<String> staleWorkerIds = workerInstanceService.staleWorkerIds(workerHeartbeatBefore);
        staleRunningProcessIds.addAll(etlRunService.runningProcessIdsByWorkers(staleWorkerIds));
        etlRunService.markTimeoutRunningByWorkers(
                staleWorkerIds,
                "Worker instance heartbeat timed out");
        workerInstanceService.markStaleWorkersOffline(staleWorkerIds, workerHeartbeatBefore);

        List<Long> staleRunProcessIds = etlRunService.staleRunningProcessIds(runHeartbeatBefore);
        staleRunningProcessIds.addAll(staleRunProcessIds);
        List<WorkerControlMessage> stopCommands = staleRunProcessIds.stream()
                .map(this::stopCommand)
                .filter(Objects::nonNull)
                .toList();
        etlRunService.markTimeoutStaleRunning(
                runHeartbeatBefore,
                "ETL run heartbeat timed out");
        stopCommands.forEach(workerControlQueue::publish);
        if (!staleRunningProcessIds.isEmpty()) {
            runningProcessService.delete(List.copyOf(staleRunningProcessIds));
        }
    }

    private WorkerControlMessage stopCommand(Long runningProcessId) {
        RunningProcess runningProcess = runningProcessService.getById(runningProcessId);
        EtlRun etlRun = etlRunService.runningByProcessId(runningProcessId);
        if (etlRun == null || !workerInstanceService.hasAliveWorker(
                etlRun.getWorkerId(),
                LocalDateTime.now().minusSeconds(workerHeartbeatStaleSeconds))) {
            return null;
        }
        return stopCommand(runningProcess, etlRun);
    }

    private WorkerControlMessage stopCommand(RunningProcess runningProcess, EtlRun etlRun) {
        if (runningProcess == null || etlRun == null || !StringUtils.hasLength(etlRun.getWorkerId())) {
            return null;
        }
        WorkerControlMessage message = new WorkerControlMessage();
        message.setCommand(WorkerControlMessage.COMMAND_STOP);
        message.setWorkerId(etlRun.getWorkerId());
        message.setEtlRunId(etlRun.getId());
        message.setRunningProcessId(runningProcess.getId());
        message.setProjectId(runningProcess.getProjectId());
        message.setShellId(runningProcess.getShellId());
        message.setShellPublishId(runningProcess.getShellPublishId());
        message.setInstanceId(runningProcess.getInstanceId());
        message.setInstanceName(runningProcess.getInstanceName());
        message.setCategory(runningProcess.getCategory());
        message.setPublishTime(LocalDateTime.now());
        return message;
    }
}
