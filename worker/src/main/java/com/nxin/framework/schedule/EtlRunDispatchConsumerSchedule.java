package com.nxin.framework.schedule;

import com.nxin.framework.message.EtlRunDispatchMessage;
import com.nxin.framework.message.EtlRunDispatchQueue;
import com.nxin.framework.request.WorkerExecuteReq;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.task.EtlRunClient;
import com.nxin.framework.service.task.KettleWorkerExecutionService;
import com.nxin.framework.service.task.WorkerRuntimeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class EtlRunDispatchConsumerSchedule {
    private final EtlRunDispatchQueue dispatchQueue;
    private final EtlRunClient etlRunClient;
    private final ShellPublishService shellPublishService;
    private final KettleWorkerExecutionService executionService;
    private final WorkerRuntimeService workerRuntimeService;
    private final Duration pendingIdleTime;

    public EtlRunDispatchConsumerSchedule(EtlRunDispatchQueue dispatchQueue,
                                          EtlRunClient etlRunClient,
                                          ShellPublishService shellPublishService,
                                          KettleWorkerExecutionService executionService,
                                          WorkerRuntimeService workerRuntimeService,
                                          @Value("${worker.dispatch-consumer.pending-idle-ms:60000}") long pendingIdleMs) {
        this.dispatchQueue = dispatchQueue;
        this.etlRunClient = etlRunClient;
        this.shellPublishService = shellPublishService;
        this.executionService = executionService;
        this.workerRuntimeService = workerRuntimeService;
        this.pendingIdleTime = Duration.ofMillis(Math.max(1000, pendingIdleMs));
    }

    @Scheduled(fixedDelayString = "${worker.dispatch-consumer.fixed-delay-ms:1000}")
    public void consume() {
        if (!workerRuntimeService.canAcceptMore()) {
            return;
        }
        int limit = workerRuntimeService.availableSlots();
        List<EtlRunDispatchMessage> messages = dispatchQueue.claimStale(workerRuntimeService.workerId(), pendingIdleTime, limit);
        if (messages.isEmpty()) {
            messages = dispatchQueue.poll(workerRuntimeService.workerId(), limit);
        }
        for (EtlRunDispatchMessage message : messages) {
            handle(message);
        }
    }

    private void handle(EtlRunDispatchMessage message) {
        if (message == null || message.getEtlRunId() == null) {
            return;
        }
        try {
            if (!workerRuntimeService.canAcceptMore()) {
                dispatchQueue.retry(message, "worker is full");
                return;
            }
            EtlRunClient.DispatchRun run = etlRunClient.dispatchRun(message.getEtlRunId());
            if (run == null) {
                dispatchQueue.deadLetter(message, "etl_run not found");
                return;
            }
            if (!etlRunClient.claimPending(run.etlRunId(), workerRuntimeService.workerId())) {
                dispatchQueue.ack(message);
                return;
            }
            executionService.submit(request(run, message));
            dispatchQueue.ack(message);
        } catch (Throwable e) {
            dispatchQueue.retry(message, e.getMessage());
            log.error(e.getMessage(), e);
        }
    }

    private WorkerExecuteReq request(EtlRunClient.DispatchRun run, EtlRunDispatchMessage message) {
        WorkerExecuteReq req = new WorkerExecuteReq();
        req.setEtlRunId(run.etlRunId());
        req.setShellPublishId(run.shellPublishId());
        req.setShellId(run.shellId());
        req.setProjectId(run.projectId());
        req.setRootPath(UUID.randomUUID() + File.separator);
        req.setScriptXmlList(shellPublishService.runtimeScriptXmlList(run.shellPublishId()));
        req.setAttachmentOrDownloadDirList(message.getAttachmentOrDownloadDirList() == null
                ? Collections.emptyList()
                : message.getAttachmentOrDownloadDirList());
        return req;
    }
}
