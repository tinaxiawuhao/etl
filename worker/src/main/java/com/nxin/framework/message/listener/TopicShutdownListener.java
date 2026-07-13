package com.nxin.framework.message.listener;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.log.TaskLogRecord;
import com.nxin.framework.log.TaskLogStorageService;
import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.task.EtlRunClient;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.logging.FileLoggingEventListener;
import org.pentaho.di.core.logging.KettleLogStore;
import org.pentaho.di.job.Job;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.www.CarteObjectEntry;
import org.pentaho.di.www.CarteSingleton;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

@Slf4j
@Component
public class TopicShutdownListener {
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private TaskLogStorageService taskLogStorageService;
    @Autowired
    private EtlRunClient etlRunClient;
    @Value("${log.dir}")
    private String logDir;

    @Transactional
    public void onMessage(String message) {
        JSONObject jsonObject = JSON.parseObject(message);
        WorkerControlMessage controlMessage = new WorkerControlMessage();
        controlMessage.setCommand(WorkerControlMessage.COMMAND_STOP);
        controlMessage.setEtlRunId(jsonObject.getLong("etlRunId"));
        controlMessage.setInstanceName(jsonObject.getString("name"));
        controlMessage.setInstanceId(jsonObject.getString("instanceId"));
        onMessage(controlMessage);
    }

    @Transactional
    public boolean onMessage(WorkerControlMessage message) {
        if (message == null || !WorkerControlMessage.COMMAND_STOP.equals(message.getCommand())) {
            return false;
        }
        Long etlRunId = message.getEtlRunId();
        String name = message.getInstanceName();
        String instanceId = message.getInstanceId();
        CarteObjectEntry carteObjectEntry = new CarteObjectEntry(name, instanceId);
        RunningProcess runningProcess = message.getRunningProcessId() == null
                ? runningProcessService.instanceId(instanceId)
                : runningProcessService.getById(message.getRunningProcessId());
        String logChannelId = null;
        boolean shutdown = false;

        Job job = CarteSingleton.getInstance().getJobMap().getJob(carteObjectEntry);
        if (job != null) {
            job.stopAll();
            logChannelId = job.getLogChannelId();
            CarteSingleton.getInstance().getJobMap().removeJob(carteObjectEntry);
            shutdown = true;
        }

        Trans trans = CarteSingleton.getInstance().getTransformationMap().getTransformation(carteObjectEntry);
        if (trans != null) {
            trans.stopAll();
            logChannelId = trans.getLogChannelId();
            CarteSingleton.getInstance().getTransformationMap().removeTransformation(carteObjectEntry);
            shutdown = true;
        }

        if (!shutdown) {
            return false;
        }

        closeFileLogger(carteObjectEntry);
        saveLogHistory(etlRunId, runningProcess, logChannelId);
        etlRunClient.markCancelled(etlRunId, logChannelId, "Streaming task stopped");
        if (runningProcess != null) {
            runningProcessService.delete(runningProcess);
        }
        return true;
    }

    private void closeFileLogger(CarteObjectEntry carteObjectEntry) {
        if (carteObjectEntry == null) {
            return;
        }
        FileLoggingEventListener fileLoggingEventListener = Constant.logMapping.remove(carteObjectEntry.getId());
        if (fileLoggingEventListener != null) {
            KettleLogStore.getAppender().removeLoggingEventListener(fileLoggingEventListener);
            try {
                fileLoggingEventListener.close();
            } catch (KettleException e) {
                log.error(e.getMessage(), e);
            }
        }
    }

    private void saveLogHistory(Long etlRunId, RunningProcess runningProcess, String logChannelId) {
        if (runningProcess == null || !StringUtils.hasLength(logChannelId)) {
            return;
        }
        try {
            Path logPath = Path.of(logDir + logChannelId + ".out");
            if (Files.exists(logPath)) {
                taskLogStorageService.save(toLogRecord(etlRunId, runningProcess, logChannelId, Files.readString(logPath)));
            }
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }

    private TaskLogRecord toLogRecord(Long etlRunId, RunningProcess runningProcess, String logChannelId, String content) {
        TaskLogRecord record = new TaskLogRecord();
        record.setEtlRunId(etlRunId);
        record.setShellPublishId(runningProcess.getShellPublishId());
        record.setShellId(runningProcess.getShellId());
        record.setProjectId(runningProcess.getProjectId());
        record.setLogChannelId(logChannelId);
        record.setContent(content);
        record.setCreateTime(LocalDateTime.now());
        record.setVersion(1);
        return record;
    }
}
