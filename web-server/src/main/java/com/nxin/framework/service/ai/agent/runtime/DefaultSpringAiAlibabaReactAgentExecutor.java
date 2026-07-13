package com.nxin.framework.service.ai.agent.runtime;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.toolcalllimit.ToolCallLimitHook;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.service.ai.agent.AiAgentPolicy;
import com.nxin.framework.service.ai.agent.AiAgentPolicyService;
import com.nxin.framework.service.ai.agent.AiAgentRequest;
import com.nxin.framework.service.ai.agent.AiAgentResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DefaultSpringAiAlibabaReactAgentExecutor implements SpringAiAlibabaReactAgentExecutor {
    private static final Logger log = LoggerFactory.getLogger(DefaultSpringAiAlibabaReactAgentExecutor.class);
    private final ObjectProvider<ChatModel> chatModelProvider;
    private final ObjectMapper objectMapper;
    private final AiAgentPolicyService policyService;

    public DefaultSpringAiAlibabaReactAgentExecutor(ObjectProvider<ChatModel> chatModelProvider,
                                                   ObjectMapper objectMapper,
                                                   AiAgentPolicyService policyService) {
        this.chatModelProvider = chatModelProvider;
        this.objectMapper = objectMapper;
        this.policyService = policyService;
    }

    @Override
    public AiAgentResult run(AiAgentRequest request, List<ToolCallback> toolCallbacks) {
        if (request == null || request.chat() == null || toolCallbacks == null || toolCallbacks.isEmpty()) {
            return AiAgentResult.skipped("react_agent_unavailable");
        }
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        if (chatModel == null) {
            log.warn("ReactAgent ChatModel unavailable requestId={}", request.chat().getRequestId());
            return AiAgentResult.skipped("react_agent_chat_model_unavailable");
        }
        ReactAgent agent = ReactAgent.builder()
                .name(agentName(request))
                .model(chatModel)
                .tools(toolCallbacks)
                .instruction(instruction(request))
                .releaseThread(true)
                .hooks(toolCallLimitHook(request))
                .build();
        try {
            AssistantMessage message = agent.call(request.chat().getMessage());
            String text = message == null ? "" : message.getText();
            if (text == null || text.isBlank()) {
                log.info("ReactAgent returned empty response requestId={}", request.chat().getRequestId());
                return AiAgentResult.skipped("react_agent_empty_response");
            }
            log.info("ReactAgent returned text without tool result requestId={}, textLength={}",
                    request.chat().getRequestId(), text.length());
            return AiAgentResult.skipped("react_agent_text_only");
        } catch (Exception error) {
            log.warn("ReactAgent execution failed requestId={}, error={}",
                    request.chat().getRequestId(), error.toString());
            return AiAgentResult.skipped("react_agent_error:" + error.getClass().getSimpleName());
        }
    }

    private String agentName(AiAgentRequest request) {
        return request.scenario() == null ? "nxin-agent" : "nxin-" + request.scenario().name().toLowerCase();
    }

    private ToolCallLimitHook toolCallLimitHook(AiAgentRequest request) {
        AiAgentPolicy policy = policyService == null ? null : policyService.policyFor(request);
        int maxToolCalls = policy == null ? 1 : policy.maxToolCalls();
        return ToolCallLimitHook.builder()
                .runLimit(Math.max(1, maxToolCalls))
                .exitBehavior(ToolCallLimitHook.ExitBehavior.END)
                .build();
    }

    private String instruction(AiAgentRequest request) {
        return """
                你是 Nxin ETL 节点配置 Agent。只能通过工具读取事实或返回建议，不直接修改数据库、画布、表单。
                仅处理当前节点；其他节点只作上下文。需要表、字段、SQL、映射等事实时先用 metadata 工具。
                用户问字段清单、配置项含义或组件用法时用 schema.describe_form。
                用户表达复杂 PDI 业务语义时可用 pdi.render_intent；需要具体表单补丁时用 form/sql 工具。
                工具返回 stop=true 或已产生可应用建议后，立即结束，不再总结。
                不要输出工具调用前的过程说明；信息不足时说明缺什么。
                
                上下文 JSON：
                """ + compactContext(request);
    }

    private String compactContext(AiAgentRequest request) {
        try {
            String json = objectMapper.writeValueAsString(java.util.Map.of(
                    "componentType", request.session() == null ? "" : nullToEmpty(request.session().getComponentType()),
                    "componentName", request.session() == null ? "" : nullToEmpty(request.session().getComponentName()),
                    "nodeContext", request.nodeContext(),
                    "semanticState", request.semanticState()
            ));
            return json.length() > 6000 ? json.substring(0, 6000) + "..." : json;
        } catch (JsonProcessingException error) {
            return "{}";
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
