package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.capability.AiToolResult;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiClarificationService {

    public AiToolResult fromIntent(AiTaskIntent intent) {
        String question = intent == null || intent.missing().isEmpty()
                ? "请补充你想完成的目标或期望产物。"
                : "请补充：" + String.join("、", intent.missing());
        String reasonCode = reasonCode(intent);
        return clarification(question, intent == null ? "" : intent.reason(), reasonCode, Map.of(
                "intent", intent == null ? Map.of() : Map.of(
                        "taskKind", intent.taskKind(),
                        "action", intent.action(),
                        "expectedArtifact", intent.expectedArtifact(),
                        "targetPath", intent.targetPath()
                )
        ));
    }

    private String reasonCode(AiTaskIntent intent) {
        if (intent == null) {
            return "intent_missing";
        }
        if ("flow_edit_intent".equalsIgnoreCase(intent.expectedArtifact())) {
            return "flow_edit_ir_invalid";
        }
        if ("scope_forbidden".equalsIgnoreCase(String.valueOf(intent.constraints().get("scopeGuard")))) {
            return "scope_forbidden";
        }
        return "intent_missing";
    }

    public AiToolResult fromPlan(AiExecutionPlan plan) {
        return clarification(
                "当前目标没有匹配到可执行能力，请补充目标产物或当前组件上下文。",
                plan == null ? "" : plan.reason(),
                "capability_unmatched",
                Map.of()
        );
    }

    public AiToolResult fromValidation(AiResultValidation validation, AiExecutionPlan plan) {
        String question = validation == null || validation.reason().isBlank()
                ? "工具结果没有满足目标，请补充更明确的期望产物。"
                : validation.reason();
        return clarification(
                question,
                question,
                "result_invalid",
                pendingPlanPayload(plan)
        );
    }

    private AiToolResult clarification(String question,
                                       String reason,
                                       String reasonCode,
                                       Map<String, Object> extra) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "ask_clarification");
        payload.put("question", question);
        payload.put("reason", reason == null || reason.isBlank() ? question : reason);
        payload.put("reasonCode", reasonCode);
        payload.put("memoryType", reasonCode);
        payload.put("options", List.of());
        payload.putAll(extra == null ? Map.of() : extra);
        return AiToolResult.command(question, "ask_clarification", payload, null, null);
    }

    private Map<String, Object> pendingPlanPayload(AiExecutionPlan plan) {
        if (plan == null || !plan.executable()) {
            return Map.of();
        }
        Map<String, Object> pendingPlan = new LinkedHashMap<>();
        pendingPlan.put("toolName", plan.toolName());
        pendingPlan.put("arguments", plan.arguments());
        pendingPlan.put("expectedArtifact", plan.expectedArtifact());
        pendingPlan.put("targetPath", plan.targetPath());
        pendingPlan.put("confidence", plan.confidence());
        pendingPlan.put("reason", plan.reason());
        return Map.of(
                "pendingPlan", pendingPlan,
                "metadata", Map.of("pendingPlan", pendingPlan)
        );
    }
}
