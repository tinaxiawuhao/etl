package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiIrAuditRecord;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.mapper.ai.AiIrAuditRecordMapper;
import com.nxin.framework.service.ai.capability.AiToolContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class AiIrAuditTrailService {
    private static final int MAX_RECORDS = 200;
    private final ArrayDeque<Map<String, Object>> records = new ArrayDeque<>();
    private final Map<String, Long> lastRecordIdByTraceId = new HashMap<>();
    @Autowired(required = false)
    private AiIrAuditRecordMapper auditRecordMapper;
    @Autowired(required = false)
    private ObjectMapper objectMapper;

    public synchronized void record(AiToolContext context,
                                    String toolName,
                                    String artifactType,
                                    Map<String, Object> artifact) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("artifactType", artifactType == null ? "" : artifactType);
        record.put("toolName", toolName == null ? "" : toolName);
        record.put("requestId", requestId(context));
        record.put("sessionId", sessionId(context));
        record.put("shellId", shellId(context));
        String traceId = traceId(context);
        record.put("traceId", traceId);
        record.put("parentRecordId", parentRecordId(traceId));
        record.put("artifact", artifact == null ? Map.of() : new LinkedHashMap<>(artifact));
        record.put("createdAt", Instant.now().toString());
        records.addLast(record);
        while (records.size() > MAX_RECORDS) {
            records.removeFirst();
        }
        Long persistedId = persist(record);
        if (persistedId != null && !traceId.isBlank()) {
            lastRecordIdByTraceId.put(traceId, persistedId);
        }
    }

    public synchronized List<Map<String, Object>> snapshot() {
        return new ArrayList<>(records);
    }

    private String requestId(AiToolContext context) {
        AiChatDtos.Chat request = context == null ? null : context.request();
        return request == null || request.getRequestId() == null ? "" : request.getRequestId();
    }

    private Long sessionId(AiToolContext context) {
        AiChatSession session = context == null ? null : context.session();
        return session == null ? null : session.getId();
    }

    private Long shellId(AiToolContext context) {
        AiChatSession session = context == null ? null : context.session();
        return session == null ? null : session.getShellId();
    }

    private String traceId(AiToolContext context) {
        String requestId = requestId(context);
        if (requestId != null && !requestId.isBlank()) {
            return requestId;
        }
        Long sessionId = sessionId(context);
        if (sessionId != null) {
            return "session-" + sessionId;
        }
        return "";
    }

    private Long parentRecordId(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            return null;
        }
        return lastRecordIdByTraceId.get(traceId);
    }

    private Long persist(Map<String, Object> record) {
        if (auditRecordMapper == null) {
            return null;
        }
        try {
            AiIrAuditRecord entity = new AiIrAuditRecord();
            entity.setRequestId(stringValue(record.get("requestId")));
            entity.setSessionId(longValue(record.get("sessionId")));
            entity.setShellId(longValue(record.get("shellId")));
            entity.setToolName(stringValue(record.get("toolName")));
            entity.setArtifactType(stringValue(record.get("artifactType")));
            entity.setArtifactJson(toJson(record.get("artifact")));
            entity.setStatus("completed");
            entity.setTraceId(stringValue(record.get("traceId")));
            entity.setParentRecordId(longValue(record.get("parentRecordId")));
            auditRecordMapper.insert(entity);
            return entity.getId();
        } catch (RuntimeException error) {
            log.warn("AI IR审计记录写入数据库失败 requestId={}, artifactType={}",
                    record.get("requestId"), record.get("artifactType"), error);
            return null;
        }
    }

    private String toJson(Object value) {
        if (objectMapper == null) {
            return String.valueOf(value == null ? Map.of() : value);
        }
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException error) {
            return String.valueOf(value == null ? Map.of() : value);
        }
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long longValue(Object value) {
        if (value instanceof Long longValue) {
            return longValue;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null && !String.valueOf(value).isBlank()) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
