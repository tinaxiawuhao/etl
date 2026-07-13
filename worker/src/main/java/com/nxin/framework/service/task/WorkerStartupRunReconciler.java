package com.nxin.framework.service.task;

import com.nxin.framework.service.kettle.RunningProcessService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class WorkerStartupRunReconciler implements ApplicationRunner {
    private final EtlRunClient etlRunClient;
    private final WorkerRuntimeService workerRuntimeService;
    private final RunningProcessService runningProcessService;

    public WorkerStartupRunReconciler(EtlRunClient etlRunClient,
                                      WorkerRuntimeService workerRuntimeService,
                                      RunningProcessService runningProcessService) {
        this.etlRunClient = etlRunClient;
        this.workerRuntimeService = workerRuntimeService;
        this.runningProcessService = runningProcessService;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<EtlRunClient.RunningEtlRun> runningRuns = etlRunClient.runningRuns(workerRuntimeService.workerId());
        List<Long> runningProcessIds = runningRuns.stream()
                .map(EtlRunClient.RunningEtlRun::runningProcessId)
                .filter(id -> id != null)
                .toList();
        int shutdownCount = etlRunClient.markShutdownRunningRuns(
                workerRuntimeService.workerId(),
                "Worker restarted, in-memory Kettle instance was lost");
        if (!runningProcessIds.isEmpty()) {
            runningProcessService.delete(runningProcessIds);
        }
        if (shutdownCount > 0) {
            log.warn("Marked stale running ETL runs as shutdown after worker startup, workerId: {}, count: {}",
                    workerRuntimeService.workerId(),
                    shutdownCount);
        }
    }
}
