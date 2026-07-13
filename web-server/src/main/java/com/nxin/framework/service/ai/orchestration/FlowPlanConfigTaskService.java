package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.kettle.StepFields;
import com.nxin.framework.service.ai.ComponentFormSchemaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class FlowPlanConfigTaskService {
    @Autowired(required = false)
    private ComponentFormSchemaService componentFormSchemaService;

    public List<FlowPlanConfigTask> derive(Map<String, Object> flowPlan) {
        return derive(flowPlan, Map.of());
    }

    public List<FlowPlanConfigTask> derive(Map<String, Object> flowPlan, Map<String, Object> semanticState) {
        List<Map<String, Object>> components = components(flowPlan);
        Map<String, Map<String, Object>> schemasByComponentType = schemasByComponentType(components);
        Map<String, List<String>> upstream = new LinkedHashMap<>();
        Map<String, List<String>> downstream = new LinkedHashMap<>();
        collectEdges(flowPlan == null ? null : flowPlan.get("edges"), upstream, downstream);
        Map<String, List<String>> outputFieldsByNode = new LinkedHashMap<>();
        List<FlowPlanConfigTask> tasks = new ArrayList<>();
        int index = 0;
        for (Map<String, Object> component : components) {
            String nodeId = firstText(component.get("id"), component.get("stepId"), "node_" + (++index));
            String componentType = firstText(component.get("componentType"), component.get("type"));
            if (componentType.isBlank()) {
                throw new IllegalArgumentException("flow_plan 节点 " + nodeId + " 缺少 componentType，需由调用方声明");
            }
            String nodeName = firstText(component.get("name"), component.get("title"), componentType);
            Map<String, Object> schemaEnvelope = schemasByComponentType.get(componentType);
            Map<String, Object> enrichedComponent = enrichComponent(component, schemaEnvelope, semanticState, nodeId);
            Map<String, Object> lineageState = lineageState(
                    enrichedComponent,
                    upstream.getOrDefault(nodeId, List.of()),
                    outputFieldsByNode
            );
            if (!lineageState.isEmpty()) {
                enrichedComponent.put("lineageState", lineageState);
                outputFieldsByNode.put(nodeId, stringList(lineageState.get("outputFields")));
            }
            List<String> required = requiredResources(componentType, schemaEnvelope);
            ResourceBindingState bindingState = bindingState(required, enrichedComponent, semanticState, nodeId);
            tasks.add(new FlowPlanConfigTask(
                    nodeId,
                    componentType,
                    nodeName,
                    firstText(component.get("stepId")),
                    firstText(component.get("stepTitle")),
                    firstText(component.get("purpose")),
                    upstream.getOrDefault(nodeId, List.of()),
                    downstream.getOrDefault(nodeId, List.of()),
                    bindingState,
                    enrichedComponent
            ));
        }
        return tasks;
    }

    private Map<String, Object> enrichComponent(Map<String, Object> component,
                                                Map<String, Object> schemaEnvelope,
                                                Map<String, Object> semanticState,
                                                String nodeId) {
        Map<String, Object> result = new LinkedHashMap<>(component == null ? Map.of() : component);
        Map<String, Object> nodeConfigPlan = metadataNodeConfigPlan(schemaEnvelope);
        if (!nodeConfigPlan.isEmpty()) {
            result.putIfAbsent("nodeConfigPlan", nodeConfigPlan);
        }
        Map<String, Object> flowContract = metadataFlowContract(schemaEnvelope);
        if (!flowContract.isEmpty()) {
            result.putIfAbsent("flowContract", flowContract);
        }
        Map<String, Object> metadataState = metadataState(schemaEnvelope, result);
        if (!metadataState.isEmpty()) {
            result.put("metadataState", metadataState);
        }
        Map<String, Object> confirmedPatch = confirmedNodeFormPatch(semanticState, nodeId);
        if (!confirmedPatch.isEmpty()) {
            result.put("confirmedNodeFormPatch", confirmedPatch);
        }
        return result;
    }

    private Map<String, Object> lineageState(Map<String, Object> component,
                                             List<String> upstreamNodeIds,
                                             Map<String, List<String>> outputFieldsByNode) {
        Map<String, Object> flowContract = flowContract(component);
        // 保留全部上游字段(包括重名),用于冲突检测;不再 .distinct() 静默丢弃
        List<String> rawAvailableFields = upstreamNodeIds == null ? List.of() : upstreamNodeIds.stream()
                .flatMap(nodeId -> outputFieldsByNode.getOrDefault(nodeId, List.of()).stream())
                .toList();
        List<String> fieldConflicts = StepFields.detectFieldConflicts(rawAvailableFields);
        // 对外暴露的 availableFields 去重,避免下游组件处理重复项;
        // 冲突通过 fieldConflicts 字段单独传递,前端会弹框阻断
        List<String> availableFields = distinct(rawAvailableFields);
        List<String> explicitOutputFields = stringList(firstPresent(
                flowContract.get("outputFields"),
                flowContract.get("output_fields"),
                flowContract.get("producesFields"),
                flowContract.get("produces_fields"),
                flowContract.get("fields")
        ));
        List<String> addedFields = stringList(firstPresent(
                flowContract.get("addsFields"),
                flowContract.get("adds_fields"),
                flowContract.get("addedFields"),
                flowContract.get("added_fields")
        ));
        List<String> outputFields = new ArrayList<>();
        if (!explicitOutputFields.isEmpty()) {
            outputFields.addAll(explicitOutputFields);
        } else if (!availableFields.isEmpty() && (truthy(flowContract.get("passthroughFields"))
                || truthy(flowContract.get("passThroughFields"))
                || truthy(flowContract.get("pass_through_fields"))
                || !addedFields.isEmpty()
                || !flowContract.isEmpty())) {
            outputFields.addAll(availableFields);
        }
        outputFields.addAll(addedFields);
        outputFields = distinct(outputFields);
        if (availableFields.isEmpty() && outputFields.isEmpty() && fieldConflicts.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("upstreamNodeIds", upstreamNodeIds == null ? List.of() : upstreamNodeIds);
        result.put("availableFields", availableFields);
        result.put("outputFields", outputFields);
        result.put("fieldConflicts", fieldConflicts);
        result.put("source", "flowContract");
        return result;
    }

    private Map<String, Object> metadataState(Map<String, Object> schemaEnvelope,
                                              Map<String, Object> component) {
        List<Map<String, Object>> missing = requiredMissingProperties(schemaEnvelope, component);
        if (missing.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requiredMissingProperties", missing);
        return result;
    }

    private List<Map<String, Object>> requiredMissingProperties(Map<String, Object> schemaEnvelope,
                                                                Map<String, Object> component) {
        List<Map<String, Object>> requiredProperties = requiredProperties(schemaEnvelope);
        if (requiredProperties.isEmpty()) {
            return List.of();
        }
        Map<String, Object> form = mapValue(firstPresent(
                component.get("form"),
                component.get("suggestedForm"),
                component.get("suggested_form")
        ));
        List<Map<String, Object>> missing = new ArrayList<>();
        Set<String> seenPaths = new LinkedHashSet<>();
        for (Map<String, Object> property : requiredProperties) {
            String path = firstText(property.get("formJsonPath"));
            if (path.isBlank() || !seenPaths.add(path)) {
                continue;
            }
            if (hasValueAtPath(form, path) || hasValueAtPath(component, path)) {
                continue;
            }
            missing.add(property);
        }
        return missing;
    }

    private List<Map<String, Object>> requiredProperties(Map<String, Object> schemaEnvelope) {
        if (schemaEnvelope == null || schemaEnvelope.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Object> formSchema = mapValue(schemaEnvelope.get("formSchema"));
        Map<String, Object> schemaProperties = mapValue(formSchema.get("properties"));
        for (String fieldName : stringList(formSchema.get("required"))) {
            Map<String, Object> propertySchema = mapValue(schemaProperties.get(fieldName));
            result.add(requiredProperty(
                    fieldName,
                    firstText(propertySchema.get("title"), propertySchema.get("displayName"), propertySchema.get("description"), fieldName),
                    "$." + fieldName
            ));
        }
        for (Map<String, Object> propertyPath : propertyPaths(schemaEnvelope)) {
            if (!truthy(propertyPath.get("required"))) {
                continue;
            }
            String path = firstText(propertyPath.get("formJsonPath"));
            if (path.isBlank()) {
                continue;
            }
            String fieldName = firstText(propertyPath.get("fieldName"), fieldNameFromPath(path));
            result.add(requiredProperty(
                    fieldName,
                    firstText(propertyPath.get("displayName"), propertyPath.get("title"), propertyPath.get("description"), fieldName),
                    path
            ));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyPaths(Map<String, Object> schemaEnvelope) {
        Object raw = schemaEnvelope.get("propertyPaths");
        if (!(raw instanceof Iterable<?> items)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, Object>) map);
            }
        }
        return result;
    }

    private Map<String, Object> requiredProperty(String fieldName,
                                                 String displayName,
                                                 String formJsonPath) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fieldName", fieldName);
        result.put("displayName", displayName);
        result.put("formJsonPath", formJsonPath);
        return result;
    }

    private boolean hasValueAtPath(Map<String, Object> source, String path) {
        Object value = valueAtPath(source, path);
        if (value == null) {
            return false;
        }
        if (value instanceof String text) {
            return !text.trim().isBlank();
        }
        if (value instanceof Iterable<?> items) {
            return items.iterator().hasNext();
        }
        if (value instanceof Map<?, ?> map) {
            return !map.isEmpty();
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private Object valueAtPath(Map<String, Object> source, String path) {
        if (source == null || source.isEmpty() || path == null || !path.startsWith("$.")) {
            return null;
        }
        Object current = source;
        for (String segment : path.substring(2).split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = ((Map<String, Object>) map).get(segment);
        }
        return current;
    }

    private boolean truthy(Object raw) {
        if (raw instanceof Boolean bool) {
            return bool;
        }
        return "true".equalsIgnoreCase(String.valueOf(raw));
    }

    private String fieldNameFromPath(String path) {
        if (path == null || path.isBlank()) {
            return "";
        }
        String normalized = path.startsWith("$.") ? path.substring(2) : path;
        int dot = normalized.lastIndexOf('.');
        return dot >= 0 ? normalized.substring(dot + 1) : normalized;
    }

    private ResourceBindingState bindingState(List<String> requiredResources,
                                              Map<String, Object> component,
                                              Map<String, Object> semanticState,
                                              String nodeId) {
        Map<String, Object> bound = boundResources(component, semanticState, nodeId);
        List<String> missing = new ArrayList<>();
        List<String> ambiguities = new ArrayList<>();
        Map<String, List<Object>> candidateResources = new LinkedHashMap<>();
        for (String required : requiredResources) {
            if (hasBoundResource(bound, required)) {
                continue;
            }
            List<Object> candidates = candidateValues(semanticState, nodeId, required);
            if (!candidates.isEmpty()) {
                ambiguities.add(required);
                candidateResources.put(required, candidates);
            } else {
                missing.add(required);
            }
        }
        return new ResourceBindingState(requiredResources, bound, missing, ambiguities, candidateResources,
                missing.isEmpty() && ambiguities.isEmpty() ? "ready" : "needs_confirmation");
    }

    private Map<String, Object> boundResources(Map<String, Object> component,
                                               Map<String, Object> semanticState,
                                               String nodeId) {
        Map<String, Object> form = mapValue(firstPresent(component.get("form"), component.get("suggestedForm"), component.get("suggested_form")));
        Map<String, Object> result = new LinkedHashMap<>();
        addBoundValues(result, runtimeFacts(semanticState, "confirmed", null));
        addBoundValues(result, runtimeFacts(semanticState, "confirmed", nodeId));
        addBoundValues(result, component);
        addBoundValues(result, form);
        return result;
    }

    private List<String> requiredResources(String componentType, Map<String, Object> schemaEnvelope) {
        List<String> metadataResources = metadataRequiredResources(schemaEnvelope);
        if (metadataResources != null) {
            return metadataResources;
        }
        return List.of();
    }

    private Map<String, Map<String, Object>> schemasByComponentType(List<Map<String, Object>> components) {
        if (componentFormSchemaService == null || components == null || components.isEmpty()) {
            return Map.of();
        }
        List<String> componentTypes = components.stream()
                .map(item -> firstText(item.get("componentType"), item.get("type")))
                .filter(type -> !type.isBlank())
                .distinct()
                .toList();
        if (componentTypes.isEmpty()) {
            return Map.of();
        }
        try {
            Map<String, Map<String, Object>> result = new LinkedHashMap<>();
            for (Map<String, Object> schema : componentFormSchemaService.listSchemasByComponentTypes(componentTypes)) {
                String componentType = firstText(schema.get("componentType"));
                if (!componentType.isBlank()) {
                    result.put(componentType, schema);
                }
            }
            return result;
        } catch (RuntimeException ignored) {
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> metadataRequiredResources(Map<String, Object> schemaEnvelope) {
        if (schemaEnvelope == null || schemaEnvelope.isEmpty()) {
            return null;
        }
        Object direct = firstPresent(
                schemaEnvelope.get("requiredResources"),
                schemaEnvelope.get("required_resources")
        );
        if (direct != null) {
            return normalizedResources(direct);
        }
        Map<String, Object> formSchema = mapValue(schemaEnvelope.get("formSchema"));
        Object schemaDeclared = requiredResourcesValue(formSchema);
        if (schemaDeclared != null) {
            return normalizedResources(schemaDeclared);
        }
        Object rawProperties = schemaEnvelope.get("propertyPaths");
        if (!(rawProperties instanceof Iterable<?> properties)) {
            return null;
        }
        List<String> result = new ArrayList<>();
        boolean declared = false;
        for (Object raw : properties) {
            if (!(raw instanceof Map<?, ?> property)) {
                continue;
            }
            Map<String, Object> constraints = mapValue(((Map<String, Object>) property).get("constraints"));
            Object value = requiredResourcesValue(constraints);
            if (value != null) {
                declared = true;
                result.addAll(normalizedResources(value));
            }
        }
        return declared ? distinct(result) : null;
    }

    private Object requiredResourcesValue(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return null;
        }
        Object direct = firstPresent(source.get("requiredResources"), source.get("required_resources"));
        if (direct != null) {
            return direct;
        }
        Map<String, Object> ai = mapValue(firstPresent(source.get("x-ai"), source.get("xAi"), source.get("ai")));
        return firstPresent(
                ai.get("requiredResources"),
                ai.get("required_resources"),
                ai.get("resourceRequirements"),
                ai.get("resource_requirements")
        );
    }

    private Map<String, Object> metadataNodeConfigPlan(Map<String, Object> schemaEnvelope) {
        if (schemaEnvelope == null || schemaEnvelope.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> direct = mapValue(firstPresent(
                schemaEnvelope.get("nodeConfigPlan"),
                schemaEnvelope.get("node_config_plan")
        ));
        if (!direct.isEmpty()) {
            return direct;
        }
        Map<String, Object> formSchema = mapValue(schemaEnvelope.get("formSchema"));
        Map<String, Object> formPlan = nodeConfigPlanValue(formSchema);
        if (!formPlan.isEmpty()) {
            return formPlan;
        }
        Map<String, Object> constraints = mapValue(schemaEnvelope.get("constraints"));
        return nodeConfigPlanValue(constraints);
    }

    private Map<String, Object> nodeConfigPlanValue(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> direct = mapValue(firstPresent(
                source.get("nodeConfigPlan"),
                source.get("node_config_plan"),
                source.get("configPlan"),
                source.get("config_plan")
        ));
        if (!direct.isEmpty()) {
            return direct;
        }
        Map<String, Object> ai = mapValue(firstPresent(source.get("x-ai"), source.get("xAi"), source.get("ai")));
        return mapValue(firstPresent(
                ai.get("nodeConfigPlan"),
                ai.get("node_config_plan"),
                ai.get("configPlan"),
                ai.get("config_plan")
        ));
    }

    private Map<String, Object> metadataFlowContract(Map<String, Object> schemaEnvelope) {
        if (schemaEnvelope == null || schemaEnvelope.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> direct = mapValue(firstPresent(
                schemaEnvelope.get("flowContract"),
                schemaEnvelope.get("flow_contract")
        ));
        if (!direct.isEmpty()) {
            return direct;
        }
        Map<String, Object> formSchema = mapValue(schemaEnvelope.get("formSchema"));
        Map<String, Object> formContract = flowContractValue(formSchema);
        if (!formContract.isEmpty()) {
            return formContract;
        }
        Map<String, Object> constraints = mapValue(schemaEnvelope.get("constraints"));
        return flowContractValue(constraints);
    }

    private Map<String, Object> flowContractValue(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> direct = mapValue(firstPresent(
                source.get("flowContract"),
                source.get("flow_contract")
        ));
        if (!direct.isEmpty()) {
            return direct;
        }
        Map<String, Object> ai = mapValue(firstPresent(source.get("x-ai"), source.get("xAi"), source.get("ai")));
        return mapValue(firstPresent(
                ai.get("flowContract"),
                ai.get("flow_contract"),
                ai.get("lineageContract"),
                ai.get("lineage_contract")
        ));
    }

    private Map<String, Object> flowContract(Map<String, Object> component) {
        if (component == null || component.isEmpty()) {
            return Map.of();
        }
        return mapValue(firstPresent(
                component.get("flowContract"),
                component.get("flow_contract"),
                component.get("lineageContract"),
                component.get("lineage_contract")
        ));
    }

    private List<String> normalizedResources(Object raw) {
        List<String> result = new ArrayList<>();
        if (raw instanceof Iterable<?> values) {
            for (Object value : values) {
                addNormalizedResource(result, value);
            }
        } else {
            addNormalizedResource(result, raw);
        }
        return distinct(result);
    }

    private List<String> stringList(Object raw) {
        return normalizedResources(raw);
    }

    private void addNormalizedResource(List<String> result, Object raw) {
        String value = text(raw).trim();
        if (value.isBlank()) {
            return;
        }
        result.add(value);
    }

    private void addBoundValues(Map<String, Object> result, Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key == null || key.isBlank() || value == null || isStructuralKey(key) || isRequirementDeclaration(key)) {
                continue;
            }
            if (value instanceof Map<?, ?>) {
                continue;
            }
            if (value instanceof Iterable<?> values && !values.iterator().hasNext()) {
                continue;
            }
            if (!(value instanceof Iterable<?>) && text(value).isBlank()) {
                continue;
            }
            result.putIfAbsent(key, value);
        }
    }

    private boolean hasBoundResource(Map<String, Object> bound, String required) {
        String requiredKey = required == null ? "" : required.trim();
        if (requiredKey.isBlank()) {
            return true;
        }
        for (Map.Entry<String, Object> entry : bound.entrySet()) {
            if (isBoundValue(entry.getValue()) && requiredKey.equals(entry.getKey())) {
                return true;
            }
        }
        return false;
    }

    private List<Object> candidateValues(Map<String, Object> semanticState, String nodeId, String required) {
        String requiredKey = required == null ? "" : required.trim();
        if (requiredKey.isBlank()) {
            return List.of();
        }
        List<Object> result = new ArrayList<>();
        addCandidateValue(result, runtimeFacts(semanticState, "candidates", null).get(requiredKey));
        addCandidateValue(result, runtimeFacts(semanticState, "candidates", nodeId).get(requiredKey));
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> confirmedNodeFormPatch(Map<String, Object> semanticState, String nodeId) {
        if (semanticState == null || semanticState.isEmpty() || nodeId == null || nodeId.isBlank()) {
            return Map.of();
        }
        Object rawConfirmed = semanticState.get("confirmed");
        if (!(rawConfirmed instanceof Map<?, ?> confirmed)) {
            return Map.of();
        }
        Object rawPatches = confirmed.get("nodeFormPatches");
        if (!(rawPatches instanceof Map<?, ?> patches)) {
            return Map.of();
        }
        Object rawPatch = patches.get(nodeId);
        if (!(rawPatch instanceof Map<?, ?> patch)) {
            return Map.of();
        }
        Object status = patch.get("status");
        if ("applied".equalsIgnoreCase(String.valueOf(status))) {
            return Map.of();
        }
        return (Map<String, Object>) patch;
    }

    private void addCandidateValue(List<Object> result, Object value) {
        if (!isBoundValue(value)) {
            return;
        }
        if (value instanceof Iterable<?> values) {
            for (Object item : values) {
                addCandidateValue(result, item);
            }
            return;
        }
        boolean exists = result.stream().anyMatch(existing -> text(existing).equals(text(value)));
        if (!exists) {
            result.add(value);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> runtimeFacts(Map<String, Object> semanticState, String sectionName, String nodeId) {
        if (semanticState == null || semanticState.isEmpty()) {
            return Map.of();
        }
        if (nodeId != null && !nodeId.isBlank()) {
            Object rawNodes = semanticState.get("nodes");
            if (rawNodes instanceof Map<?, ?> nodes) {
                Object rawNode = nodes.get(nodeId);
                if (rawNode instanceof Map<?, ?> node) {
                    Object rawSection = node.get(sectionName);
                    if (rawSection instanceof Map<?, ?> section) {
                        Object rawFacts = section.get("runtimeFacts");
                        if (rawFacts instanceof Map<?, ?> facts) {
                            return (Map<String, Object>) facts;
                        }
                    }
                }
            }
            return Map.of();
        }
        Object rawSection = semanticState.get(sectionName);
        if (!(rawSection instanceof Map<?, ?> section)) {
            return Map.of();
        }
        Object rawFacts = section.get("runtimeFacts");
        return rawFacts instanceof Map<?, ?> facts ? (Map<String, Object>) facts : Map.of();
    }

    private boolean isBoundValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Iterable<?> values) {
            return values.iterator().hasNext();
        }
        if (value instanceof Map<?, ?> values) {
            return !values.isEmpty();
        }
        return !text(value).isBlank();
    }

    private boolean isStructuralKey(String key) {
        return Set.of("id", "stepId", "name", "title", "componentType", "type", "purpose", "form", "suggestedForm", "suggested_form")
                .contains(key);
    }

    private boolean isRequirementDeclaration(String key) {
        return "requiredResources".equals(key)
                || "required_resources".equals(key)
                || "resourceRequirements".equals(key)
                || "resource_requirements".equals(key)
                || "requiredResourceKeys".equals(key)
                || "required_resource_keys".equals(key);
    }

    private List<String> distinct(List<String> values) {
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .toList();
    }

    private void collectEdges(Object rawEdges,
                              Map<String, List<String>> upstream,
                              Map<String, List<String>> downstream) {
        if (!(rawEdges instanceof Iterable<?> edges)) {
            return;
        }
        Map<String, Set<String>> upSets = new LinkedHashMap<>();
        Map<String, Set<String>> downSets = new LinkedHashMap<>();
        for (Object rawEdge : edges) {
            if (!(rawEdge instanceof Map<?, ?> edge)) {
                continue;
            }
            String from = firstText(edge.get("from"), edge.get("source"));
            String to = firstText(edge.get("to"), edge.get("target"));
            if (from.isBlank() || to.isBlank()) {
                continue;
            }
            downSets.computeIfAbsent(from, ignored -> new LinkedHashSet<>()).add(to);
            upSets.computeIfAbsent(to, ignored -> new LinkedHashSet<>()).add(from);
        }
        upSets.forEach((key, value) -> upstream.put(key, List.copyOf(value)));
        downSets.forEach((key, value) -> downstream.put(key, List.copyOf(value)));
    }

    private List<Map<String, Object>> components(Map<String, Object> flowPlan) {
        if (flowPlan == null || flowPlan.isEmpty()) {
            return List.of();
        }
        Object rawComponents = flowPlan.get("components");
        if (rawComponents instanceof Iterable<?> components) {
            return componentMaps(components, "", "");
        }
        return componentsFromSteps(flowPlan.get("steps"));
    }

    private List<Map<String, Object>> componentsFromSteps(Object rawSteps) {
        if (!(rawSteps instanceof Iterable<?> steps)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object rawStep : steps) {
            if (!(rawStep instanceof Map<?, ?> step) || !(step.get("components") instanceof Iterable<?> components)) {
                continue;
            }
            result.addAll(componentMaps(components, firstText(step.get("id")), firstText(step.get("title"))));
        }
        return result;
    }

    private List<Map<String, Object>> componentMaps(Iterable<?> components, String stepId, String stepTitle) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object rawComponent : components) {
            if (!(rawComponent instanceof Map<?, ?> component)) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            component.forEach((key, value) -> {
                if (key != null) {
                    item.put(String.valueOf(key), value);
                }
            });
            if (!stepId.isBlank()) {
                item.putIfAbsent("stepId", stepId);
            }
            if (!stepTitle.isBlank()) {
                item.putIfAbsent("stepTitle", stepTitle);
            }
            result.add(item);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, item) -> {
                if (key != null) {
                    result.put(String.valueOf(key), item);
                }
            });
            return result;
        }
        return Map.of();
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null && !text(value).isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        Object value = firstPresent(values);
        return value == null ? "" : text(value).trim();
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
