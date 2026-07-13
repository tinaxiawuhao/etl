package com.nxin.framework.service.ai.agent.runtime;

import com.nxin.framework.service.ai.agent.AiAgentRequest;
import com.nxin.framework.service.ai.agent.AiAgentResult;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;

public interface SpringAiAlibabaReactAgentExecutor {
    AiAgentResult run(AiAgentRequest request, List<ToolCallback> toolCallbacks);
}
