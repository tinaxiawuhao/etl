package com.nxin.framework.event.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.trace.LineageRun;
import com.nxin.framework.event.TransformExecuteEvent;
import com.nxin.framework.service.kettle.AttachmentStorageService;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.task.EtlRunService;
import com.nxin.framework.service.trace.LineageTraceRunRecorder;
import com.nxin.framework.utils.ZipUtils;
import com.nxin.framework.vo.MetricsVo;
import com.nxin.framework.vo.PerformanceVo;
import com.nxin.framework.vo.SnapShotVo;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.logging.*;
import org.pentaho.di.core.metrics.MetricsDuration;
import org.pentaho.di.core.metrics.MetricsUtil;
import org.pentaho.di.trans.performance.StepPerformanceSnapShot;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMetaDataCombi;
import org.pentaho.di.trans.step.StepStatus;
import org.pentaho.di.www.CarteObjectEntry;
import org.pentaho.di.www.CarteSingleton;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
public class TransformExecuteListener {
    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;
    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private AttachmentStorageService attachmentStorageService;
    @Autowired
    private LineageTraceRunRecorder lineageTraceRunRecorder;
    @Autowired
    private EtlRunService etlRunService;

    @Value("${etl.log.batch-size}")
    private int logBatchSize;
    @Value("${etl.log.write-limit}")
    private int logWriteLimit;

