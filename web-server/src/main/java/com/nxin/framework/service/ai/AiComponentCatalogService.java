package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.entity.kettle.ComponentMeta;
import com.nxin.framework.entity.kettle.ComponentProperty;
import com.nxin.framework.mapper.kettle.ComponentMetaMapper;
import com.nxin.framework.mapper.kettle.ComponentPropertyMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

@Service
public class AiComponentCatalogService {
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");

    @Autowired
    private ComponentMetaMapper componentMetaMapper;

    @Autowired
    private ComponentPropertyMapper componentPropertyMapper;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;

    public List<ComponentMeta> listAllComponents() {
        return componentMetaMapper.selectList(
                new LambdaQueryWrapper<ComponentMeta>()
                        .eq(ComponentMeta::getStatus, "1")
                        .orderByAsc(ComponentMeta::getCategory)
        );
    }

    public List<Map<String, Object>> listAllComponentsWithProperties() {
        List<ComponentMeta> components = listAllComponents();
        List<ComponentProperty> allProperties = componentPropertyMapper.selectList(
                new LambdaQueryWrapper<ComponentProperty>().orderByAsc(ComponentProperty::getSortOrder)
        );

        Map<Long, List<ComponentProperty>> propsByComponent = allProperties.stream()
                .collect(Collectors.groupingBy(ComponentProperty::getComponentId));

        List<Map<String, Object>> result = new ArrayList<>();
        for (ComponentMeta meta : components) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("componentType", meta.getComponentType());
            item.put("name", meta.getName());
            item.put("category", meta.getCategory());
            item.put("categoryName", meta.getCategoryName());
            item.put("shellType", meta.getShellType());
            item.put("description", meta.getDescription());
            item.put("maxInput", meta.getMaxInput());
            item.put("maxOutput", meta.getMaxOutput());
            item.put("hasErrorPort", meta.getHasErrorPort());
            item.put("formSchemaVersion", meta.getFormSchemaVersion() == null ? 1 : meta.getFormSchemaVersion());

            List<ComponentProperty> props = propsByComponent.getOrDefault(meta.getId(), Collections.emptyList());
            List<Map<String, Object>> propList = new ArrayList<>();
            for (ComponentProperty property : props) {
                if (property.getParentId() == null || property.getParentId() == 0) {
                    Map<String, Object> propMap = new LinkedHashMap<>();
                    propMap.put("fieldName", property.getFieldName());
                    propMap.put("displayName", property.getDisplayName());
                    propMap.put("fieldType", property.getFieldType());
                    propMap.put("defaultValue", property.getDefaultValue());
                    propMap.put("description", property.getDescription());
                    if (property.getOptions() != null && !property.getOptions().isEmpty()) {
                        propMap.put("options", property.getOptions());
                    }
                    if (property.getRefType() != null && !property.getRefType().isEmpty()) {
                        propMap.put("refType", property.getRefType());
                    }
                    if (property.getFormJsonPath() != null && !property.getFormJsonPath().isEmpty()) {
                        propMap.put("formJsonPath", property.getFormJsonPath());
                    }
                    if (property.getFormValueExample() != null && !property.getFormValueExample().isEmpty()) {
                        propMap.put("formValueExample", property.getFormValueExample());
                    }
                    List<Map<String, Object>> children = childrenOf(props, property.getId());
                    if (!children.isEmpty()) {
                        propMap.put("subFields", children);
                    }
                    propList.add(propMap);
                }
            }
            item.put("properties", propList);
            result.add(item);
        }
        return result;
    }

    public List<Map<String, Object>> listLightweightComponents() {
        return listAllComponents().stream()
                .map(this::lightweightModel)
                .toList();
    }

    /**
     * 按 category 分组返回某 shellType 下全部启用组件，不再做 limit 截断。
     * 用于 flow planning 阶段给 LLM 完整候选清单，避免 join/connect 类组件被截掉导致 AI 幻觉组件名。
     * 返回结构：{ category: [ {componentType, name, description, ...}, ... ], ... }
     */
    public Map<String, List<Map<String, Object>>> listComponentsForPlanningGrouped(String shellType) {
        return listAllComponents().stream()
                .filter(component -> matchesShellType(component, shellType))
                .collect(Collectors.groupingBy(
                        component -> component.getCategory() == null ? "unknown" : component.getCategory(),
                        LinkedHashMap::new,
                        Collectors.mapping(this::lightweightModel, Collectors.toList())
                ));
    }

    /**
     * 返回某 shellType 下全部启用的 componentType 合法集合，供解析阶段硬校验使用。
     */
    public Set<String> allowedComponentTypes(String shellType) {
        return listAllComponents().stream()
                .filter(component -> matchesShellType(component, shellType))
                .map(ComponentMeta::getComponentType)
                .filter(type -> type != null && !type.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public List<Map<String, Object>> recallComponents(String userMessage,
                                                      String shellType,
                                                      Map<String, Object> intent,
                                                      int limit) {
        int resultLimit = limit <= 0 ? 20 : limit;
        List<ComponentMeta> candidates = listAllComponents().stream()
                .filter(component -> matchesShellType(component, shellType))
                .toList();
        List<String> selectedTypes = selectComponentTypesWithModel(userMessage, shellType, intent, candidates, resultLimit);
        if (!selectedTypes.isEmpty()) {
            Map<String, ComponentMeta> byType = candidates.stream()
                    .collect(Collectors.toMap(ComponentMeta::getComponentType, item -> item, (a, b) -> a, LinkedHashMap::new));
            List<Map<String, Object>> selected = selectedTypes.stream()
                    .map(byType::get)
                    .filter(component -> component != null)
                    .limit(resultLimit)
                    .map(component -> {
                        Map<String, Object> item = lightweightModel(component);
                        item.put("recallSource", "llm");
                        return item;
                    })
                    .toList();
            if (!selected.isEmpty()) {
                return selected;
            }
        }
        return candidates.stream()
                .limit(resultLimit)
                .map(component -> {
                    Map<String, Object> item = lightweightModel(component);
                    item.put("recallFallback", true);
                    return item;
                })
                .toList();
    }

    private List<Map<String, Object>> childrenOf(List<ComponentProperty> props, Long parentId) {
        List<Map<String, Object>> children = new ArrayList<>();
        for (ComponentProperty child : props) {
            if (child.getParentId() != null && child.getParentId().equals(parentId)) {
                Map<String, Object> childMap = new LinkedHashMap<>();
                childMap.put("fieldName", child.getFieldName());
                childMap.put("displayName", child.getDisplayName());
                childMap.put("fieldType", child.getFieldType());
                childMap.put("description", child.getDescription());
                if (child.getFormJsonPath() != null && !child.getFormJsonPath().isEmpty()) {
                    childMap.put("formJsonPath", child.getFormJsonPath());
                }
                if (child.getFormValueExample() != null && !child.getFormValueExample().isEmpty()) {
                    childMap.put("formValueExample", child.getFormValueExample());
                }
                children.add(childMap);
            }
        }
        return children;
    }

    private Map<String, Object> lightweightModel(ComponentMeta meta) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("componentType", meta.getComponentType());
        item.put("name", meta.getName());
        item.put("category", meta.getCategory());
        item.put("categoryName", meta.getCategoryName());
        item.put("shellType", meta.getShellType());
        item.put("description", meta.getDescription());
        item.put("maxInput", meta.getMaxInput());
        item.put("maxOutput", meta.getMaxOutput());
        item.put("hasErrorPort", meta.getHasErrorPort());
        if (meta.getPrerequisites() != null && !meta.getPrerequisites().isBlank()) {
            item.put("prerequisites", meta.getPrerequisites());
        }
        return item;
    }

    private boolean matchesShellType(ComponentMeta component, String shellType) {
        return shellType == null
                || shellType.isBlank()
                || component.getShellType() == null
                || shellType.equalsIgnoreCase(component.getShellType());
    }

    private List<String> selectComponentTypesWithModel(String userMessage,
                                                       String shellType,
                                                       Map<String, Object> intent,
                                                       List<ComponentMeta> candidates,
                                                       int limit) {
        if (modelClient == null || candidates.isEmpty()) {
            return List.of();
        }
        try {
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("userMessage", userMessage);
            context.put("shellType", shellType);
            context.put("intent", intent);
            context.put("limit", limit);
            context.put("components", candidates.stream()
                    .map(this::lightweightModel)
                    .toList());
            String prompt = """
                    你是 Kettle 组件候选选择器。请根据用户目标和已拆解意图，从候选组件中选择后续规划可能需要的组件类型。
                    不要使用关键词规则，不要生成流程，不要解释，不要返回 Markdown。
                    只返回 JSON，格式为 {"componentTypes":["从候选组件中选择的 componentType"]}；不能返回候选组件之外的类型。

                    上下文：
                    """ + objectMapper.writeValueAsString(context);
            String response = modelClient.complete(prompt, userMessage == null ? "" : userMessage);
            return parseComponentTypes(response);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<String> parseComponentTypes(String text) {
        Map<String, Object> parsed = parseJson(text);
        Object raw = parsed.get("componentTypes");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(item -> item == null ? "" : String.valueOf(item).trim())
                .filter(item -> !item.isBlank())
                .distinct()
                .toList();
    }

    private Map<String, Object> parseJson(String text) {
        if (text == null || text.isBlank()) {
            return Map.of();
        }
        String json = text.trim();
        var matcher = JSON_CODE_BLOCK.matcher(json);
        if (matcher.find()) {
            json = matcher.group(1).trim();
        }
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start >= 0 && end > start) {
            json = json.substring(start, end + 1);
        }
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (JsonProcessingException ignored) {
            return Map.of();
        }
    }
}
