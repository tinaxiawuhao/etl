package com.nxin.framework.schedule;

import com.nxin.framework.service.task.EtlRunClient;
import com.nxin.framework.service.task.KettleRuntimeJobService;
import com.nxin.framework.service.task.WorkerRuntimeService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class EtlRunHeartbeatSchedule {
    private final EtlRunClient etlRunClient;
    private final WorkerRuntimeService workerRuntimeService;
    private final KettleRuntimeJobService kettleRuntimeJobService;

    public EtlRunHeartbeatSchedule(EtlRunClient etlRunClient,
                                   WorkerRuntimeService workerRuntimeService,
                                   KettleRuntimeJobService kettleRuntimeJobService) {
        this.etlRunClient = etlRunClient;
        this.workerRuntimeService = workerRuntimeService;
        this.kettleRuntimeJobService = kettleRuntimeJobService;
    }

    @Scheduled(fixedDelayString = "${worker.heartbeat.fixed-delay-ms:30000}")
    public void heartbeatRunningRuns() {
        etlRunClient.runningRuns(workerRuntimeService.workerId())
                .stream()
                .filter(run -> kettleRuntimeJobService.hasRunningInstance(run.instanceId()))
                .forEach(run -> etlRunClient.heartbeat(run.etlRunId(), run.workerId(), run.instanceId()));
    }
}
