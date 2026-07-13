package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class FormPathSuggestionValidator implements AiSuggestionValidator {
    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null && item.getTargetPath() != null && !item.getTargetPath().isBlank()
                && context != null && !context.propertyPaths().isEmpty();
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        boolean exists = context.propertyPaths().stream()
                .map(property -> property.get("formJsonPath"))
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .anyMatch(path -> path.equals(item.getTargetPath()));
        if (!exists) {
            return AiSuggestionValidationResult.reject(
                    item,
                    "targetPath `" + item.getTargetPath() + "` 不在当前组件 form_schema 中"
            );
        }
        return AiSuggestionValidationResult.accept(item);
    }
}
