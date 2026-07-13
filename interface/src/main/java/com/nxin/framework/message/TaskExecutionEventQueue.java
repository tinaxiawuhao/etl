package com.nxin.framework.message;

import java.time.Duration;
import java.util.List;

public interface TaskExecutionEventQueue {
    void publish(TaskExecutionEvent event);

    List<TaskExecutionEvent> poll(String consumerId, int limit);

    default List<TaskExecutionEvent> claimStale(String consumerId, Duration idleTime, int limit) {
        return List.of();
    }

    void ack(TaskExecutionEvent event);
}
