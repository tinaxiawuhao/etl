package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.entity.kettle.ComponentMeta;
import com.nxin.framework.entity.kettle.ComponentProperty;
import com.nxin.framework.entity.kettle.PropertyOptionMapping;
import com.nxin.framework.mapper.kettle.ComponentMetaMapper;
import com.nxin.framework.mapper.kettle.ComponentPropertyMapper;
import com.nxin.framework.mapper.kettle.PropertyOptionMappingMapper;
import com.nxin.framework.service.kettle.options.KettleOptionCatalogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class ComponentFormSchemaService {
    @Autowired
    private ComponentMetaMapper componentMetaMapper;
    @Autowired
    private ComponentPropertyMapper componentPropertyMapper;
    @Autowired
    private PropertyOptionMappingMapper propertyOptionMappingMapper;
    @Autowired
    private KettleOptionCatalogService kettleOptionCatalogService;
    @Autowired
    private ObjectMapper objectMapper;
    private JavaType mapType;

    public List<Map<String, Object>> listSchemasByComponentTypes(Collection<String> componentTypes) {
        if (componentTypes == null || componentTypes.isEmpty()) {
            return List.of();
        }
        List<String> normalizedTypes = componentTypes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(type -> !type.isBlank())
                .distinct()
                .toList();
        if (normalizedTypes.isEmpty()) {
            return List.of();
        }
        List<ComponentMeta> components = componentMetaMapper.selectList(new LambdaQueryWrapper<ComponentMeta>()
                .in(ComponentMeta::getComponentType, normalizedTypes)
                .eq(ComponentMeta::getStatus, "1"));
        if (components.isEmpty()) {
            return List.of();
        }
        Map<Long, List<ComponentProperty>> propertiesByComponent = loadProperties(components);
        List<Long> allPropertyIds = propertiesByComponent.values().stream()
                .flatMap(List::stream)
                .map(ComponentProperty::getId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, List<String>> optionKeyMap = loadOptionKeys(allPropertyIds);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ComponentMeta component : components) {
            List<ComponentProperty> properties = propertiesByComponent.getOrDefault(component.getId(), Collections.emptyList());
            Map<String, Object> schema = parseSchema(component.getFormSchema());
            if (schema.isEmpty()) {
                schema = deriveSchema(properties);
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("componentType", component.getComponentType());
            item.put("componentName", component.getName());
            item.put("categoryName", component.getCategoryName());
            item.put("description", component.getDescription());
            item.put("shellType", component.getShellType());
            item.put("schemaVersion", component.getFormSchemaVersion() == null ? 1 : component.getFormSchemaVersion());
            item.put("formSchema", schema);
            item.put("propertyPaths", buildPropertyPaths(properties, optionKeyMap));
            result.add(item);
        }
        return result;
    }

    public Map<String, Map<String, Object>> schemaMapByComponentTypes(Collection<String> componentTypes) {
        return listSchemasByComponentTypes(componentTypes).stream()
                .collect(Collectors.toMap(
                        item -> String.valueOf(item.get("componentType")),
                        item -> item,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
    }

    private Map<Long, List<String>> loadOptionKeys(List<Long> propertyIds) {
        if (propertyIds == null || propertyIds.isEmpty()) {
            return Map.of();
        }
        return propertyOptionMappingMapper.selectList(new LambdaQueryWrapper<PropertyOptionMapping>()
                        .in(PropertyOptionMapping::getPropertyId, propertyIds)
                        .eq(PropertyOptionMapping::getStatus, "1"))
                .stream()
                .collect(Collectors.groupingBy(
                        PropertyOptionMapping::getPropertyId,
                        LinkedHashMap::new,
                        Collectors.mapping(PropertyOptionMapping::getOptionKey, Collectors.toList())));
    }

    private Map<Long, List<ComponentProperty>> loadProperties(List<ComponentMeta> components) {
        List<Long> componentIds = components.stream()
                .map(ComponentMeta::getId)
                .filter(Objects::nonNull)
                .toList();
        if (componentIds.isEmpty()) {
            return Map.of();
        }
        return componentPropertyMapper.selectList(new LambdaQueryWrapper<ComponentProperty>()
                        .in(ComponentProperty::getComponentId, componentIds)
                        .orderByAsc(ComponentProperty::getComponentId)
                        .orderByAsc(ComponentProperty::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(ComponentProperty::getComponentId, LinkedHashMap::new, Collectors.toList()));
    }

    private Map<String, Object> parseSchema(String rawSchema) {
        if (rawSchema == null || rawSchema.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(rawSchema, mapType());
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private Map<String, Object> deriveSchema(List<ComponentProperty> properties) {
        if (properties.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        Map<String, Object> fields = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();
        for (ComponentProperty property : properties) {
            String path = normalizedPath(property);
            if (path == null || !path.startsWith("$.") || path.contains("[*].")) {
                continue;
            }
            String key = path.substring(2);
            Map<String, Object> field = new LinkedHashMap<>();
            field.put("type", normalizeFieldType(property.getFieldType()));
            if (property.getRefType() != null && !property.getRefType().isBlank()) {
                field.put("refType", property.getRefType());
            }
            if (property.getDescription() != null && !property.getDescription().isBlank()) {
                field.put("description", property.getDescription());
            }
            if (property.getFormValueExample() != null && !property.getFormValueExample().isBlank()) {
                field.put("example", property.getFormValueExample());
            }
            Map<String, Object> constraints = parseObject(property.getConstraints());
            if (!constraints.isEmpty()) {
                field.put("constraints", constraints);
            }
            fields.put(key, field);
            if (Boolean.TRUE.equals(property.getRequired())) {
                required.add(key);
            }
        }
        if (fields.isEmpty()) {
            return Map.of();
        }
        schema.put("properties", fields);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }

    private List<Map<String, Object>> buildPropertyPaths(List<ComponentProperty> properties,
                                                          Map<Long, List<String>> optionKeyMap) {
        // 构建父级属性索引，用于为子级字段（parent_id > 0）补充父级上下文，
        // 避免扁平列表中子级字段同名（如 source/target 在多个数组下重复）导致 AI 无法区分归属
        Map<Long, ComponentProperty> parentById = properties.stream()
                .filter(p -> p.getId() != null)
                .collect(Collectors.toMap(ComponentProperty::getId, p -> p, (a, b) -> a, LinkedHashMap::new));
        List<Map<String, Object>> result = new ArrayList<>();
        for (ComponentProperty property : properties) {
            String path = normalizedPath(property);
            if (path == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("fieldName", property.getFieldName());
            item.put("displayName", property.getDisplayName());
            item.put("formJsonPath", path);
            item.put("fieldType", property.getFieldType());
            item.put("refType", property.getRefType());
            item.put("required", property.getRequired());
            item.put("defaultValue", property.getDefaultValue());
            item.put("example", property.getFormValueExample());
            item.put("description", property.getDescription());
            // 为子级字段补充父级上下文，让 AI 能理解该字段属于哪个数组/表格
            Long parentId = property.getParentId();
            if (parentId != null && parentId > 0) {
                ComponentProperty parent = parentById.get(parentId);
                if (parent != null) {
                    item.put("parentFieldName", parent.getFieldName());
                    item.put("parentDisplayName", parent.getDisplayName());
                    item.put("parentFormJsonPath", normalizedPath(parent));
                }
            }
            Map<String, Object> constraints = parseObject(property.getConstraints());
            if (!constraints.isEmpty()) {
                item.put("constraints", constraints);
            }
            List<String> optionKeys = optionKeyMap.get(property.getId());
            if (optionKeys != null && !optionKeys.isEmpty()) {
                item.put("hasOptions", true);
                item.put("optionKeys", optionKeys);
                Map<String, List<KettleOptionItem>> catalog = kettleOptionCatalogService.catalog();
                List<String> values = new ArrayList<>();
                for (String key : optionKeys) {
                    List<KettleOptionItem> opts = catalog.get(key);
                    if (opts != null) {
                        for (KettleOptionItem opt : opts) {
                            values.add(String.valueOf(opt.getValue()));
                        }
                    }
                }
                if (!values.isEmpty()) {
                    item.put("optionValues", values);
                }
            }
            result.add(item);
        }
        return result;
    }

    private Map<String, Object> parseObject(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(rawJson, mapType());
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private JavaType mapType() {
        if (mapType == null) {
            mapType = objectMapper.getTypeFactory().constructMapType(LinkedHashMap.class, String.class, Object.class);
        }
        return mapType;
    }

    private String normalizedPath(ComponentProperty property) {
        String path = property.getFormJsonPath();
        if (path == null || path.isBlank()) {
            String fieldName = property.getFieldName();
            if (fieldName == null || fieldName.isBlank()) {
                return null;
            }
            return "$." + fieldName.trim();
        }
        return path.trim();
    }

    private String normalizeFieldType(String fieldType) {
        if (fieldType == null) {
            return "string";
        }
        return switch (fieldType.trim().toLowerCase()) {
            case "number", "integer", "int", "long", "datasource" -> "number";
            case "boolean", "bool", "checkbox", "switch" -> "boolean";
            case "array", "table" -> "array";
            case "object" -> "object";
            default -> "string";
        };
    }
}
