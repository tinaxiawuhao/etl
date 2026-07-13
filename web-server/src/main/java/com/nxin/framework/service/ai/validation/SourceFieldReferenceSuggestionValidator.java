package com.nxin.framework.service.ai.validation;

import com.nxin.framework.dto.ai.FormSuggestionResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class SourceFieldReferenceSuggestionValidator implements AiSuggestionValidator {
    private static final String MODE_NONE = "none";
    private static final String MODE_SCALAR = "scalar";
    private static final String MODE_COLLECTION = "collection";
    private static final String MODE_AGGREGATE_LIST = "aggregate_list";
    private static final String MODE_BOOLEAN_EXPRESSION_TREE = "boolean_expression_tree";

    @Override
    public boolean supports(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        return item != null
                && context != null
                && !context.sourceFields().isEmpty()
                && !MODE_NONE.equals(fieldReferenceMode(item, context));
    }

    @Override
    public AiSuggestionValidationResult validate(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        Set<String> sourceFields = context.sourceFields().stream()
                .filter(name -> name != null && !name.isBlank())
                .map(this::normalizeIdentifier)
                .collect(Collectors.toSet());
        List<String> references = references(item, fieldReferenceMode(item, context));
        for (String reference : references) {
            if (!sourceFields.contains(normalizeIdentifier(reference))) {
                return AiSuggestionValidationResult.reject(item, "上游字段 `" + reference + "` 不在当前输入字段中");
            }
        }
        return AiSuggestionValidationResult.accept(item);
    }

    private List<String> references(FormSuggestionResult.Item item, String mode) {
        Object value = item.getValue();
        if (MODE_SCALAR.equals(mode)) {
            return stringValue(value).isBlank() ? List.of() : List.of(stringValue(value));
        }
        if (MODE_BOOLEAN_EXPRESSION_TREE.equals(mode)) {
            return filterConditionReferences(value);
        }
        if (MODE_AGGREGATE_LIST.equals(mode)) {
            return mapCollectionReferences(value, Set.of("subject", "valueField", "field"));
        }
        return mapCollectionReferences(value, Set.of("field", "name", "source"));
    }

    private String fieldReferenceMode(FormSuggestionResult.Item item, AiSuggestionValidationContext context) {
        Map<String, Object> property = propertyForPath(item.getTargetPath(), context.propertyPaths());
        Map<String, Object> constraints = mapValue(property.get("constraints"));
        String fieldKind = stringValue(firstNonBlank(
                constraints.get("fieldKind"),
                constraints.get("x-fieldKind"),
                constraints.get("kind")
        ));
        String referenceType = stringValue(firstNonBlank(
                constraints.get("referenceType"),
                constraints.get("fieldReference"),
                constraints.get("sourceFieldReference")
        ));
        if ("boolean_expression_tree".equals(fieldKind)) {
            return MODE_BOOLEAN_EXPRESSION_TREE;
        }
        if ("aggregate_field_list".equals(fieldKind)) {
            return MODE_AGGREGATE_LIST;
        }
        if ("source_field".equals(referenceType) || "source_field_list".equals(referenceType)) {
            return "scalar".equals(fieldKind) || "field".equals(fieldKind)
                    ? MODE_SCALAR
                    : MODE_COLLECTION;
        }
        return MODE_NONE;
    }

    @SuppressWarnings("unchecked")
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
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private List<String> filterConditionReferences(Object value) {
        List<String> references = new ArrayList<>();
        collectFilterReferences(value, references, new HashSet<>());
        return references;
    }

    private void collectFilterReferences(Object value, List<String> references, Set<Object> visited) {
        if (value == null || visited.contains(value)) {
            return;
        }
        visited.add(value);
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                collectFilterReferences(item, references, visited);
            }
            return;
        }
        if (!(value instanceof Map<?, ?> map)) {
            return;
        }
        Object config = map.get("config");
        if (config instanceof Map<?, ?> configMap) {
            addIfPresent(references, configMap.get("leftValuename"));
            addIfPresent(references, configMap.get("rightValuename"));
        } else {
            addIfPresent(references, firstNonBlank(map.get("field"), map.get("leftValuename"), map.get("source")));
            addIfPresent(references, map.get("rightValuename"));
            addIfPresent(references, map.get("rightField"));
        }
        collectFilterReferences(map.get("children"), references, visited);
    }

    private List<String> mapCollectionReferences(Object value, Set<String> keys) {
        if (!(value instanceof Collection<?> collection)) {
            return List.of();
        }
        List<String> references = new ArrayList<>();
        for (Object item : collection) {
            if (item instanceof String text) {
                addIfPresent(references, text);
                continue;
            }
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            for (String key : keys) {
                addIfPresent(references, map.get(key));
            }
        }
        return references;
    }

    private Object firstNonBlank(Object... values) {
        for (Object value : values) {
            if (!stringValue(value).isBlank()) {
                return value;
            }
        }
        return null;
    }

    private void addIfPresent(List<String> references, Object value) {
        String text = stringValue(value);
        if (!text.isBlank()) {
            references.add(text);
        }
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

}
