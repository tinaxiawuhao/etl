package com.nxin.framework.event.listener;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.trace.LineageRun;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.event.JobExecuteEvent;
import com.nxin.framework.service.basic.FtpService;
import com.nxin.framework.service.kettle.AttachmentStorageService;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.service.trace.LineageTraceRunRecorder;
import com.nxin.framework.utils.ZipUtils;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.exception.KettleStepException;
import org.pentaho.di.core.logging.*;
import org.pentaho.di.core.metrics.MetricsDuration;
import org.pentaho.di.core.metrics.MetricsUtil;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.job.DelegationAdapter;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransAdapter;
import org.pentaho.di.trans.TransExecutionConfiguration;
import org.pentaho.di.trans.step.*;
import org.pentaho.di.www.CarteObjectEntry;
import org.pentaho.di.www.CarteSingleton;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
public class JobExecuteListener {
    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private ShellService shellService;
    @Autowired
    private FtpService ftpService;
    @Autowired
    private AttachmentStorageService attachmentStorageService;
    @Autowired
    private LineageTraceRunRecorder lineageTraceRunRecorder;
    @Autowired
    private EtlRunService etlRunService;
    @Value("${dev.dir}")
    private String devDir;

    @Value("${etl.log.batch-size}")
    private int logBatchSize;
    @Value("${etl.log.write-limit}")
    private int logWriteLimit;

