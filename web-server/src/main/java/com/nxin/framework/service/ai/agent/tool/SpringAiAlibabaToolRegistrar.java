package com.nxin.framework.service.ai.agent.tool;

import com.nxin.framework.service.ai.agent.AiAgentPolicy;
import com.nxin.framework.service.ai.agent.AiAgentPolicyService;
import com.nxin.framework.service.ai.agent.AiAgentRequest;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SpringAiAlibabaToolRegistrar {
    private static final Logger log = LoggerFactory.getLogger(SpringAiAlibabaToolRegistrar.class);
    private final AiCapabilityToolBridge bridge;
    private final AiAgentPolicyService policyService;

    public SpringAiAlibabaToolRegistrar(AiCapabilityToolBridge bridge, AiAgentPolicyService policyService) {
        this.bridge = bridge;
        this.policyService = policyService;
    }

    public List<ToolCallback> toolCallbacks(AiAgentRequest request) {
        long policyStart = System.currentTimeMillis();
        AiAgentPolicy policy = policyService.policyFor(request);
        long definitionsStart = System.currentTimeMillis();
        List<AiToolDefinition> definitions = bridge.definitions(request);
        long filterStart = System.currentTimeMillis();
        List<String> allowedTools = policy.allowedTools();
        List<AiToolDefinition> allowedDefinitions = definitions.stream()
                .filter(definition -> allowedTools.contains(definition.name()))
                .toList();
        long callbackStart = System.currentTimeMillis();
        List<ToolCallback> callbacks = allowedDefinitions.stream()
                .map(definition -> bridge.toToolCallback(request, definition, policy.maxObservationChars()))
                .toList();
        log.info("Spring AI Alibaba ToolRegistrar timing requestId={}, policyMs={}, definitionsMs={}, filterMs={}, callbackBuildMs={}, totalMs={}",
                request == null || request.chat() == null ? null : request.chat().getRequestId(),
                definitionsStart - policyStart,
                filterStart - definitionsStart,
                callbackStart - filterStart,
                System.currentTimeMillis() - callbackStart,
                System.currentTimeMillis() - policyStart);
        return callbacks;
    }

    public List<AiToolDefinition> definitions(AiAgentRequest request) {
        AiAgentPolicy policy = policyService.policyFor(request);
        return bridge.definitions(request).stream()
                .filter(definition -> policy.allowedTools().contains(definition.name()))
                .toList();
    }

    public AiCapabilityToolBridge bridge() {
        return bridge;
    }

    public void clearLastResult(AiAgentRequest request) {
        bridge.clearLastResult(request);
    }

    public java.util.Optional<com.nxin.framework.service.ai.capability.AiToolResult> lastResult(AiAgentRequest request) {
        return bridge.lastResult(request);
    }
}
