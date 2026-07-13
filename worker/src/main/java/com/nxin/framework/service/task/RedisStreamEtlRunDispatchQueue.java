package com.nxin.framework.service.task;

import com.nxin.framework.message.EtlRunDispatchMessage;
import com.nxin.framework.message.EtlRunDispatchQueue;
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
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RedisStreamEtlRunDispatchQueue implements EtlRunDispatchQueue {
    private final StringRedisTemplate redisTemplate;
    private final String streamKey;
    private final String group;
    private final String retryStreamKey;
    private final String deadLetterStreamKey;

    public RedisStreamEtlRunDispatchQueue(
            StringRedisTemplate redisTemplate,
            @Value("${etl.dispatch.redis.stream-key:etl:run:dispatch}") String streamKey,
            @Value("${etl.dispatch.redis.group:kettle-workers}") String group,
            @Value("${etl.dispatch.redis.retry-stream-key:etl:run:dispatch:retry}") String retryStreamKey,
            @Value("${etl.dispatch.redis.dead-letter-stream-key:etl:run:dispatch:dead}") String deadLetterStreamKey) {
        this.redisTemplate = redisTemplate;
        this.streamKey = streamKey;
        this.group = group;
        this.retryStreamKey = retryStreamKey;
        this.deadLetterStreamKey = deadLetterStreamKey;
    }

    @Override
    public void publish(EtlRunDispatchMessage message) {
        if (message == null || message.getEtlRunId() == null) {
            return;
        }
        RecordId recordId = redisTemplate.opsForStream().add(streamKey, payload(message, null));
        if (recordId != null) {
            message.setMessageId(recordId.getValue());
        }
    }

    @Override
    public List<EtlRunDispatchMessage> poll(String workerId, int limit) {
        if (!StringUtils.hasLength(workerId) || limit <= 0) {
            return List.of();
        }
        ensureGroup();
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
    public List<EtlRunDispatchMessage> claimStale(String workerId, Duration idleTime, int limit) {
        if (!StringUtils.hasLength(workerId) || idleTime == null || limit <= 0) {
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
                    .claim(streamKey, group, workerId, idleTime, ids.toArray(RecordId[]::new));
            if (records == null || records.isEmpty()) {
                return List.of();
            }
            return records.stream().map(this::message).toList();
        } catch (RedisSystemException e) {
            return List.of();
        }
    }

    @Override
    public void ack(EtlRunDispatchMessage message) {
        if (message == null || !StringUtils.hasLength(message.getMessageId())) {
            return;
        }
        redisTemplate.opsForStream().acknowledge(streamKey, group, message.getMessageId());
    }

    @Override
    public void retry(EtlRunDispatchMessage message, String reason) {
        if (message == null) {
            return;
        }
        redisTemplate.opsForStream().add(retryStreamKey, payload(message, reason));
        ack(message);
    }

    @Override
    public void deadLetter(EtlRunDispatchMessage message, String reason) {
        if (message == null) {
            return;
        }
        redisTemplate.opsForStream().add(deadLetterStreamKey, payload(message, reason));
        ack(message);
    }

    private void ensureGroup() {
        try {
            redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0-0"), group);
        } catch (RedisSystemException ignored) {
            // Existing group or an empty stream is fine; publish/compensation will create records.
        }
    }

    private Map<String, String> payload(EtlRunDispatchMessage message, String reason) {
        Map<String, String> payload = new HashMap<>();
        payload.put("etlRunId", String.valueOf(message.getEtlRunId()));
        if (StringUtils.hasLength(message.getRunType())) {
            payload.put("runType", message.getRunType());
        }
        if (message.getRetryCount() != null) {
            payload.put("retryCount", String.valueOf(message.getRetryCount()));
        }
        if (message.getAttachmentOrDownloadDirList() != null && !message.getAttachmentOrDownloadDirList().isEmpty()) {
            payload.put("attachmentOrDownloadDirList", String.join("\n", message.getAttachmentOrDownloadDirList()));
        }
        payload.put("publishTime", String.valueOf(message.getPublishTime() == null ? LocalDateTime.now() : message.getPublishTime()));
        if (StringUtils.hasLength(reason)) {
            payload.put("reason", reason);
        }
        return payload;
    }

    private EtlRunDispatchMessage message(MapRecord<String, Object, Object> record) {
        EtlRunDispatchMessage message = new EtlRunDispatchMessage();
        message.setMessageId(record.getId().getValue());
        Object etlRunId = record.getValue().get("etlRunId");
        if (etlRunId != null) {
            message.setEtlRunId(Long.parseLong(String.valueOf(etlRunId)));
        }
        Object runType = record.getValue().get("runType");
        if (runType != null) {
            message.setRunType(String.valueOf(runType));
        }
        Object retryCount = record.getValue().get("retryCount");
        if (retryCount != null) {
            message.setRetryCount(Integer.parseInt(String.valueOf(retryCount)));
        }
        Object attachmentOrDownloadDirList = record.getValue().get("attachmentOrDownloadDirList");
        if (attachmentOrDownloadDirList != null && StringUtils.hasLength(String.valueOf(attachmentOrDownloadDirList))) {
            message.setAttachmentOrDownloadDirList(Arrays.stream(String.valueOf(attachmentOrDownloadDirList).split("\\R"))
                    .filter(StringUtils::hasLength)
                    .toList());
        }
        return message;
    }
}
