package com.nxin.framework.service.ai.intent.contract;

import com.nxin.framework.service.ai.AiScopeResolver;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolMetadata;
import com.nxin.framework.service.ai.orchestration.AiTaskIntent;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AiIntentContractMapper {
    public AiIntentContract map(AiTaskIntent intent, AiToolContext context) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        if (intent != null) {
            inputs.putAll(intent.target());
            inputs.putAll(intent.constraints());
        }
        String domain = text(intent == null ? null : intent.capabilityDomain());
        Map<String, Object> outputTarget = new LinkedHashMap<>();
        if ("sql".equalsIgnoreCase(domain)) {
            outputTarget.put("resourceType", "sql");
        }
        if (intent != null && intent.targetPath() != null && !intent.targetPath().isBlank()) {
            outputTarget.put("path", intent.targetPath());
        }
        String scope = AiScopeResolver.scope(context);
        String operation = operation(intent);
        String artifact = artifact(intent, scope, operation);
        return new AiIntentContract(
                scope,
                subject(scope),
                domain,
                operation,
                artifact,
                inputs,
                outputTarget,
                intent == null ? 0.0 : intent.confidence(),
                intent == null ? "" : intent.reason()
        );
    }

    private String operation(AiTaskIntent intent) {
        if (intent == null) {
            return "unknown";
        }
        return AiToolMetadata.toContractOperation(intent.action());
    }

    private String artifact(AiTaskIntent intent, String scope, String operation) {
        String artifact = text(intent == null ? null : intent.expectedArtifact());
        if (AiScopeResolver.NODE.equals(scope)) {
            String defaultArtifact = AiToolMetadata.defaultNodeScopedArtifact(operation);
            if (!defaultArtifact.isBlank()) {
                return defaultArtifact;
            }
        }
        return artifact;
    }

    private String subject(String scope) {
        return AiScopeResolver.NODE.equals(scope) ? "current_node" : "flow";
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
