package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.entity.kettle.ComponentMeta;
import com.nxin.framework.entity.kettle.ComponentProperty;
import com.nxin.framework.mapper.kettle.ComponentMetaMapper;
import com.nxin.framework.mapper.kettle.ComponentPropertyMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ComponentFormSchemaAuditService {
    @Autowired
    private ComponentMetaMapper componentMetaMapper;
    @Autowired
    private ComponentPropertyMapper componentPropertyMapper;
    @Autowired
    private ObjectMapper objectMapper;

    public Map<String, Object> validateAll() {
        List<ComponentMeta> components = componentMetaMapper.selectList(new LambdaQueryWrapper<ComponentMeta>()
                .eq(ComponentMeta::getStatus, "1")
                .orderByAsc(ComponentMeta::getShellType)
                .orderByAsc(ComponentMeta::getComponentType));
        Map<Long, List<ComponentProperty>> propertiesByComponent = componentPropertyMapper.selectList(
                        new LambdaQueryWrapper<ComponentProperty>()
                                .orderByAsc(ComponentProperty::getComponentId)
                                .orderByAsc(ComponentProperty::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(ComponentProperty::getComponentId));

        List<Map<String, Object>> issues = new ArrayList<>();
        int schemaCount = 0;
        int pathCount = 0;
        for (ComponentMeta component : components) {
            Map<String, Object> schema = parseSchema(component, issues);
            if (!schema.isEmpty()) {
                schemaCount++;
                validateSchemaShape(component, schema, issues);
            }
            for (ComponentProperty property : propertiesByComponent.getOrDefault(component.getId(), List.of())) {
                String path = property.getFormJsonPath();
                if (path == null || path.isBlank()) {
                    continue;
                }
                pathCount++;
                validatePath(component, property, schema, issues);
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("componentCount", components.size());
        summary.put("componentWithSchemaCount", schemaCount);
        summary.put("propertyPathCount", pathCount);
        summary.put("issueCount", issues.size());
        summary.put("status", issues.isEmpty() ? "passed" : "warning");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("issues", issues);
        return result;
    }

    private Map<String, Object> parseSchema(ComponentMeta component, List<Map<String, Object>> issues) {
        String raw = component.getFormSchema();
        if (raw == null || raw.isBlank()) {
            issue(issues, component, null, "missing_schema", "组件未配置 form_schema");
            return Map.of();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception error) {
            issue(issues, component, null, "invalid_schema_json", "form_schema 不是合法 JSON");
            return Map.of();
        }
    }

    private void validateSchemaShape(ComponentMeta component,
                                     Map<String, Object> schema,
                                     List<Map<String, Object>> issues) {
        if (!"object".equals(schema.get("type"))) {
            issue(issues, component, null, "schema_type_not_object", "form_schema.type 应为 object");
        }
        Object properties = schema.get("properties");
        if (!(properties instanceof Map<?, ?> map) || map.isEmpty()) {
            issue(issues, component, null, "schema_properties_missing", "form_schema.properties 不能为空");
        }
        Object required = schema.get("required");
        if (required != null && !(required instanceof List<?>)) {
            issue(issues, component, null, "schema_required_not_array", "form_schema.required 必须是数组");
        }
    }

    private void validatePath(ComponentMeta component,
                              ComponentProperty property,
                              Map<String, Object> schema,
                              List<Map<String, Object>> issues) {
        String path = property.getFormJsonPath().trim();
        if (!path.startsWith("$.")) {
            issue(issues, component, property, "invalid_json_path", "form_json_path 必须以 $. 开头");
            return;
        }
        if (schema.isEmpty()) {
            return;
        }
        if (!schemaContainsPath(schema, path)) {
            issue(issues, component, property, "path_not_in_schema", "form_json_path 在 form_schema 中找不到");
        }
    }

    private boolean schemaContainsPath(Map<String, Object> schema, String path) {
        String relative = path.substring(2);
        String[] parts = relative.split("\\.");
        Map<?, ?> current = schema;
        for (String part : parts) {
            boolean arrayItem = part.endsWith("[*]");
            String key = arrayItem ? part.substring(0, part.length() - 3) : part;
            Object properties = current.get("properties");
            if (!(properties instanceof Map<?, ?> propMap)) {
                return false;
            }
            Object next = propMap.get(key);
            if (!(next instanceof Map<?, ?> nextMap)) {
                return false;
            }
            current = nextMap;
            if (arrayItem) {
                Object items = current.get("items");
                if (!(items instanceof Map<?, ?> itemMap)) {
                    return false;
                }
                current = itemMap;
            }
        }
        return true;
    }

    private void issue(List<Map<String, Object>> issues,
                       ComponentMeta component,
                       ComponentProperty property,
                       String code,
                       String message) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("componentType", component.getComponentType());
        item.put("componentName", component.getName());
        item.put("shellType", component.getShellType());
        item.put("code", code);
        item.put("message", message);
        if (property != null) {
            item.put("fieldName", property.getFieldName());
            item.put("formJsonPath", property.getFormJsonPath());
        }
        issues.add(item);
    }
}
