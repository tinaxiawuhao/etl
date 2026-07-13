package com.nxin.framework.service.task;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.nxin.framework.message.TaskExecutionEvent;
import com.nxin.framework.message.TaskExecutionEventQueue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RedisStreamTaskExecutionEventQueue implements TaskExecutionEventQueue {
    private final StringRedisTemplate redisTemplate;
    private final String streamKey;
    private final String group;

    public RedisStreamTaskExecutionEventQueue(
            StringRedisTemplate redisTemplate,
            @Value("${etl.task-execution.redis.stream-key:etl:task-execution-events}") String streamKey,
            @Value("${etl.task-execution.redis.group:web-server-task-execution}") String group) {
        this.redisTemplate = redisTemplate;
        this.streamKey = streamKey;
        this.group = group;
    }

    @Override
    public void publish(TaskExecutionEvent event) {
        // Web-server only consumes execution result events.
    }

    @Override
    public List<TaskExecutionEvent> poll(String consumerId, int limit) {
        if (!StringUtils.hasLength(consumerId) || limit <= 0) {
            return List.of();
        }
        ensureGroup();
        List<MapRecord<String, Object, Object>> records;
        try {
            records = redisTemplate.opsForStream().read(
                    Consumer.from(group, consumerId),
                    StreamReadOptions.empty().count(limit).block(Duration.ofMillis(100)),
                    StreamOffset.create(streamKey, ReadOffset.lastConsumed()));
        } catch (RedisSystemException e) {
            return List.of();
        }
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        return records.stream().map(this::event).toList();
    }

    @Override
    public List<TaskExecutionEvent> claimStale(String consumerId, Duration idleTime, int limit) {
        if (!StringUtils.hasLength(consumerId) || idleTime == null || limit <= 0) {
            return List.of();
        }
        ensureGroup();
        try {
            List<RecordId> ids = redisTemplate.opsForStream()
                    .pending(streamKey, group, Range.unbounded(), limit)
                    .stream()
                    .filter(message -> message.getElapsedTimeSinceLastDelivery().compareTo(idleTime) >= 0)
                    .map(PendingMessage::getId)
                    .toList();
            if (ids.isEmpty()) {
                return List.of();
            }
            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                    .claim(streamKey, group, consumerId, idleTime, ids.toArray(RecordId[]::new));
            if (records == null || records.isEmpty()) {
                return List.of();
            }
            return records.stream().map(this::event).toList();
        } catch (RedisSystemException e) {
            return List.of();
        }
    }

    @Override
    public void ack(TaskExecutionEvent event) {
        if (event == null || !StringUtils.hasLength(event.getMessageId())) {
            return;
        }
        redisTemplate.opsForStream().acknowledge(streamKey, group, event.getMessageId());
    }

    private void ensureGroup() {
        try {
            redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0-0"), group);
        } catch (RedisSystemException ignored) {
            // Existing group or an empty stream is fine.
        }
    }

    private TaskExecutionEvent event(MapRecord<String, Object, Object> record) {
        Map<Object, Object> value = record.getValue();
        TaskExecutionEvent event = new TaskExecutionEvent();
        event.setMessageId(record.getId().getValue());
        event.setEtlRunId(longValue(value.get("etlRunId")));
        event.setShellPublishId(longValue(value.get("shellPublishId")));
        event.setShellId(longValue(value.get("shellId")));
        event.setProjectId(longValue(value.get("projectId")));
        event.setStatus(stringValue(value.get("status")));
        event.setName(stringValue(value.get("name")));
        event.setLogChannelId(stringValue(value.get("logChannelId")));
        event.setInstanceId(stringValue(value.get("instanceId")));
        event.setMessage(stringValue(value.get("message")));
        event.setSteps(steps(value.get("steps")));
        event.setPublishTime(localDateTimeValue(value.get("publishTime")));
        return event;
    }

    private List<Map<String, Object>> steps(Object value) {
        String text = stringValue(value);
        if (!StringUtils.hasLength(text)) {
            return List.of();
        }
        JSONArray array = JSON.parseArray(text);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : array) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> step = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (entry.getKey() != null) {
                        step.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                }
                result.add(step);
            }
        }
        return result;
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long longValue(Object value) {
        if (value == null || !StringUtils.hasLength(String.valueOf(value))) {
            return null;
        }
        return Long.parseLong(String.valueOf(value));
    }

    private LocalDateTime localDateTimeValue(Object value) {
        if (value == null || !StringUtils.hasLength(String.valueOf(value))) {
            return null;
        }
        return LocalDateTime.parse(String.valueOf(value));
    }
}
