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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ComponentMetadataService {
    @Autowired(required = false)
    private ComponentMetaMapper componentMetaMapper;
    @Autowired(required = false)
    private ComponentPropertyMapper componentPropertyMapper;
    @Autowired(required = false)
    private ObjectMapper objectMapper;

    public ComponentMetadata load(String componentType) {
        if (componentType == null || componentType.isBlank()
                || componentMetaMapper == null
                || componentPropertyMapper == null) {
            return ComponentMetadata.empty(componentType);
        }
        List<ComponentMeta> components = componentMetaMapper.selectList(new LambdaQueryWrapper<ComponentMeta>()
                .eq(ComponentMeta::getComponentType, componentType)
                .eq(ComponentMeta::getStatus, "1"));
        if (components == null || components.isEmpty()) {
            return ComponentMetadata.empty(componentType);
        }
        List<Long> ids = components.stream()
                .map(ComponentMeta::getId)
                .filter(Objects::nonNull)
                .toList();
        List<ComponentProperty> properties = ids.isEmpty()
                ? List.of()
                : componentPropertyMapper.selectList(new LambdaQueryWrapper<ComponentProperty>()
                .in(ComponentProperty::getComponentId, ids)
                .orderByAsc(ComponentProperty::getComponentId)
                .orderByAsc(ComponentProperty::getSortOrder));
        ComponentMeta primary = components.get(0);
        return new ComponentMetadata(
                primary.getComponentType(),
                primary.getName(),
                parseObject(primary.getFormSchema()),
                properties == null ? List.of() : properties.stream().map(this::toMetadata).toList()
        );
    }

    private ComponentPropertyMetadata toMetadata(ComponentProperty property) {
        return new ComponentPropertyMetadata(
                property.getFieldName(),
                property.getDisplayName(),
                formJsonPath(property),
                property.getFieldType(),
                property.getRequired(),
                property.getRefType(),
                parseObject(property.getConstraints())
        );
    }

    private String formJsonPath(ComponentProperty property) {
        String path = stringValue(property.getFormJsonPath());
        if (path != null && !path.isBlank()) {
            return path;
        }
        String fieldName = stringValue(property.getFieldName());
        return fieldName == null || fieldName.isBlank() ? "" : "$." + fieldName;
    }

    private Map<String, Object> parseObject(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        try {
            ObjectMapper mapper = objectMapper == null ? new ObjectMapper() : objectMapper;
            return mapper.readValue(raw, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }
}