    @Async
    @EventListener(JobExecuteEvent.class)
    public void action(JobExecuteEvent jobExecuteEvent) {
        RunningProcess runningProcess = (RunningProcess) jobExecuteEvent.getSource();
        // 拼接 /topic/ 前缀，与前端 STOMP 订阅地址一致
        String topicDestination = "/topic/" + jobExecuteEvent.getDestination();
        Shell shell = shellService.activeById(runningProcess.getShellId());
        if (shell == null) {
            log.warn("Skip job execution because shell {} is not active", runningProcess.getShellId());
            etlRunService.markFailed(runningProcess.getEtlRunId(), null, "Shell is not active");
            return;
        }
        List<Ftp> ftps = ftpService.all(shell.getProjectId(), "SFTP");
        LambdaQueryWrapper<AttachmentStorage> attachmentStorageLambdaQueryWrapper = new LambdaQueryWrapper<>();
        attachmentStorageLambdaQueryWrapper.eq(AttachmentStorage::getShellId, runningProcess.getShellId());
        List<AttachmentStorage> attachmentStorages = attachmentStorageService.list(attachmentStorageLambdaQueryWrapper);
        KettleLoggingEventListener kettleLoggingEventListener = null;
        boolean jobRegistered = false;
        LineageRun lineageRun = startTraceRun(runningProcess);

        try {
            etlRunService.markRunning(
                    runningProcess.getEtlRunId(),
                    "web-server",
                    runningProcess.getInstanceId(),
                    runningProcess.getId(),
                    jobExecuteEvent.getJob().getLogChannelId());
            for (Ftp ftp : ftps) {
                if (ftp.getUsePrivateKey()) {
                    String sshFilePath = devDir.concat(File.separator).concat(Constant.SSH_PATH).concat(File.separator).concat(shell.getProjectId().toString());
                    File sshFileFolder = new File(sshFilePath);
                    if (!sshFileFolder.exists()) {
                        sshFileFolder.mkdirs();
                    }
                    File ssh = new File(sshFilePath.concat(File.separator).concat(ftp.getId().toString()));
                    Files.write(ssh.toPath(), ftp.getPrivateKey().getBytes(Charset.defaultCharset()));
                }
            }
            for (AttachmentStorage attachmentStorage : attachmentStorages) {
                File folder = new File(attachmentStorage.getStorageDir());
                if (!folder.exists()) {
                    folder.mkdirs();
                }
            }
            CarteSingleton.getInstance().getJobMap().addJob(jobExecuteEvent.getJob().getName(), runningProcess.getInstanceId(), jobExecuteEvent.getJob(), jobExecuteEvent.getJobConfiguration());
            jobRegistered = true;
            // 空参调用
            jobExecuteEvent.getJob().setLogLevel(LogLevel.BASIC);
            Map<String, Object> finishResponse = new ConcurrentHashMap<>();
            RowListener rowListener = new RowAdapter() {
                /**
                 * 输出每一行数据
                 */
                @Override
                public void rowReadEvent(RowMetaInterface rowMeta, Object[] row) throws KettleStepException {
//                    String[] names = rowMeta.getFieldNames();
//                    for (int i = 0; i < names.length; i++) {
//                        log.info("name: {}, value: {}", names[i], row[i]);
//                    }
                    super.rowReadEvent(rowMeta, row);
                }
            };
            // 添加每个步骤的数据监听器，可以实现步骤数据的审计功能
            TransAdapter transAdapter = new TransAdapter() {
                @Override
                public void transStarted(Trans trans) {
                    trans.getSteps().forEach(stepMetaDataCombi -> {
                        stepMetaDataCombi.step.addRowListener(rowListener);
                    });
                }

                @Override
                public void transFinished(Trans trans) {
                    List<Map<String, Object>> stepInfos = new ArrayList<>();
                    List<StepInterface> steps = new ArrayList<>();
                    for (StepMetaDataCombi stepMetaDataCombi : trans.getSteps()) {
                        steps.add(stepMetaDataCombi.step);
                    }
                    for (StepInterface step : steps) {
                        StepStatus stepStatus = new StepStatus(step);
                        String[] fields = stepStatus.getPeekFields();
                        Map<String, Object> stepInfo = new HashMap<>();
                        stepInfo.put("stepName", stepStatus.getStepname());
                        stepInfo.put("stepCopy", fields[0]);
                        stepInfo.put("totalLinesRead", fields[1]);
                        stepInfo.put("totalLinesWritten", fields[2]);
                        stepInfo.put("totalLinesInput", fields[3]);
                        stepInfo.put("totalLinesOutput", fields[4]);
                        stepInfo.put("totalLinesUpdated", fields[5]);
                        stepInfo.put("totalLinesRejected", fields[6]);
                        stepInfo.put("totalErrors", fields[7]);
                        stepInfo.put("second", fields[9]);
                        stepInfo.put("speed", fields[10]);
                        stepInfos.add(stepInfo);
                    }
                    finishResponse.put("steps", stepInfos);
                }
            };
            DelegationAdapter delegationAdapter = new DelegationAdapter() {
                @Override
                public void transformationDelegationStarted(Trans delegatedTrans, TransExecutionConfiguration transExecutionConfiguration) {
                    delegatedTrans.addTransListener(transAdapter);
                }
            };
            jobExecuteEvent.getJob().addDelegationListener(delegationAdapter);
            jobExecuteEvent.getJob().setGatheringMetrics(true);
            jobExecuteEvent.getJob().start();
            AtomicInteger counter = new AtomicInteger(0);
            StringBuffer buffer = new StringBuffer();
            kettleLoggingEventListener = kettleLoggingEvent -> {
                LogMessage logMessage = (LogMessage) kettleLoggingEvent.getMessage();
                // 每次实时抓取子日志通道ID
                List<String> childrenLogChannelIds = LoggingRegistry.getInstance().getLogChannelChildren(jobExecuteEvent.getJob().getLogChannelId());
                if (childrenLogChannelIds.contains(logMessage.getLogChannelId())) {
                    int counterValue;
                    if (logMessage.getMessage().startsWith("\r\n------------>")) {
                        counterValue = counter.addAndGet(1);
                        // 超过设定的限度后，不再向客户端发送消息
                        if (counterValue > logWriteLimit) {
                            return;
                        }
                    } else {
                        counterValue = counter.get();
                    }
                    buffer.append(logMessage).append("\r\n");
                    if (counterValue % logBatchSize == 0) {
                        Map<String, Object> response = new HashMap<>();
                        response.put("log", ZipUtils.compress(buffer.toString()));
                        response.put("steps", Collections.EMPTY_LIST);
                        response.put("running", true);
                        simpMessagingTemplate.convertAndSend(topicDestination, response);
                        buffer.setLength(0);
                    }
                }
            };
            KettleLogStore.getAppender().addLoggingEventListener(kettleLoggingEventListener);
            jobExecuteEvent.getJob().waitUntilFinished();
            List<MetricsDuration> metricsDurations = MetricsUtil.getAllDurations(jobExecuteEvent.getJob().getLogChannelId());
            metricsDurations.sort(Comparator.comparing(MetricsDuration::getDate));
            log.info("metricsDurations: {}", JSON.toJSONString(metricsDurations));

            finishResponse.put("log", ZipUtils.compress(buffer.toString()));
            finishResponse.put("running", false);

            finishTraceRun(lineageRun, runningProcess, stepInfos(finishResponse));
            etlRunService.markSuccess(runningProcess.getEtlRunId(), jobExecuteEvent.getJob().getLogChannelId());

            simpMessagingTemplate.convertAndSend(topicDestination, finishResponse);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            etlRunService.markFailed(runningProcess.getEtlRunId(), jobExecuteEvent.getJob().getLogChannelId(), e.getMessage());
            failTraceRun(lineageRun, runningProcess, e);
//            List<String> logChannelIds = loggingRegistry.getLogChannelChildren(jobExecuteEvent.getJob().getLogChannelId());
//            Map<String, Object> error = logService.fetchLogs(logChannelIds);
            Map<String, Object> error = new HashMap<>();
            error.put("error", e + "\r\n" + e.getStackTrace()[0].toString());
            simpMessagingTemplate.convertAndSend(topicDestination, error);
        } finally {
            if (kettleLoggingEventListener != null) {
                KettleLoggingEventListener listener = kettleLoggingEventListener;
                cleanupQuietly("remove kettle log listener", () -> KettleLogStore.getAppender().removeLoggingEventListener(listener));
            }
            if (jobRegistered) {
                cleanupQuietly("remove carte job", () -> CarteSingleton.getInstance().getJobMap().removeJob(new CarteObjectEntry(jobExecuteEvent.getJob().getName(), runningProcess.getInstanceId())));
            }
            cleanupQuietly("delete running process", () -> runningProcessService.delete(runningProcess));
            cleanupQuietly("discard kettle log lines", () -> KettleLogStore.discardLines(jobExecuteEvent.getJob().getLogChannelId(), true));
        }
    }

