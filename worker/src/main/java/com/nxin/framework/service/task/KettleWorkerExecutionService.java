package com.nxin.framework.service.task;

import com.alibaba.fastjson.JSONObject;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.log.TaskLogRecord;
import com.nxin.framework.log.TaskLogStorageService;
import com.nxin.framework.message.TaskExecutionEvent;
import com.nxin.framework.message.TaskExecutionEventQueue;
import com.nxin.framework.request.WorkerExecuteReq;
import com.nxin.framework.service.kettle.RunningProcessService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

@Slf4j
@Service
public class KettleWorkerExecutionService {
    private final Executor taskExecutor;
    private final ShellExecutionLockService shellExecutionLockService;
    private final KettleRuntimeJobService kettleRuntimeJobService;
    private final RunningProcessService runningProcessService;
    private final TaskLogStorageService taskLogStorageService;
    private final EtlRunClient etlRunClient;
    private final WorkerRuntimeService workerRuntimeService;
    private final TaskExecutionEventQueue taskExecutionEventQueue;
    private final Environment environment;
    private final String configuredWorkerId;

    public KettleWorkerExecutionService(
            @Qualifier("taskExecutor") Executor taskExecutor,
            ShellExecutionLockService shellExecutionLockService,
            KettleRuntimeJobService kettleRuntimeJobService,
            RunningProcessService runningProcessService,
            TaskLogStorageService taskLogStorageService,
            EtlRunClient etlRunClient,
            WorkerRuntimeService workerRuntimeService,
            TaskExecutionEventQueue taskExecutionEventQueue,
            Environment environment,
            @Value("${worker.id:}") String configuredWorkerId) {
        this.taskExecutor = taskExecutor;
        this.shellExecutionLockService = shellExecutionLockService;
        this.kettleRuntimeJobService = kettleRuntimeJobService;
        this.runningProcessService = runningProcessService;
        this.taskLogStorageService = taskLogStorageService;
        this.etlRunClient = etlRunClient;
        this.workerRuntimeService = workerRuntimeService;
        this.taskExecutionEventQueue = taskExecutionEventQueue;
        this.environment = environment;
        this.configuredWorkerId = configuredWorkerId;
    }

    public void submit(WorkerExecuteReq req) {
        validate(req);
        if (!workerRuntimeService.canAcceptMore()) {
            throw new IllegalStateException("Worker is at max-concurrency");
        }
        workerRuntimeService.executionStarted();
        try {
            taskExecutor.execute(() -> execute(req));
        } catch (Throwable e) {
            workerRuntimeService.executionFinished();
            throw e;
        }
    }

    void execute(WorkerExecuteReq req) {
        String instanceId = UUID.randomUUID().toString();
        KettleRuntimeJobService.RuntimeJobHandle jobHandle = null;
        RunningProcess runningProcess = null;
        try {
            if (!etlRunClient.canStart(req.getEtlRunId())) {
                return;
            }
            try (ShellExecutionLockService.ShellExecutionLock ignored = shellExecutionLockService.acquire(req.getShellId())) {
                if (!etlRunClient.canStart(req.getEtlRunId())) {
                    return;
                }
                runningProcess = saveRunningProcess(req, instanceId);
                jobHandle = kettleRuntimeJobService.start(new KettleRuntimeJobService.RuntimeJobRequest(
                        req.getShellId(),
                        req.getProjectId(),
                        req.getRootPath(),
                        instanceId,
                        scriptXmlList(req),
                        attachmentOrDownloadDirList(req)));
                runningProcess.setInstanceName(jobHandle.objectName());
                runningProcessService.updateById(runningProcess);
                etlRunClient.markRunning(
                        req.getEtlRunId(),
                        workerId(),
                        instanceId,
                        runningProcess.getId(),
                        jobHandle.logChannelId());
                jobHandle.waitUntilFinished();
                kettleRuntimeJobService.closeLogging(instanceId);
                saveLogHistory(req, jobHandle.logChannelId());
                etlRunClient.saveStepMetrics(req.getEtlRunId(), jobHandle.stepInfos());
                if (jobHandle.failed()) {
                    etlRunClient.markFailed(req.getEtlRunId(), jobHandle.logChannelId(), jobHandle.logText());
                    sendTaskEvent(TaskExecutionEvent.STATUS_FAILED, req, instanceId, jobHandle, jobHandle.logText());
                } else {
                    etlRunClient.markSuccess(req.getEtlRunId(), jobHandle.logChannelId());
                    sendTaskEvent(TaskExecutionEvent.STATUS_SUCCESS, req, instanceId, jobHandle, null);
                }
            }
        } catch (Throwable e) {
            String logChannelId = jobHandle == null ? null : jobHandle.logChannelId();
            etlRunClient.markFailed(req.getEtlRunId(), logChannelId, e.getMessage());
            kettleRuntimeJobService.closeLogging(instanceId);
            saveLogHistory(req, logChannelId);
            sendTaskEvent(TaskExecutionEvent.STATUS_FAILED, req, instanceId, jobHandle, e.getMessage());
            log.error(e.getMessage(), e);
        } finally {
            if (runningProcess != null) {
                runningProcessService.delete(runningProcess);
            }
            kettleRuntimeJobService.cleanup(instanceId);
            workerRuntimeService.executionFinished();
        }
    }