    @Async
    @EventListener(TransformExecuteEvent.class)
    public void action(TransformExecuteEvent transformExecuteEvent) {
        RunningProcess runningProcess = (RunningProcess) transformExecuteEvent.getSource();
        // 拼接 /topic/ 前缀，与前端 STOMP 订阅地址一致
        String topicDestination = "/topic/" + transformExecuteEvent.getDestination();
        LambdaQueryWrapper<AttachmentStorage> attachmentStorageLambdaQueryWrapper = new LambdaQueryWrapper<>();
        attachmentStorageLambdaQueryWrapper.eq(AttachmentStorage::getShellId, runningProcess.getShellId());
        List<AttachmentStorage> attachmentStorages = attachmentStorageService.list(attachmentStorageLambdaQueryWrapper);

        AtomicBoolean running = new AtomicBoolean(false);
        Map<String, Object> finishResponse = new HashMap<>();

        AtomicInteger counter = new AtomicInteger(0);
        StringBuffer buffer = new StringBuffer();
        KettleLoggingEventListener kettleLoggingEventListener = kettleLoggingEvent -> {
            LogMessage logMessage = (LogMessage) kettleLoggingEvent.getMessage();
            // 每次实时抓取子日志通道ID
            List<String> childrenLogChannelIds = LoggingRegistry.getInstance().getLogChannelChildren(transformExecuteEvent.getTrans().getLogChannelId());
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
        for (AttachmentStorage attachmentStorage : attachmentStorages) {
            File folder = new File(attachmentStorage.getStorageDir());
            if (!folder.exists()) {
                folder.mkdirs();
            }
        }
        CarteSingleton.getInstance().getTransformationMap().addTransformation(transformExecuteEvent.getTrans().getName(), runningProcess.getInstanceId(), transformExecuteEvent.getTrans(), transformExecuteEvent.getTransConfiguration());
        transformExecuteEvent.getTrans().setLogLevel(LogLevel.BASIC);
        /** 可以作为数据审计使用
         RowListener rowListener = new RowAdapter() {
        @Override public void rowReadEvent(RowMetaInterface rowMeta, Object[] row) throws KettleStepException {
        String[] names = rowMeta.getFieldNames();
        for (int i = 0; i < names.length; i++) {
        log.info("name: {}, value: {}", names[i], row[i]);
        }
        super.rowReadEvent(rowMeta, row);
        }
        };
         // 添加每个步骤的数据监听器，可以实现步骤数据的审计功能
         TransAdapter transAdapter = new TransAdapter() {
        @Override public void transStarted(Trans trans) throws KettleException {
        trans.getSteps().forEach(stepMetaDataCombi -> {
        stepMetaDataCombi.step.addRowListener(rowListener);
        });
        }
        };
         DelegationAdapter delegationAdapter = new DelegationAdapter() {
        @Override public void transformationDelegationStarted(Trans delegatedTrans, TransExecutionConfiguration transExecutionConfiguration) {
        delegatedTrans.addTransListener(transAdapter);
        }
        };
         transformExecuteEvent.getTrans().addTransListener(transAdapter);
         transformExecuteEvent.getTrans().addDelegationListener(delegationAdapter);
         */
        transformExecuteEvent.getTrans().setGatheringMetrics(true);
        KettleLogStore.getAppender().addLoggingEventListener(kettleLoggingEventListener);
        LineageRun lineageRun = startTraceRun(runningProcess);
        try {
            etlRunService.markRunning(
                    runningProcess.getEtlRunId(),
                    "web-server",
                    runningProcess.getInstanceId(),
                    runningProcess.getId(),
                    transformExecuteEvent.getTrans().getLogChannelId());
            // 空参调用
            transformExecuteEvent.getTrans().execute(new String[]{});
            running.compareAndSet(false, true);
            transformExecuteEvent.getTrans().waitUntilFinished();

            List<String> allLogChannelIds = LoggingRegistry.getInstance().getLogChannelChildren(transformExecuteEvent.getTrans().getLogChannelId());
            List<MetricsVo> metricsVoList = new ArrayList<>();
            for (String logChannelId : allLogChannelIds) {
                List<MetricsDuration> metricsDurations = MetricsUtil.getDurations(logChannelId);
                List<String> messages = new ArrayList<>();
                LoggingObjectInterface loggingObject = LoggingRegistry.getInstance().getLoggingObject(logChannelId);
                loggingObject.setGatheringMetrics(true);
                for (MetricsDuration metricsDuration : metricsDurations) {
                    String message = metricsDuration.getDescription() + " - " + loggingObject.getObjectName() + " : " + metricsDuration.getDuration() + "ms";
                    if (metricsDuration.getCount() > 1) {
                        message += " " + metricsDuration.getCount() + " calls, avg=" + (metricsDuration.getDuration() / metricsDuration.getCount());
                    }
                    messages.add(message);
                }
                MetricsVo metrics = new MetricsVo();
                metrics.setType(loggingObject.getObjectType().name());
                metrics.setName(loggingObject.getObjectName());
                metrics.setMessages(messages);
                metricsVoList.add(metrics);
            }

            finishResponse.put("log", ZipUtils.compress(buffer.toString()));
            finishResponse.put("running", false);
            List<Map<String, Object>> stepInfos = new ArrayList<>();
            List<StepInterface> steps = new ArrayList<>();
            for (StepMetaDataCombi stepMetaDataCombi : transformExecuteEvent.getTrans().getSteps()) {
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
            finishResponse.put("metrics", metricsVoList);
            List<SnapShotVo> snapShotVos = (List<SnapShotVo>) finishResponse.getOrDefault("snapShot", new ArrayList<>());
            TransformExecuteListener.buildSnapShotVoList(snapShotVos, transformExecuteEvent.getTrans().getStepPerformanceSnapShots());
            finishResponse.put("snapShot", snapShotVos);
            finishTraceRun(lineageRun, runningProcess, stepInfos);
            etlRunService.markSuccess(runningProcess.getEtlRunId(), transformExecuteEvent.getTrans().getLogChannelId());
            simpMessagingTemplate.convertAndSend(topicDestination, finishResponse);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            etlRunService.markFailed(runningProcess.getEtlRunId(), transformExecuteEvent.getTrans().getLogChannelId(), e.getMessage());
            failTraceRun(lineageRun, runningProcess, e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", e + "\r\n" + e.getStackTrace()[0].toString());
            simpMessagingTemplate.convertAndSend(topicDestination, error);
        } finally {
            cleanupQuietly("remove carte transformation", () -> CarteSingleton.getInstance().getTransformationMap().removeTransformation(new CarteObjectEntry(transformExecuteEvent.getTrans().getName(), runningProcess.getInstanceId())));
            cleanupQuietly("remove kettle log listener", () -> KettleLogStore.getAppender().removeLoggingEventListener(kettleLoggingEventListener));
            cleanupQuietly("delete running process", () -> runningProcessService.delete(runningProcess));
            cleanupQuietly("discard kettle log lines", () -> KettleLogStore.discardLines(transformExecuteEvent.getTrans().getLogChannelId(), true));
        }
    }

    private LineageRun startTraceRun(RunningProcess runningProcess) {
        try {
            return lineageTraceRunRecorder.startRun(runningProcess, "TRANSFORM");
        } catch (Exception e) {
            log.warn("Failed to start lineage trace run for transform {}", runningProcess.getShellId(), e);
            return null;
        }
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

    private static void buildSnapShotVoList(List<SnapShotVo> snapShotVos, Map<String, List<StepPerformanceSnapShot>> snapShot) {
        int id = 0;
        for (Map.Entry<String, List<StepPerformanceSnapShot>> entry : snapShot.entrySet()) {
            SnapShotVo snapShotVo = snapShotVos.stream().filter(vo -> vo.getName().equals(entry.getKey())).findFirst().orElse(new SnapShotVo());
            snapShotVo.setId(++id);
            snapShotVo.setName(entry.getKey());
            if (CollectionUtils.isEmpty(snapShotVo.getPerformanceVos())) {
                List<PerformanceVo> performanceVos = new ArrayList<>();
                snapShotVo.setPerformanceVos(performanceVos);
                snapShotVos.add(snapShotVo);
            }
            try {
                for (StepPerformanceSnapShot shot : entry.getValue()) {
                    PerformanceVo performanceVo = snapShotVo.getPerformanceVos().stream().filter(vo -> vo.getSeqNr() == shot.getSeqNr()).findFirst().orElse(new PerformanceVo());
                    if (performanceVo.getDate() == null) {
                        snapShotVo.getPerformanceVos().add(performanceVo);
                    }
                    BeanUtils.copyProperties(shot, performanceVo);
                }
            } catch (Exception e) {
                log.error(e.getMessage(), e);
                throw new RuntimeException(e);
            }
            snapShotVo.getPerformanceVos().sort(Comparator.comparing(PerformanceVo::getDate));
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
