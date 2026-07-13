package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class SourceFieldMappingSuggestionValidator implements AiSuggestionValidator {
    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null
                && context != null
                && propertyDeclaresSourceValidation(item.getTargetPath(), context.propertyPaths())
                && item.getValue() instanceof Collection<?>
                && !context.sourceFields().isEmpty();
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        Set<String> sourceFields = context.sourceFields().stream()
                .filter(name -> name != null && !name.isBlank())
                .map(this::normalizeIdentifier)
                .collect(Collectors.toSet());
        for (Object mapping : (Collection<?>) item.getValue()) {
            if (!(mapping instanceof Map<?, ?> map)) {
                return AiSuggestionValidationResult.reject(item, "字段映射必须是对象数组");
            }
            String source = stringValue(map.get("source"));
            if (source.isBlank()) {
                return AiSuggestionValidationResult.reject(item, "字段映射缺少上游字段 source");
            }
            if (!sourceFields.contains(normalizeIdentifier(source))) {
                return AiSuggestionValidationResult.reject(item, "上游字段 `" + source + "` 不在当前输入字段中");
            }
        }
        return AiSuggestionValidationResult.accept(item);
    }

    private String normalizeIdentifier(String value) {
        String text = value.replace("`", "").replace("\"", "").trim();
        int dot = text.lastIndexOf('.');
        if (dot >= 0 && dot < text.length() - 1) {
            text = text.substring(dot + 1);
        }
        return text.toLowerCase(Locale.ROOT);
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private boolean propertyDeclaresSourceValidation(String targetPath, List<Map<String, Object>> propertyPaths) {
        Map<String, Object> property = propertyForPath(targetPath, propertyPaths);
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return booleanValue(firstPresent(
                ai.get("validateSourceFields"),
                ai.get("validate_source_fields"),
                ai.get("sourceFieldValidation"),
                ai.get("source_field_validation")
        )) || stringList(firstPresent(
                ai.get("mappingValidation"),
                ai.get("mapping_validation"),
                constraints.get("mappingValidation"),
                constraints.get("mapping_validation")
        )).stream().anyMatch(value -> "source".equalsIgnoreCase(value) || "source_field".equalsIgnoreCase(value));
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
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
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
