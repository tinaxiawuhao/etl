package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import com.nxin.framework.entity.basic.FieldMetadata;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class TargetFieldMappingSuggestionValidator implements AiSuggestionValidator {
    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null
                && context != null
                && propertyDeclaresTargetValidation(item.getTargetPath(), context.propertyPaths())
                && item.getValue() instanceof Collection<?>
                && !context.fields().isEmpty();
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        Set<String> targetFields = context.fields().stream()
                .map(FieldMetadata::getFieldName)
                .filter(name -> name != null && !name.isBlank())
                .map(this::normalizeIdentifier)
                .collect(Collectors.toSet());
        for (Object mapping : (Collection<?>) item.getValue()) {
            if (!(mapping instanceof Map<?, ?> map)) {
                return AiSuggestionValidationResult.reject(item, "字段映射必须是对象数组");
            }
            String target = stringValue(map.get("target"));
            if (target.isBlank()) {
                return AiSuggestionValidationResult.reject(item, "字段映射缺少目标字段 target");
            }
            if (!targetFields.contains(normalizeIdentifier(target))) {
                return AiSuggestionValidationResult.reject(item, "目标字段 `" + target + "` 不在目标表元数据中");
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

    private boolean propertyDeclaresTargetValidation(String targetPath, List<Map<String, Object>> propertyPaths) {
        Map<String, Object> property = propertyForPath(targetPath, propertyPaths);
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        Map<String, Object> ai = mapValue(firstPresent(constraints.get("x-ai"), constraints.get("xAi"), constraints.get("ai")));
        return booleanValue(firstPresent(
                ai.get("validateTargetFields"),
                ai.get("validate_target_fields"),
                ai.get("targetFieldValidation"),
                ai.get("target_field_validation")
        )) || stringList(firstPresent(
                ai.get("mappingValidation"),
                ai.get("mapping_validation"),
                constraints.get("mappingValidation"),
                constraints.get("mapping_validation")
        )).stream().anyMatch(value -> "target".equalsIgnoreCase(value) || "target_field".equalsIgnoreCase(value));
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
