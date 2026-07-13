package com.nxin.framework.service.ai.agent;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class AiAgentTraceService {
    private final List<Step> steps = new CopyOnWriteArrayList<>();

    public void record(AiAgentRequest request, String stepType, String toolName, String summary) {
        steps.add(new Step(
                request == null || request.chat() == null ? null : request.chat().getRequestId(),
                stepType,
                toolName,
                summary,
                LocalDateTime.now()
        ));
    }

    public List<Step> steps() {
        return List.copyOf(steps);
    }

    public record Step(
            String requestId,
            String stepType,
            String toolName,
            String summary,
            LocalDateTime createTime
    ) {
    }
}
