package com.nxin.framework.schedule;

import com.nxin.framework.service.task.WorkerRuntimeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WorkerInstanceHeartbeatSchedule {
    private final WorkerRuntimeService workerRuntimeService;

    public WorkerInstanceHeartbeatSchedule(WorkerRuntimeService workerRuntimeService) {
        this.workerRuntimeService = workerRuntimeService;
    }

    @Scheduled(fixedDelayString = "${worker.instance-heartbeat.fixed-delay-ms:30000}")
    public void heartbeat() {
        try {
            workerRuntimeService.refreshHeartbeat();
        } catch (Throwable e) {
            log.error(e.getMessage(), e);
        }
    }
}
