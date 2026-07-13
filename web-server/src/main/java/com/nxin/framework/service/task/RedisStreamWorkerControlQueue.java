package com.nxin.framework.service.task;

import com.nxin.framework.message.WorkerControlMessage;
import com.nxin.framework.message.WorkerControlQueue;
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
public class RedisStreamWorkerControlQueue implements WorkerControlQueue {
    private final StringRedisTemplate redisTemplate;
    private final String streamPrefix;

    public RedisStreamWorkerControlQueue(
            StringRedisTemplate redisTemplate,
            @Value("${etl.worker-control.redis.stream-prefix:etl:worker-control:}") String streamPrefix) {
        this.redisTemplate = redisTemplate;
        this.streamPrefix = streamPrefix;
    }

    @Override
    public void publish(WorkerControlMessage message) {
        if (message == null || !StringUtils.hasLength(message.getWorkerId())) {
            return;
        }
        RecordId recordId = redisTemplate.opsForStream().add(controlStreamKey(message.getWorkerId()), payload(message));
        if (recordId != null) {
            message.setMessageId(recordId.getValue());
        }
    }

    @Override
    public List<WorkerControlMessage> poll(String workerId, int limit) {
        return List.of();
    }

    @Override
    public void ack(WorkerControlMessage message) {
        // Web-server only publishes control commands.
    }

    private String controlStreamKey(String workerId) {
        return streamPrefix + workerId;
    }

    private Map<String, String> payload(WorkerControlMessage message) {
        Map<String, String> payload = new HashMap<>();
        put(payload, "command", message.getCommand());
        put(payload, "workerId", message.getWorkerId());
        put(payload, "etlRunId", message.getEtlRunId());
        put(payload, "runningProcessId", message.getRunningProcessId());
        put(payload, "projectId", message.getProjectId());
        put(payload, "shellId", message.getShellId());
        put(payload, "shellPublishId", message.getShellPublishId());
        put(payload, "instanceId", message.getInstanceId());
        put(payload, "instanceName", message.getInstanceName());
        put(payload, "category", message.getCategory());
        put(payload, "publishTime", message.getPublishTime() == null ? LocalDateTime.now() : message.getPublishTime());
        return payload;
    }

    private void put(Map<String, String> payload, String key, Object value) {
        if (value != null && StringUtils.hasLength(String.valueOf(value))) {
            payload.put(key, String.valueOf(value));
        }
    }
}
