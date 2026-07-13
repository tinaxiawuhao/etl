package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class AiSuggestionValidationService {
    private final List<AiSuggestionValidator> validators;

    public AiSuggestionValidationService(@Autowired(required = false) List<AiSuggestionValidator> validators) {
        this.validators = validators == null ? List.of() : List.copyOf(validators);
    }

    public FormSuggestionResult validate(FormSuggestionResult result, AiSuggestionValidationContext context) {
        if (result == null || result.getSuggestions() == null || result.getSuggestions().isEmpty()) {
            return result;
        }
        List<FormSuggestionResult.Item> accepted = new ArrayList<>();
        List<String> rejectedReasons = new ArrayList<>();
        for (FormSuggestionResult.Item original : result.getSuggestions()) {
            FormSuggestionResult.Item current = original;
            boolean rejected = false;
            for (AiSuggestionValidator validator : validators) {
                if (!validator.supports(current, context)) {
                    continue;
                }
                AiSuggestionValidationResult validation = validator.validate(current, context);
                if (!validation.accepted()) {
                    rejectedReasons.add(nonBlank(validation.reason(), "建议未通过校验"));
                    rejected = true;
                    break;
                }
                current = validation.item() == null ? current : validation.item();
            }
            if (!rejected) {
                accepted.add(current);
            }
        }
        if (accepted.isEmpty()) {
            return FormSuggestionResult.empty(appendReasons(result.getExplanation(), rejectedReasons));
        }
        if (rejectedReasons.isEmpty()) {
            return new FormSuggestionResult(accepted, result.getExplanation(), result.getConfidence(), result.isHasMetadata());
        }
        return new FormSuggestionResult(
                accepted,
                appendReasons(result.getExplanation(), rejectedReasons),
                result.getConfidence(),
                result.isHasMetadata()
        );
    }

    private String appendReasons(String explanation, List<String> rejectedReasons) {
        String base = explanation == null ? "" : explanation.trim();
        List<String> distinct = rejectedReasons.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(reason -> !reason.isBlank())
                .distinct()
                .toList();
        if (distinct.isEmpty()) {
            return base;
        }
        String suffix = "AI 返回的部分配置建议未通过后端校验，已拦截：" + String.join("；", distinct);
        return base.isBlank() ? suffix : base + "\n" + suffix;
    }

    private String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
