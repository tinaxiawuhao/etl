package com.nxin.framework.service.ai;

import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.service.ai.capability.AiToolContext;

import java.util.Map;
import java.util.Objects;

/**
 * 集中解析对话作用域（node / global），消除各 service 中重复的 isNodeScoped 逻辑。
 * 判定优先级：session.conversationScope=node → orchestrationContext.nodeScopedConversation=true → nodeContext 有 componentType。
 */
public final class AiScopeResolver {
    public static final String NODE = "node";
    public static final String GLOBAL = "global";

    private AiScopeResolver() {
    }

    public static boolean isNodeScoped(AiToolContext context) {
        if (context == null) {
            return false;
        }
        if (context.session() != null && isNodeSession(context.session())) {
            return true;
        }
        if (context.request() != null && isNodeScopedRequest(context.request())) {
            return true;
        }
        return hasNodeContext(context.nodeContext());
    }

    /**
     * 仅基于 session 和 request 判断是否为节点作用域，不考虑 nodeContext 合成。
     * 用于工具执行前的 scope 硬校验，防止全局 AI 通过合成 nodeContext 绕过 exposedInScope。
     */
    public static boolean isNodeScopedBySession(AiToolContext context) {
        if (context == null) {
            return false;
        }
        if (context.session() != null && isNodeSession(context.session())) {
            return true;
        }
        return context.request() != null && isNodeScopedRequest(context.request());
    }

    public static boolean isNodeScoped(AiChatDtos.Chat request) {
        return request != null && isNodeScopedRequest(request);
    }

    public static boolean isNodeSession(AiChatSession session) {
        return session != null && NODE.equalsIgnoreCase(
                Objects.toString(session.getConversationScope(), ""));
    }

    public static String scope(AiToolContext context) {
        return isNodeScoped(context) ? NODE : GLOBAL;
    }

    private static boolean isNodeScopedRequest(AiChatDtos.Chat request) {
        if (request.getOrchestrationContext() == null) {
            return false;
        }
        Object scoped = request.getOrchestrationContext().get("nodeScopedConversation");
        return Boolean.TRUE.equals(scoped) || "true".equalsIgnoreCase(Objects.toString(scoped, ""));
    }

    private static boolean hasNodeContext(Map<String, Object> nodeContext) {
        if (nodeContext == null || nodeContext.isEmpty()) {
            return false;
        }
        return hasText(nodeContext.get("componentType"))
                || hasText(nodeContext.get("componentName"))
                || hasText(nodeContext.get("nodeId"));
    }

    private static boolean hasText(Object value) {
        return value != null && !String.valueOf(value).trim().isBlank();
    }
}
