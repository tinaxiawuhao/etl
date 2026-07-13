package com.nxin.framework.service.task;

import com.alibaba.fastjson.JSON;
import com.nxin.framework.message.TaskExecutionEvent;
import com.nxin.framework.message.TaskExecutionEventQueue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RedisStreamTaskExecutionEventQueue implements TaskExecutionEventQueue {
    private final StringRedisTemplate redisTemplate;
    private final String streamKey;

    public RedisStreamTaskExecutionEventQueue(
            StringRedisTemplate redisTemplate,
            @Value("${etl.task-execution.redis.stream-key:etl:task-execution-events}") String streamKey) {
        this.redisTemplate = redisTemplate;
        this.streamKey = streamKey;
    }

    @Override
    public void publish(TaskExecutionEvent event) {
        if (event == null || event.getEtlRunId() == null || !StringUtils.hasLength(event.getStatus())) {
            return;
        }
        RecordId recordId = redisTemplate.opsForStream().add(streamKey, payload(event));
        if (recordId != null) {
            event.setMessageId(recordId.getValue());
        }
    }

    @Override
    public List<TaskExecutionEvent> poll(String consumerId, int limit) {
        return List.of();
    }

    @Override
    public void ack(TaskExecutionEvent event) {
        // Worker only publishes execution result events.
    }

    private Map<String, String> payload(TaskExecutionEvent event) {
        Map<String, String> payload = new HashMap<>();
        put(payload, "etlRunId", event.getEtlRunId());
        put(payload, "shellPublishId", event.getShellPublishId());
        put(payload, "shellId", event.getShellId());
        put(payload, "projectId", event.getProjectId());
        put(payload, "status", event.getStatus());
        put(payload, "name", event.getName());
        put(payload, "logChannelId", event.getLogChannelId());
        put(payload, "instanceId", event.getInstanceId());
        put(payload, "message", event.getMessage());
        put(payload, "steps", JSON.toJSONString(event.getSteps() == null ? List.of() : event.getSteps()));
        put(payload, "publishTime", event.getPublishTime() == null ? LocalDateTime.now() : event.getPublishTime());
        return payload;
    }

    private void put(Map<String, String> payload, String key, Object value) {
        if (value != null && StringUtils.hasLength(String.valueOf(value))) {
            payload.put(key, String.valueOf(value));
        }
    }
}
