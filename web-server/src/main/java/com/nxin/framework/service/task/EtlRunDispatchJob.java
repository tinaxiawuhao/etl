package com.nxin.framework.service.task;

import com.nxin.framework.message.EtlRunDispatchMessage;
import com.nxin.framework.message.EtlRunDispatchQueue;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.utils.SpringContextUtils;
import lombok.extern.slf4j.Slf4j;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.quartz.QuartzJobBean;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Slf4j
public class EtlRunDispatchJob extends QuartzJobBean {
    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        ShellPublishService shellPublishService = SpringContextUtils.getBean(ShellPublishService.class);
        EtlRunService etlRunService = SpringContextUtils.getBean(EtlRunService.class);
        EtlRunDispatchQueue dispatchQueue = SpringContextUtils.getBean(EtlRunDispatchQueue.class);
        WorkerInstanceService workerInstanceService = SpringContextUtils.getBean(WorkerInstanceService.class);
        JobDataMap jobDataMap = context.getMergedJobDataMap();
        Payload payload = Payload.from(jobDataMap);
        Long etlRunId = null;
        try {
            Long currentPublishId = payload.currentShellPublishId(shellPublishService);
            etlRunId = etlRunService.createPending(
                    payload.projectId(),
                    payload.shellId(),
                    currentPublishId,
                    context.getJobDetail().getKey().getName(),
                    fireTime(context.getFireTime())).getId();
            if (etlRunService.hasUnfinishedRun(payload.shellId(), etlRunId)) {
                etlRunService.markSkippedRunning(etlRunId, "上一次执行尚未结束，本次调度跳过");
                return;
            }
            if (!hasDispatchableWorker(workerInstanceService)) {
                etlRunService.markFailed(etlRunId, null, "无可用 Worker，本次调度失败");
                return;
            }
            EtlRunDispatchMessage message = new EtlRunDispatchMessage();
            message.setEtlRunId(etlRunId);
            message.setRunType(com.nxin.framework.entity.task.EtlRun.RUN_TYPE_SCHEDULED);
            message.setRetryCount(0);
            message.setAttachmentOrDownloadDirList(payload.attachmentOrDownloadDirList());
            dispatchQueue.publish(message);
        } catch (Throwable e) {
            if (etlRunId != null) {
                etlRunService.markFailed(etlRunId, null, e.getMessage());
            }
            log.error(e.getMessage(), e);
            throw new JobExecutionException(e);
        }
    }

    private boolean hasDispatchableWorker(WorkerInstanceService workerInstanceService) {
        return workerInstanceService.hasDispatchableWorker(
                LocalDateTime.now().minusSeconds(workerHeartbeatStaleSeconds()));
    }

    private long workerHeartbeatStaleSeconds() {
        Environment environment = SpringContextUtils.getBean(Environment.class);
        Long seconds = environment.getProperty("etl.dispatch.worker-heartbeat-stale-seconds", Long.class);
        return seconds == null ? 90L : Math.max(1L, seconds);
    }

    private static LocalDateTime fireTime(Date fireTime) {
        if (fireTime == null) {
            return LocalDateTime.now();
        }
        return fireTime.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    static final class Payload {
        private final Long shellPublishId;
        private final Long shellId;
        private final Long projectId;
        private final String rootPath;
        private final List<Map<String, String>> scriptXmlList;
        private final List<String> attachmentOrDownloadDirList;

        private Payload(Long shellPublishId,
                        Long shellId,
                        Long projectId,
                        String rootPath,
                        List<Map<String, String>> scriptXmlList,
                        List<String> attachmentOrDownloadDirList) {
            this.shellPublishId = shellPublishId;
            this.shellId = shellId;
            this.projectId = projectId;
            this.rootPath = rootPath;
            this.scriptXmlList = scriptXmlList == null ? Collections.emptyList() : scriptXmlList;
            this.attachmentOrDownloadDirList = attachmentOrDownloadDirList == null ? Collections.emptyList() : attachmentOrDownloadDirList;
        }

        static Payload from(Map<String, Object> data) {
            return new Payload(
                    numberValue(data.get("shellPublishId"), data.get("id")),
                    numberValue(data.get("shellId")),
                    numberValue(data.get("projectId")),
                    (String) data.get("rootPath"),
                    (List<Map<String, String>>) data.get("scriptXmlList"),
                    (List<String>) data.get("attachmentOrDownloadDirList"));
        }

        Long currentShellPublishId(ShellPublishService shellPublishService) {
            if (shellId == null) {
                return shellPublishId;
            }
            return shellPublishService.requireLatestDeployedByShellId(shellId).getId();
        }

        List<Map<String, String>> resolveScriptXmlList(ShellPublishService shellPublishService) {
            if (!CollectionUtils.isEmpty(scriptXmlList)) {
                return scriptXmlList;
            }
            if (shellId != null) {
                return shellPublishService.latestDeployedScriptXmlList(shellId);
            }
            return shellPublishService.runtimeScriptXmlList(shellPublishId);
        }

        Long shellId() {
            return shellId;
        }

        Long projectId() {
            return projectId;
        }

        String rootPath() {
            return rootPath;
        }

        List<String> attachmentOrDownloadDirList() {
            return attachmentOrDownloadDirList;
        }

        private static Long numberValue(Object value, Object fallback) {
            Long number = numberValue(value);
            return number == null ? numberValue(fallback) : number;
        }

        private static Long numberValue(Object value) {
            if (value instanceof Number number) {
                return number.longValue();
            }
            if (value instanceof String string && !string.isBlank()) {
                return Long.parseLong(string);
            }
            return null;
        }
    }
}
