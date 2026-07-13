package com.nxin.framework.schedule;

import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.message.EtlRunDispatchMessage;
import com.nxin.framework.message.EtlRunDispatchQueue;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.service.task.WorkerInstanceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class EtlRunPendingDispatchCompensationSchedule {
    private final EtlRunService etlRunService;
    private final EtlRunDispatchQueue dispatchQueue;
    private final WorkerInstanceService workerInstanceService;
    private final ShellPublishService shellPublishService;
    private final int staleSeconds;
    private final int workerHeartbeatStaleSeconds;
    private final int limit;

    public EtlRunPendingDispatchCompensationSchedule(
            EtlRunService etlRunService,
            EtlRunDispatchQueue dispatchQueue,
            WorkerInstanceService workerInstanceService,
            ShellPublishService shellPublishService,
            @Value("${etl.dispatch.pending-compensation.stale-seconds:30}") int staleSeconds,
            @Value("${etl.dispatch.worker-heartbeat-stale-seconds:90}") int workerHeartbeatStaleSeconds,
            @Value("${etl.dispatch.pending-compensation.limit:100}") int limit) {
        this.etlRunService = etlRunService;
        this.dispatchQueue = dispatchQueue;
        this.workerInstanceService = workerInstanceService;
        this.shellPublishService = shellPublishService;
        this.staleSeconds = staleSeconds;
        this.workerHeartbeatStaleSeconds = Math.max(1, workerHeartbeatStaleSeconds);
        this.limit = limit;
    }

    @Scheduled(cron = "${etl.dispatch.pending-compensation.cron:0/30 * * * * ?}")
    public void compensate() {
        try {
            LocalDateTime now = LocalDateTime.now();
            if (!workerInstanceService.hasDispatchableWorker(now.minusSeconds(workerHeartbeatStaleSeconds))) {
                return;
            }
            for (EtlRun run : etlRunService.pendingBefore(now.minusSeconds(staleSeconds), limit)) {
                EtlRunDispatchMessage message = new EtlRunDispatchMessage();
                message.setEtlRunId(run.getId());
                message.setRunType(run.getRunType());
                message.setRetryCount(run.getRetryCount());
                message.setAttachmentOrDownloadDirList(shellPublishService.runtimeAttachmentOrDownloadDirList(run.getShellPublishId()));
                dispatchQueue.publish(message);
            }
        } catch (Throwable e) {
            log.error(e.getMessage(), e);
        }
    }
}