    private LineageRun startTraceRun(RunningProcess runningProcess) {
        try {
            return lineageTraceRunRecorder.startRun(runningProcess, "JOB");
        } catch (Exception e) {
            log.warn("Failed to start lineage trace run for job {}", runningProcess.getShellId(), e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> stepInfos(Map<String, Object> finishResponse) {
        Object steps = finishResponse.get("steps");
        if (steps instanceof List) {
            return (List<Map<String, Object>>) steps;
        }
        return Collections.emptyList();
    }

    private void finishTraceRun(LineageRun lineageRun, RunningProcess runningProcess, List<Map<String, Object>> stepInfos) {
        try {
            lineageTraceRunRecorder.success(lineageRun, runningProcess, stepInfos);
        } catch (Exception e) {
            log.warn("Failed to finish lineage trace run {}", lineageRun == null ? null : lineageRun.getId(), e);
            failTraceRun(lineageRun, runningProcess, e);
        }
    }

    private void failTraceRun(LineageRun lineageRun, RunningProcess runningProcess, Exception exception) {
        try {
            lineageTraceRunRecorder.failed(lineageRun, runningProcess, exception);
        } catch (Exception e) {
            log.warn("Failed to mark lineage trace run {} failed", lineageRun == null ? null : lineageRun.getId(), e);
        }
    }

    private void cleanupQuietly(String action, Runnable cleanup) {
        try {
            cleanup.run();
        } catch (Exception e) {
            log.warn("Failed to {}", action, e);
        }
    }
}
