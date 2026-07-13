package com.nxin.framework.service.ai.ir;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class NodeSemanticIrSchemaRegistry {
    private final AiIrValidator baseValidator = new AiIrValidator();

    public NodeSemanticIrSchema schemaFor(Map<String, Object> nodeConfigPlan) {
        Map<String, Object> plan = mapValue(nodeConfigPlan);
        Map<String, Object> schema = mapValue(firstPresent(
                plan.get("semanticIrSchema"),
                plan.get("semantic_ir_schema"),
                plan.get("irSchema"),
                plan.get("ir_schema")
        ));
        return new NodeSemanticIrSchema(
                firstText(schema.get("schemaVersion"), schema.get("schema_version"), plan.get("schemaVersion"), plan.get("schema_version")),
                firstText(schema.get("intentType"), plan.get("intentType"), plan.get("intent_type"), plan.get("action")),
                distinct(concat(
                        requiredKeysFromSection(schema.get("payload")),
                        stringList(firstPresent(
                        schema.get("requiredPayloadKeys"),
                        schema.get("required_payload_keys"),
                        schema.get("requiredPayload"),
                        schema.get("required_payload"),
                        plan.get("requiredPayloadKeys"),
                        plan.get("required_payload_keys"),
                        plan.get("requiredPayload"),
                        plan.get("required_payload")
                )))),
                distinct(concat(
                        requiredKeysFromSection(schema.get("target")),
                        stringList(firstPresent(
                        schema.get("requiredTargetKeys"),
                        schema.get("required_target_keys"),
                        schema.get("requiredTarget"),
                        schema.get("required_target"),
                        plan.get("requiredTargetKeys"),
                        plan.get("required_target_keys"),
                        plan.get("requiredTarget"),
                        plan.get("required_target")
                )))),
                propertiesFromSection(schema.get("payload")),
                propertiesFromSection(schema.get("target"))
        );
    }

    public AiIrValidationResult validate(NodeSemanticIntent intent, Map<String, Object> nodeConfigPlan) {
        NodeSemanticIrSchema schema = schemaFor(nodeConfigPlan);
        return validate(normalize(intent, schema), schema);
    }

    public NodeSemanticIntent normalize(NodeSemanticIntent intent, Map<String, Object> nodeConfigPlan) {
        return normalize(intent, schemaFor(nodeConfigPlan));
    }

    public NodeSemanticIntent normalize(NodeSemanticIntent intent, NodeSemanticIrSchema schema) {
        if (intent == null || schema == null || schema.empty()) {
            return intent;
        }
        return new NodeSemanticIntent(
                intent.intentType(),
                normalizeValues(intent.payload(), schema.payloadProperties()),
                normalizeValues(intent.target(), schema.targetProperties()),
                intent.confidence(),
                intent.reason(),
                intent.sourceUtterance(),
                intent.missing()
        );
    }

    public AiIrValidationResult validate(NodeSemanticIntent intent, NodeSemanticIrSchema schema) {
        List<String> errors = new ArrayList<>(baseValidator.validate(intent).errors());
        if (intent == null) {
            return AiIrValidationResult.invalid(errors);
        }
        if (schema == null || schema.empty()) {
            return errors.isEmpty() ? AiIrValidationResult.ok() : AiIrValidationResult.invalid(errors);
        }
        if (!schema.intentType().isBlank() && !schema.intentType().equals(intent.intentType())) {
            errors.add("node semantic intentType 与 schema 不一致: " + intent.intentType() + " != " + schema.intentType());
        }
        if (!NodeSemanticIrSchema.CURRENT_SCHEMA_VERSION.equals(schema.schemaVersion())) {
            errors.add("不支持的 node semantic IR schemaVersion: " + schema.schemaVersion());
        }
        requireKeys(intent.payload(), schema.requiredPayloadKeys(), "payload", errors);
        requireKeys(intent.target(), schema.requiredTargetKeys(), "target", errors);
        validateProperties(intent.payload(), schema.payloadProperties(), "payload", errors);
        validateProperties(intent.target(), schema.targetProperties(), "target", errors);
        return errors.isEmpty() ? AiIrValidationResult.ok() : AiIrValidationResult.invalid(errors);
    }

    private Map<String, Object> normalizeValues(Map<String, Object> values, Map<String, Map<String, Object>> properties) {
        if (values == null || values.isEmpty() || properties == null || properties.isEmpty()) {
            return values == null ? Map.of() : values;
        }
        Map<String, Object> result = new LinkedHashMap<>(values);
        for (Map.Entry<String, Map<String, Object>> entry : properties.entrySet()) {
            if (result.containsKey(entry.getKey())) {
                result.put(entry.getKey(), normalizeOptionValue(result.get(entry.getKey()), entry.getValue()));
            }
        }
        return result;
    }

    private Object normalizeOptionValue(Object value, Map<String, Object> property) {
        if (!(value instanceof String text) || text.isBlank()) {
            return value;
        }
        Object rawOptions = firstPresent(property.get("options"), property.get("enumOptions"), property.get("enum_options"));
        if (!(rawOptions instanceof Iterable<?> options)) {
            return value;
        }
        for (Object rawOption : options) {
            Map<String, Object> option = mapValue(rawOption);
            if (option.isEmpty()) {
                continue;
            }
            String canonical = firstText(option.get("value"), option.get("id"), option.get("code"));
            if (canonical.isBlank()) {
                continue;
            }
            if (matchesOption(text, canonical, option)) {
                return canonical;
            }
        }
        return value;
    }

    private boolean matchesOption(String input, String canonical, Map<String, Object> option) {
        if (equalsOption(input, canonical)
                || equalsOption(input, firstText(option.get("label"), option.get("name"), option.get("title")))) {
            return true;
        }
        for (String alias : stringList(firstPresent(option.get("aliases"), option.get("alias"), option.get("labels")))) {
            if (equalsOption(input, alias)) {
                return true;
            }
        }
        return false;
    }

    private boolean equalsOption(String left, String right) {
        return left != null && right != null && left.trim().equalsIgnoreCase(right.trim());
    }

    private void validateProperties(Map<String, Object> values,
                                    Map<String, Map<String, Object>> properties,
                                    String scope,
                                    List<String> errors) {
        for (Map.Entry<String, Map<String, Object>> entry : properties.entrySet()) {
            Object value = values == null ? null : values.get(entry.getKey());
            if (value == null) {
                continue;
            }
            Map<String, Object> property = entry.getValue();
            List<String> types = stringList(property.get("type"));
            if (!types.isEmpty() && types.stream().noneMatch(type -> typeMatches(value, type))) {
                errors.add("node semantic intent " + scope + "." + entry.getKey() + " 类型不匹配，期望 " + types);
            }
            List<String> enumValues = stringList(firstPresent(property.get("enum"), property.get("allowedValues"), property.get("allowed_values")));
            if (!enumValues.isEmpty() && !enumValues.contains(String.valueOf(value))) {
                errors.add("node semantic intent " + scope + "." + entry.getKey() + " 不在允许值范围内");
            }
            requireKeys(values, stringList(firstPresent(property.get("requires"), property.get("requiredWith"), property.get("required_with"))),
                    scope, errors);
        }
    }

    private boolean typeMatches(Object value, String type) {
        return switch (type == null ? "" : type.trim().toLowerCase()) {
            case "string" -> value instanceof String;
            case "number" -> value instanceof Number;
            case "integer" -> value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte;
            case "boolean" -> value instanceof Boolean;
            case "array", "list" -> value instanceof Iterable<?>;
            case "object", "map" -> value instanceof Map<?, ?>;
            default -> true;
        };
    }

    private void requireKeys(Map<String, Object> values, List<String> keys, String scope, List<String> errors) {
        for (String key : keys == null ? List.<String>of() : keys) {
            if (!hasValue(values, key)) {
                errors.add("node semantic intent 缺少 " + scope + "." + key);
            }
        }
    }

    private boolean hasValue(Map<String, Object> values, String key) {
        Object value = values == null ? null : values.get(key);
        if (value == null) {
            return false;
        }
        if (value instanceof Map<?, ?> map) {
            return !map.isEmpty();
        }
        if (value instanceof Iterable<?> iterable) {
            return iterable.iterator().hasNext();
        }
        return !String.valueOf(value).trim().isBlank();
    }

    private List<String> requiredKeysFromSection(Object rawSection) {
        Map<String, Object> section = mapValue(rawSection);
        return stringList(firstPresent(section.get("required"), section.get("requiredKeys"), section.get("required_keys")));
    }

    private Map<String, Map<String, Object>> propertiesFromSection(Object rawSection) {
        Map<String, Object> section = mapValue(rawSection);
        Object rawProperties = firstPresent(section.get("properties"), section.get("propertySchemas"), section.get("property_schemas"));
        if (!(rawProperties instanceof Map<?, ?> properties)) {
            return Map.of();
        }
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        properties.forEach((key, value) -> {
            String propertyName = firstText(key);
            Map<String, Object> property = mapValue(value);
            if (!propertyName.isBlank() && !property.isEmpty()) {
                result.put(propertyName, property);
            }
        });
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return new LinkedHashMap<>((Map<String, Object>) map);
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof Iterable<?> iterable)) {
            String text = firstText(value);
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> result = new ArrayList<>();
        for (Object item : iterable) {
            String text = firstText(item);
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result.stream().distinct().toList();
    }

    private List<String> concat(List<String> left, List<String> right) {
        List<String> result = new ArrayList<>();
        result.addAll(left == null ? List.of() : left);
        result.addAll(right == null ? List.of() : right);
        return result;
    }

    private List<String> distinct(List<String> values) {
        return values == null ? List.of() : values.stream()
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .toList();
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = value == null ? "" : String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }
}
