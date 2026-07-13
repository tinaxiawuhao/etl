package com.nxin.framework.service.ai.agent.runtime;

import com.alibaba.cloud.ai.graph.agent.Builder;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.nxin.framework.service.ai.agent.AiAgentRequest;
import com.nxin.framework.service.ai.agent.AiAgentResult;
import com.nxin.framework.service.ai.agent.AiAgentRuntime;
import com.nxin.framework.service.ai.agent.AiAgentTraceService;
import com.nxin.framework.service.ai.agent.tool.SpringAiAlibabaToolRegistrar;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SpringAiAlibabaAgentRuntime implements AiAgentRuntime {
    private static final Logger log = LoggerFactory.getLogger(SpringAiAlibabaAgentRuntime.class);
    private final SpringAiAlibabaToolRegistrar toolRegistrar;
    private final AiAgentTraceService traceService;
    private final SpringAiAlibabaReactAgentExecutor reactAgentExecutor;

    public SpringAiAlibabaAgentRuntime(SpringAiAlibabaToolRegistrar toolRegistrar,
                                       AiAgentTraceService traceService,
                                       List<SpringAiAlibabaReactAgentExecutor> reactAgentExecutors) {
        this.toolRegistrar = toolRegistrar;
        this.traceService = traceService;
        this.reactAgentExecutor = reactAgentExecutors == null || reactAgentExecutors.isEmpty()
                ? null
                : reactAgentExecutors.get(0);
    }

    @Override
    public AiAgentResult run(AiAgentRequest request) {
        if (request == null) {
            return AiAgentResult.skipped("empty_request");
        }
        long registrationStart = System.currentTimeMillis();
        List<ToolCallback> callbacks = toolRegistrar.toolCallbacks(request);
        log.info("Spring AI Alibaba Agent timing requestId={}, stage=tool_registration, elapsedMs={}",
                request.chat() == null ? null : request.chat().getRequestId(),
                System.currentTimeMillis() - registrationStart);
        log.info("Spring AI Alibaba Agent tools exposed requestId={}, scenario={}, tools={}",
                request.chat() == null ? null : request.chat().getRequestId(),
                request.scenario(),
                callbacks.stream().map(callback -> callback.getToolDefinition().name()).toList());
        if (callbacks.isEmpty()) {
            traceService.record(request, "FINAL", null, "no_allowed_tools");
            return AiAgentResult.skipped("no_allowed_tools");
        }
        traceService.record(request, "THINK", null, "spring_ai_alibaba_runtime_selected");
        toolRegistrar.clearLastResult(request);
        long reactStart = System.currentTimeMillis();
        AiAgentResult agentResult = runReactAgent(request, callbacks);
        log.info("Spring AI Alibaba Agent timing requestId={}, stage=react_agent, elapsedMs={}",
                request.chat() == null ? null : request.chat().getRequestId(),
                System.currentTimeMillis() - reactStart);
        AiToolResult toolResult = toolRegistrar.lastResult(request).orElse(null);
        if (toolResult != null) {
            traceService.record(request, "FINAL", null, "tool_result");
            return AiAgentResult.handled(toolResult, "tool_result");
        }
        String stopReason = agentResult == null || agentResult.stopReason() == null || agentResult.stopReason().isBlank()
                ? "react_agent_no_tool_result"
                : agentResult.stopReason();
        traceService.record(request, "FINAL", null, stopReason);
        return AiAgentResult.skipped(stopReason);
    }

    private AiAgentResult runReactAgent(AiAgentRequest request, List<ToolCallback> callbacks) {
        if (reactAgentExecutor == null) {
            return AiAgentResult.skipped("react_agent_executor_unavailable");
        }
        AiAgentResult result = reactAgentExecutor.run(request, callbacks);
        if (result == null) {
            return AiAgentResult.skipped("react_agent_executor_empty_result");
        }
        if (!result.handled()) {
            traceService.record(request, "OBSERVE", null, result.stopReason());
        }
        return result;
    }

    public List<AiToolDefinition> definitions(AiAgentRequest request) {
        return toolRegistrar.definitions(request);
    }

    Builder springAiAlibabaReactAgentBuilder() {
        return ReactAgent.builder();
    }
}
