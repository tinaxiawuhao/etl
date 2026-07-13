package com.nxin.framework.service.task;

import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class RedisStreamWorkerControlQueue implements WorkerControlQueue {
    private final StringRedisTemplate redisTemplate;
    private final String streamPrefix;
    private final String group;

    public RedisStreamWorkerControlQueue(
            StringRedisTemplate redisTemplate,
            @Value("${etl.worker-control.redis.stream-prefix:etl:worker-control:}") String streamPrefix,
            @Value("${etl.worker-control.redis.group:kettle-worker-control}") String group) {
        this.redisTemplate = redisTemplate;
        this.streamPrefix = streamPrefix;
        this.group = group;
    }

    @Override
    public void publish(WorkerControlMessage message) {
        // Worker only consumes control commands.
    }

    @Override
    public List<WorkerControlMessage> poll(String workerId, int limit) {
        if (!StringUtils.hasLength(workerId) || limit <= 0) {
            return List.of();
        }
        String streamKey = controlStreamKey(workerId);
        ensureGroup(streamKey);
        List<MapRecord<String, Object, Object>> records;
        try {
            records = redisTemplate.opsForStream().read(
                    Consumer.from(group, workerId),
                    StreamReadOptions.empty().count(limit).block(Duration.ofMillis(100)),
                    StreamOffset.create(streamKey, ReadOffset.lastConsumed()));
        } catch (RedisSystemException e) {
            return List.of();
        }
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        return records.stream().map(this::message).toList();
    }

    @Override
    public void ack(WorkerControlMessage message) {
        if (message == null || !StringUtils.hasLength(message.getWorkerId()) || !StringUtils.hasLength(message.getMessageId())) {
            return;
        }
        redisTemplate.opsForStream().acknowledge(controlStreamKey(message.getWorkerId()), group, message.getMessageId());
    }

    private void ensureGroup(String streamKey) {
        try {
            redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0-0"), group);
        } catch (RedisSystemException ignored) {
            // Existing group or an empty stream is fine.
        }
    }

    private String controlStreamKey(String workerId) {
        return streamPrefix + workerId;
    }

    private WorkerControlMessage message(MapRecord<String, Object, Object> record) {
        Map<Object, Object> value = record.getValue();
        WorkerControlMessage message = new WorkerControlMessage();
        message.setMessageId(record.getId().getValue());
        message.setCommand(stringValue(value.get("command")));
        message.setWorkerId(stringValue(value.get("workerId")));
        message.setEtlRunId(longValue(value.get("etlRunId")));
        message.setRunningProcessId(longValue(value.get("runningProcessId")));
        message.setProjectId(longValue(value.get("projectId")));
        message.setShellId(longValue(value.get("shellId")));
        message.setShellPublishId(longValue(value.get("shellPublishId")));
        message.setInstanceId(stringValue(value.get("instanceId")));
        message.setInstanceName(stringValue(value.get("instanceName")));
        message.setCategory(stringValue(value.get("category")));
        return message;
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
}
