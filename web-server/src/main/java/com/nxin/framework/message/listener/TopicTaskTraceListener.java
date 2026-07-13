package com.nxin.framework.message.listener;

import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.message.TaskExecutionEvent;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.trace.LineageTraceRunRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class TopicTaskTraceListener {
    @Autowired
    private ShellPublishService shellPublishService;
    @Autowired
    private LineageTraceRunRecorder lineageTraceRunRecorder;

    @Transactional
    public void onSuccess(TaskExecutionEvent event) {
        ShellPublish shellPublish = shellPublishService.one(event.getShellPublishId());
        recordWorkerRun(shellPublish, event.getEtlRunId(), LineageTraceRunRecorder.STATUS_SUCCESS, null, event.getSteps());
    }

    @Transactional
    public void onFailure(TaskExecutionEvent event) {
        ShellPublish shellPublish = shellPublishService.one(event.getShellPublishId());
        recordWorkerRun(shellPublish, event.getEtlRunId(), LineageTraceRunRecorder.STATUS_FAILED, event.getMessage(), event.getSteps());
    }

    private void recordWorkerRun(ShellPublish shellPublish,
                                 Long etlRunId,
                                 String status,
                                 String message,
                                 List<Map<String, Object>> steps) {
        try {
            lineageTraceRunRecorder.recordWorkerRun(shellPublish, etlRunId, status, message, steps == null ? Collections.emptyList() : steps);
        } catch (Exception e) {
            log.warn("Failed to record worker lineage trace run, shellPublishId: {}, etlRunId: {}",
                    shellPublish == null ? null : shellPublish.getId(), etlRunId, e);
        }
    }

}
