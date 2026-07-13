package com.nxin.framework.service.ai.intent.contract;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AiScopePolicy {
    public AiIntentContract apply(AiIntentContract contract) {
        if (contract == null) {
            return null;
        }
        if (contract.nodeScoped()
                && "flow".equalsIgnoreCase(contract.domain())
                && ("flow_edit_intent".equalsIgnoreCase(contract.artifact())
                || "canvas_patch".equalsIgnoreCase(contract.artifact()))) {
            Map<String, Object> inputs = new LinkedHashMap<>(contract.inputs());
            inputs.put("scopeGuard", "node_flow_proposal_only");
            inputs.put("proposal", contract.inputs());
            return new AiIntentContract(
                    contract.scope(),
                    "flow",
                    "flow",
                    "propose_flow_change",
                    "text",
                    inputs,
                    Map.of(),
                    contract.confidence(),
                    "节点 AI 不能直接执行流程图修改，已降级为建议。"
            );
        }
        return contract;
    }
}
