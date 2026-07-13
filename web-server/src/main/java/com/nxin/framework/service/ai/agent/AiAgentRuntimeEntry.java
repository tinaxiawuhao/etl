package com.nxin.framework.service.ai.agent;

import org.springframework.stereotype.Service;

@Service
public class AiAgentRuntimeEntry implements AiAgentEntry {
    private final AiAgentRuntime runtime;

    public AiAgentRuntimeEntry(AiAgentRuntime runtime) {
        this.runtime = runtime;
    }

    @Override
    public AiAgentResult run(AiAgentRequest request) {
        if (runtime == null || request == null) {
            return AiAgentResult.skipped("agent_runtime_unavailable");
        }
        return runtime.run(request);
    }
}
