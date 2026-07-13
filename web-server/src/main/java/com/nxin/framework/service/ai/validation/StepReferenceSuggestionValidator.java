package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class StepReferenceSuggestionValidator implements AiSuggestionValidator {
    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null
                && context != null
                && !context.stepReferences().isEmpty()
                && propertyDeclaresStepReferenceValidation(item.getTargetPath(), context.propertyPaths());
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        Set<String> knownSteps = context.stepReferences().stream()
                .filter(step -> step != null && !step.isBlank())
                .map(this::normalizeIdentifier)
                .collect(Collectors.toSet());
        for (String reference : references(item, context.propertyPaths())) {
            if (!knownSteps.contains(normalizeIdentifier(reference))) {
                return AiSuggestionValidationResult.reject(item, "步骤引用 `" + reference + "` 不在当前画布步骤中");
            }
        }
        return AiSuggestionValidationResult.accept(item);
    }

    private List<String> references(FormSuggestionResult.Item item, List<Map<String, Object>> propertyPaths) {
        Object value = item.getValue();
        List<String> keys = stepReferenceKeys(propertyForPath(item.getTargetPath(), propertyPaths));
        if (!keys.isEmpty()) {
            return mapCollectionReferences(value, keys);
        }
        String text = stringValue(value);
        return text.isBlank() ? List.of() : List.of(text);
    }

    private List<String> mapCollectionReferences(Object value, List<String> keys) {
        if (!(value instanceof Collection<?> collection)) {
            return List.of();
        }
        List<String> references = new ArrayList<>();
        for (Object item : collection) {
            if (item instanceof String text) {
                addIfPresent(references, text);
                continue;
            }
            if (item instanceof Map<?, ?> map) {
                for (String key : keys) {
                    addIfPresent(references, map.get(key));
                }
            }
        }
        return references;
    }

    private void addIfPresent(List<String> references, Object value) {
        String text = stringValue(value);
        if (!text.isBlank()) {
            references.add(text);
        }
    }

    private String normalizeIdentifier(String value) {
        return value.replace("`", "").replace("\"", "").trim().toLowerCase(Locale.ROOT);
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private boolean propertyDeclaresStepReferenceValidation(String targetPath, List<Map<String, Object>> propertyPaths) {
        Map<String, Object> property = propertyForPath(targetPath, propertyPaths);
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return booleanValue(firstPresent(
                ai.get("validateStepReference"),
                ai.get("validate_step_reference"),
                ai.get("stepReferenceValidation"),
                ai.get("step_reference_validation")
        )) || stringList(firstPresent(
                ai.get("referenceValidation"),
                ai.get("reference_validation"),
                constraints.get("referenceValidation"),
                constraints.get("reference_validation")
        )).stream().anyMatch(value -> "step".equalsIgnoreCase(value) || "step_reference".equalsIgnoreCase(value));
    }

    private List<String> stepReferenceKeys(Map<String, Object> property) {
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return stringList(firstPresent(
                ai.get("stepReferenceKeys"),
                ai.get("step_reference_keys"),
                ai.get("referenceValueKeys"),
                ai.get("reference_value_keys"),
                constraints.get("stepReferenceKeys"),
                constraints.get("step_reference_keys")
        ));
    }

    private Map<String, Object> propertyForPath(String targetPath, List<Map<String, Object>> propertyPaths) {
        if (targetPath == null || targetPath.isBlank() || propertyPaths == null) {
            return Map.of();
        }
        for (Map<String, Object> property : propertyPaths) {
            if (targetPath.equals(stringValue(property.get("formJsonPath")))) {
                return property;
            }
        }
        return Map.of();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return (Map<String, Object>) map;
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof Iterable<?> iterable)) {
            String text = stringValue(value);
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> result = new ArrayList<>();
        for (Object item : iterable) {
            String text = stringValue(item);
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result;
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
