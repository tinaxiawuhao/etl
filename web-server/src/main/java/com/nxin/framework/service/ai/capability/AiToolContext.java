package com.nxin.framework.service.ai.capability;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;

import java.util.Map;

public record AiToolContext(
        AiChatSession session,
        AiChatDtos.Chat request,
        Map<String, Object> nodeContext,
        Map<String, Object> semanticState
) {
    public AiToolContext(AiChatSession session,
                         AiChatDtos.Chat request,
                         Map<String, Object> nodeContext) {
        this(session, request, nodeContext, Map.of());
    }

    public AiToolContext {
        nodeContext = nodeContext == null ? Map.of() : nodeContext;
        semanticState = semanticState == null ? Map.of() : semanticState;
    }
}
