package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;

public interface AiSuggestionValidator {
    boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context);

    AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context);
}
