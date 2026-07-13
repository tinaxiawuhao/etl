package com.nxin.framework.service.ai.agent;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record AiAgentRequest(
        AiAgentScenario scenario,
        AiChatSession session,
        AiChatDtos.Chat chat,
        Map<String, Object> nodeContext,
        Map<String, Object> semanticState
) {
    public AiAgentRequest {
        nodeContext = immutableContext(nodeContext);
        semanticState = immutableContext(semanticState);
    }

    private static Map<String, Object> immutableContext(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }
}
