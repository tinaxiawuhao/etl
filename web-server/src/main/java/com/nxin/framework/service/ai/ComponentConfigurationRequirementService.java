package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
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
import java.util.stream.Collectors;

@Service
public class ComponentConfigurationRequirementService {
    @Autowired
    private ComponentMetaMapper componentMetaMapper;
    @Autowired
    private ComponentPropertyMapper componentPropertyMapper;
    @Autowired
    private ObjectMapper objectMapper;

    public AiAssistantService.AiResponse inspect(AiChatDtos.Chat request, Map<String, Object> flowPlan) {
        if (shouldDeferToNodeDialog(request)) {
            return null;
        }
        List<Map<String, Object>> componentInstances = extractComponentInstances(flowPlan);
        List<String> componentTypes = componentInstances.stream()
                .map(item -> Objects.toString(item.get("componentType"), ""))
                .filter(type -> !type.isBlank())
                .distinct()
                .toList();
        if (componentTypes.isEmpty()) {
            return null;
        }
        List<ComponentMeta> components = componentMetaMapper.selectList(new LambdaQueryWrapper<ComponentMeta>()
                .in(ComponentMeta::getComponentType, componentTypes)
                .eq(ComponentMeta::getStatus, "1"));
        if (components.isEmpty()) {
            return null;
        }
        Map<Long, ComponentMeta> componentById = components.stream()
                .collect(Collectors.toMap(ComponentMeta::getId, item -> item));
        List<ComponentProperty> properties = componentPropertyMapper.selectList(new LambdaQueryWrapper<ComponentProperty>()
                .in(ComponentProperty::getComponentId, componentById.keySet())
                .orderByAsc(ComponentProperty::getComponentId)
                .orderByAsc(ComponentProperty::getSortOrder));

        Map<String, List<Map<String, Object>>> instancesByType = componentInstances.stream()
                .collect(Collectors.groupingBy(item -> Objects.toString(item.get("componentType"), "")));
        List<Map<String, Object>> popupRequirements = new java.util.ArrayList<>();
        List<Map<String, Object>> flowRequirements = new java.util.ArrayList<>();
        for (ComponentProperty property : properties) {
            ComponentMeta component = componentById.get(property.getComponentId());
            if (component == null) {
                continue;
            }
            List<Map<String, Object>> instances = instancesByType.getOrDefault(component.getComponentType(), List.of());
            for (Map<String, Object> instance : instances) {
                if (needsPopup(property) && !hasAnswer(request, component, instance, property)) {
                    popupRequirements.add(requirementModel(component, instance, property, "popup"));
                }
                if (needsFlowRelation(property) && !hasAnswer(request, component, instance, property)) {
                    flowRequirements.add(requirementModel(component, instance, property, "model_relation"));
                }
            }
        }

        if (componentInstances.isEmpty()) {
            return null;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reason", "流程中的节点仍需配置，具体运行期事实将在对应节点中逐步确认。");
        payload.put("popupRequirements", popupRequirements);
        payload.put("flowRelationRequirements", flowRequirements);
        payload.put("componentTypes", componentTypes);
        payload.put("components", componentInstances);
        return new AiAssistantService.AiResponse(
                String.valueOf(payload.get("reason")),
                "component_config_requirements",
                payload,
                null
        );
    }

    private boolean shouldDeferToNodeDialog(AiChatDtos.Chat request) {
        if (request == null || request.getOrchestrationContext() == null) {
            return false;
        }
        Object defer = request.getOrchestrationContext().get("deferComponentConfigToNodeDialog");
        return Boolean.TRUE.equals(defer) || "true".equalsIgnoreCase(Objects.toString(defer, ""));
    }

    private boolean needsPopup(ComponentProperty property) {
        return requirementModes(property).contains("popup");
    }

    private boolean needsFlowRelation(ComponentProperty property) {
        return requirementModes(property).contains("model_relation");
    }

    private List<String> requirementModes(ComponentProperty property) {
        Map<String, Object> constraints = constraints(property);
        Map<String, Object> ai = mapValue(firstPresent(
                constraints.get("x-ai"),
                constraints.get("xAi"),
                constraints.get("ai")
        ));
        Object raw = firstPresent(
                ai.get("configRequirementModes"),
                ai.get("config_requirement_modes"),
                ai.get("componentConfigModes"),
                ai.get("component_config_modes"),
                constraints.get("configRequirementModes"),
                constraints.get("config_requirement_modes")
        );
        return stringList(raw).stream()
                .map(this::normalize)
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> constraints(ComponentProperty property) {
        if (property == null || property.getConstraints() == null || property.getConstraints().isBlank()) {
            return Map.of();
        }
        try {
            ObjectMapper mapper = objectMapper == null ? new ObjectMapper() : objectMapper;
            return mapper.readValue(property.getConstraints(), new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ignored) {
            return Map.of();
        }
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
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        for (Object item : iterable) {
            String text = firstText(item);
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result;
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private boolean hasAnswer(AiChatDtos.Chat request,
                              ComponentMeta component,
                              Map<String, Object> instance,
                              ComponentProperty property) {
        if (request.getOrchestrationContext() == null || component == null) {
            return false;
        }
        Object raw = request.getOrchestrationContext().get("componentConfigAnswers");
        if (!(raw instanceof Map<?, ?> answers)) {
            return false;
        }
        Object componentAnswers = answers.get(componentKey(component, instance));
        if (!(componentAnswers instanceof Map<?, ?>)) {
            componentAnswers = answers.get(component.getComponentType());
        }
        if (!(componentAnswers instanceof Map<?, ?> fields)) {
            return false;
        }
        Object value = fields.get(property.getFieldName());
        if ((value == null || Objects.toString(value, "").isBlank())
                && property.getFormJsonPath() != null
                && !property.getFormJsonPath().isBlank()) {
            value = fields.get(property.getFormJsonPath());
        }
        return value != null && !Objects.toString(value, "").isBlank();
    }

    private Map<String, Object> requirementModel(ComponentMeta component,
                                                 Map<String, Object> instance,
                                                 ComponentProperty property,
                                                 String mode) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("mode", mode);
        item.put("componentType", component == null ? null : component.getComponentType());
        item.put("componentInstanceId", instance == null ? null : instance.get("id"));
        item.put("componentKey", componentKey(component, instance));
        item.put("componentName", instanceName(component, instance));
        item.put("fieldName", property.getFieldName());
        item.put("displayName", property.getDisplayName());
        item.put("fieldType", property.getFieldType());
        item.put("refType", property.getRefType());
        item.put("formJsonPath", property.getFormJsonPath());
        item.put("formValueExample", property.getFormValueExample());
        item.put("optionsSource", property.getOptionsSource());
        item.put("options", property.getOptions());
        item.put("description", property.getDescription());
        return item;
    }

    private List<Map<String, Object>> extractComponentInstances(Map<String, Object> flowPlan) {
        Object components = flowPlan == null ? null : flowPlan.get("components");
        if (!(components instanceof List<?> list)) {
            return List.of();
        }
        java.util.ArrayList<Map<String, Object>> result = new java.util.ArrayList<>();
        int index = 1;
        for (Object raw : list) {
            if (!(raw instanceof Map<?, ?> map)) {
                continue;
            }
            String componentType = Objects.toString(map.get("componentType"), "");
            if (componentType.isBlank()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("componentType", componentType);
            item.put("id", firstText(map.get("id"), map.get("componentId"), "component_" + index));
            item.put("name", firstText(map.get("name"), map.get("componentName"), map.get("purpose"), componentType));
            item.put("purpose", map.get("purpose"));
            result.add(item);
            index++;
        }
        return result;
    }

    private String componentKey(ComponentMeta component, Map<String, Object> instance) {
        String instanceId = instance == null ? "" : Objects.toString(instance.get("id"), "");
        if (!instanceId.isBlank()) {
            return instanceId;
        }
        return component == null ? "unknown" : component.getComponentType();
    }

    private String instanceName(ComponentMeta component, Map<String, Object> instance) {
        String name = instance == null ? "" : Objects.toString(instance.get("name"), "");
        if (!name.isBlank()) {
            return name;
        }
        return component == null ? null : component.getName();
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value != null && !Objects.toString(value, "").isBlank()) {
                return Objects.toString(value);
            }
        }
        return "";
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }
}
