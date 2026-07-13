package com.nxin.framework.schedule;

import com.nxin.framework.message.TaskExecutionEvent;
import com.nxin.framework.message.TaskExecutionEventQueue;
import com.nxin.framework.message.listener.TopicTaskExecutedListener;
import com.nxin.framework.message.listener.TopicTaskTraceListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class TaskExecutionEventConsumerSchedule {
    private final TaskExecutionEventQueue taskExecutionEventQueue;
    private final TopicTaskExecutedListener topicTaskExecutedListener;
    private final TopicTaskTraceListener topicTaskTraceListener;
    private final String consumerId;
    private final int limit;
    private final Duration pendingIdleTime;

    public TaskExecutionEventConsumerSchedule(
            TaskExecutionEventQueue taskExecutionEventQueue,
            TopicTaskExecutedListener topicTaskExecutedListener,
            TopicTaskTraceListener topicTaskTraceListener,
            @Value("${etl.task-execution.redis.consumer-id:}") String configuredConsumerId,
            @Value("${etl.task-execution.consumer.limit:20}") int limit,
            @Value("${etl.task-execution.consumer.pending-idle-ms:60000}") long pendingIdleMs) {
        this.taskExecutionEventQueue = taskExecutionEventQueue;
        this.topicTaskExecutedListener = topicTaskExecutedListener;
        this.topicTaskTraceListener = topicTaskTraceListener;
        this.consumerId = StringUtils.hasLength(configuredConsumerId) ? configuredConsumerId : defaultConsumerId();
        this.limit = limit;
        this.pendingIdleTime = Duration.ofMillis(pendingIdleMs);
    }

    @Scheduled(fixedDelayString = "${etl.task-execution.consumer.fixed-delay-ms:1000}")
    public void consume() {
        List<TaskExecutionEvent> events = new ArrayList<>(taskExecutionEventQueue.claimStale(consumerId, pendingIdleTime, limit));
        events.addAll(taskExecutionEventQueue.poll(consumerId, limit));
        for (TaskExecutionEvent event : events) {
            try {
                if (TaskExecutionEvent.STATUS_SUCCESS.equals(event.getStatus())) {
                    topicTaskTraceListener.onSuccess(event);
                    notifySuccess(event);
                } else if (TaskExecutionEvent.STATUS_FAILED.equals(event.getStatus())) {
                    topicTaskTraceListener.onFailure(event);
                    notifyFailure(event);
                } else {
                    log.warn("Unsupported task execution event status: {}, etlRunId: {}", event.getStatus(), event.getEtlRunId());
                }
                taskExecutionEventQueue.ack(event);
            } catch (Exception e) {
                log.error("Failed to consume task execution event, etlRunId: {}", event.getEtlRunId(), e);
            }
        }
    }

    private void notifySuccess(TaskExecutionEvent event) {
        try {
            topicTaskExecutedListener.onSuccess(event);
        } catch (Exception e) {
            log.warn("Failed to notify task success, etlRunId: {}", event.getEtlRunId(), e);
        }
    }

    private void notifyFailure(TaskExecutionEvent event) {
        try {
            topicTaskExecutedListener.onFailure(event);
        } catch (Exception e) {
            log.warn("Failed to notify task failure, etlRunId: {}", event.getEtlRunId(), e);
        }
    }

    private String defaultConsumerId() {
        try {
            return InetAddress.getLocalHost().getHostName() + "-" + UUID.randomUUID();
        } catch (Exception e) {
            return "web-server-" + UUID.randomUUID();
        }
    }
}
