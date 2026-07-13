package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.capability.AiToolResult;
import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class AiResultValidationService {

    public AiResultValidation validate(AiExecutionPlan plan, AiToolResult result) {
        if (plan == null || !plan.executable()) {
            return AiResultValidation.invalid("没有可执行计划。");
        }
        if (result == null) {
            return AiResultValidation.invalid("工具没有返回结果。");
        }
        String expectedArtifact = normalized(plan.expectedArtifact());
        if ("node_form_suggestion".equals(expectedArtifact)) {
            return validateFormSuggestion(plan, result);
        }
        if ("text".equals(expectedArtifact)) {
            return result.type() == AiToolResult.Type.TEXT
                    ? AiResultValidation.ok()
                    : AiResultValidation.invalid("用户目标需要文本回答，但工具返回的不是文本结果。");
        }
        return AiResultValidation.ok();
    }

    private AiResultValidation validateFormSuggestion(AiExecutionPlan plan, AiToolResult result) {
        if (result.type() != AiToolResult.Type.FORM_SUGGESTION) {
            return AiResultValidation.invalid("用户目标需要可应用表单建议，但工具返回的不是表单建议。");
        }
        Map<String, Object> payload = result.payload() == null ? Map.of() : result.payload();
        Object rawSuggestions = payload.get("suggestions");
        if (!(rawSuggestions instanceof List<?> suggestions) || suggestions.isEmpty()) {
            String message = firstText(payload.get("clarificationMessage"), payload.get("explanation"), result.text());
            return AiResultValidation.invalid(message.isBlank() ? "表单建议为空，无法满足用户目标。" : message);
        }
        if (plan.targetPath().isBlank()) {
            return AiResultValidation.ok();
        }
        boolean matched = suggestions.stream()
                .map(this::targetPath)
                .anyMatch(path -> Objects.equals(plan.targetPath(), path));
        if (!matched) {
            return AiResultValidation.invalid("表单建议没有写入目标路径 `" + plan.targetPath() + "`。");
        }
        return AiResultValidation.ok();
    }

    private String targetPath(Object suggestion) {
        if (suggestion instanceof FormSuggestionResult.Item item) {
            return item.getTargetPath();
        }
        if (suggestion instanceof Map<?, ?> map) {
            Object value = map.get("targetPath");
            return value == null ? "" : String.valueOf(value);
        }
        return "";
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private String normalized(String value) {
        if (value == null) {
            return "";
        }
        String text = value.trim();
        if ("TEXT".equalsIgnoreCase(text)) {
            return "text";
        }
        if ("COMMAND".equalsIgnoreCase(text)) {
            return "command";
        }
        return text;
    }
}
