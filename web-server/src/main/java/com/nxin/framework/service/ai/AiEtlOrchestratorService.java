package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.enums.AiEtlStage;
import com.nxin.framework.mapper.ai.AiChatSessionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AiEtlOrchestratorService {
    @Autowired
    private AiChatSessionMapper sessionMapper;
    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public record OrchestrationResult(AiEtlStage stage, Map<String, Object> context) {
    }

    public OrchestrationResult prepare(AiChatSession session, AiChatDtos.Chat request) {
        AiEtlStage stage = resolveStage(session, request);
        Map<String, Object> context = buildContext(session, request, stage);
        session.setOrchestrationStage(stage.name());
        session.setOrchestrationContext(serializeContext(context));
        session.setLastActiveTime(LocalDateTime.now());
        sessionMapper.updateById(session);
        return new OrchestrationResult(stage, context);
    }

    private AiEtlStage resolveStage(AiChatSession session, AiChatDtos.Chat request) {
        AiEtlStage requested = AiEtlStage.from(request.getOrchestrationStage());
        if (request.getOrchestrationStage() != null && !request.getOrchestrationStage().isBlank()
                && requested == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未知 AI 编排阶段");
        }
        if (requested != null) {
            return requested;
        }
        AiEtlStage current = AiEtlStage.from(session.getOrchestrationStage());
        return current == null ? AiEtlStage.PLAN_FLOW : current;
    }

    private Map<String, Object> buildContext(AiChatSession session, AiChatDtos.Chat request, AiEtlStage stage) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("stage", stage.name());
        context.put("requestId", request.getRequestId());
        context.put("shellId", session.getShellId());
        context.put("datasourceId", request.getDatasourceId());
        context.put("transparencyLevel", request.getTransparencyLevel());
        context.put("canvasSnapshotPresent", request.getCanvasSnapshot() != null && !request.getCanvasSnapshot().isBlank());
        if (request.getOrchestrationContext() != null && !request.getOrchestrationContext().isEmpty()) {
            context.put("payload", request.getOrchestrationContext());
        }
        return context;
    }

    private String serializeContext(Map<String, Object> context) {
        try {
            return objectMapper.writeValueAsString(context);
        } catch (JsonProcessingException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "AI 编排上下文不是有效 JSON", error);
        }
    }
}