    private void validate(WorkerExecuteReq req) {
        if (req == null || req.getEtlRunId() == null || req.getShellId() == null || req.getProjectId() == null) {
            throw new IllegalArgumentException("etlRunId, shellId and projectId are required");
        }
        if (req.getScriptXmlList() == null || req.getScriptXmlList().isEmpty()) {
            throw new IllegalArgumentException("scriptXmlList is required");
        }
    }

    private RunningProcess saveRunningProcess(WorkerExecuteReq req, String instanceId) {
        RunningProcess runningProcess = new RunningProcess();
        runningProcess.setProd(Constant.ACTIVE);
        runningProcess.setOwner(Constant.OWNER_TASK);
        runningProcess.setShellPublishId(req.getShellPublishId());
        runningProcess.setShellId(req.getShellId());
        runningProcess.setProjectId(req.getProjectId());
        runningProcess.setInstanceId(instanceId);
        runningProcess.setCategory(Constant.JOB);
        runningProcess.setVersion(1);
        runningProcessService.save(runningProcess);
        return runningProcess;
    }

    private void saveLogHistory(WorkerExecuteReq req, String logChannelId) {
        if (!StringUtils.hasLength(logChannelId)) {
            return;
        }
        try {
            String logDir = environment.getProperty("log.dir");
            if (!StringUtils.hasLength(logDir)) {
                return;
            }
            Path logPath = Path.of(logDir + logChannelId + ".out");
            if (!Files.exists(logPath)) {
                return;
            }
            TaskLogRecord record = new TaskLogRecord();
            record.setEtlRunId(req.getEtlRunId());
            record.setShellPublishId(req.getShellPublishId());
            record.setShellId(req.getShellId());
            record.setProjectId(req.getProjectId());
            record.setLogChannelId(logChannelId);
            record.setContent(Files.readString(logPath));
            record.setCreateTime(LocalDateTime.now());
            record.setVersion(1);
            taskLogStorageService.save(record);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }

    private void sendTaskEvent(String status,
                               WorkerExecuteReq req,
                               String instanceId,
                               KettleRuntimeJobService.RuntimeJobHandle jobHandle,
                               String message) {
        TaskExecutionEvent event = new TaskExecutionEvent();
        event.setEtlRunId(req.getEtlRunId());
        event.setShellPublishId(req.getShellPublishId());
        event.setShellId(req.getShellId());
        event.setProjectId(req.getProjectId());
        event.setStatus(status);
        event.setName(jobHandle == null ? null : jobHandle.jobName());
        event.setLogChannelId(jobHandle == null ? null : jobHandle.logChannelId());
        event.setInstanceId(instanceId);
        event.setMessage(message);
        event.setSteps(jobHandle == null ? Collections.emptyList() : jobHandle.stepInfos());
        event.setPublishTime(LocalDateTime.now());
        taskExecutionEventQueue.publish(event);
    }

    private List<Map<String, String>> scriptXmlList(WorkerExecuteReq req) {
        return req.getScriptXmlList() == null ? Collections.emptyList() : req.getScriptXmlList();
    }

    private List<String> attachmentOrDownloadDirList(WorkerExecuteReq req) {
        return req.getAttachmentOrDownloadDirList() == null ? Collections.emptyList() : req.getAttachmentOrDownloadDirList();
    }

    private String workerId() {
        if (StringUtils.hasLength(configuredWorkerId)) {
            return configuredWorkerId;
        }
        return workerRuntimeService.workerId();
    }
}
