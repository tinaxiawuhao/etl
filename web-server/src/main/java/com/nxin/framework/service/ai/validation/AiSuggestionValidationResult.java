package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;

public record AiSuggestionValidationResult(
        boolean accepted,
        FormSuggestionResult.Item item,
        String reason
) {
    public static AiSuggestionValidationResult accept(FormSuggestionResult.Item item) {
        return new AiSuggestionValidationResult(true, item, "");
    }

    public static AiSuggestionValidationResult reject(FormSuggestionResult.Item item, String reason) {
        return new AiSuggestionValidationResult(false, item, reason);
    }
}
