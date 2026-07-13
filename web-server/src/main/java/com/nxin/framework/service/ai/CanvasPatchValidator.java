package com.nxin.framework.service.ai;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CanvasPatchValidator {
    @Autowired
    private ComponentFormSchemaService componentFormSchemaService;
    @Autowired
    private ComponentFormDefaultService componentFormDefaultService;

    public void validate(Map<String, Object> payload) {
        validate(payload, Map.of());
    }

    public void validate(Map<String, Object> payload, Map<String, Object> canvasGraph) {
        Object rawPatches = payload == null ? null : payload.get("patches");
        if (!(rawPatches instanceof List<?>)) {
            throw badRequest("AI 返回的节点补丁为空");
        }
        List<?> patches = (List<?>) rawPatches;
        if (patches.isEmpty()) {
            throw badRequest("AI 返回的节点补丁为空");
        }
        Set<String> componentTypes = new LinkedHashSet<>();
        for (Object patch : patches) {
            if (patch instanceof Map<?, ?> map && map.get("componentType") instanceof String type) {
                componentTypes.add(type);
            }
        }
        Map<String, Map<String, Object>> schemas = componentFormSchemaService.schemaMapByComponentTypes(componentTypes);
        for (Object patch : patches) {
            if (!(patch instanceof Map<?, ?> map)) {
                throw badRequest("AI 返回了非法节点补丁");
            }
            String op = stringValue(map.get("op"));
            String componentType = stringValue(map.get("componentType"));
            if (op.isBlank()) {
                reject("AI 节点补丁缺少 op");
            }
            if (requiresComponentType(op) && componentType.isBlank()) {
                reject("AI 节点补丁缺少 componentType");
            }
            switch (op) {
                case "update_form" -> validateUpdateForm(map, schemas.get(componentType));
                case "append_array_item" -> validateArrayPatch(map, schemas.get(componentType), true);
                case "replace_array" -> validateArrayPatch(map, schemas.get(componentType), true);
                case "append_node_after" -> validateAppendNode(map, schemas.get(componentType));
                case "add_node" -> validateAddNode(map, schemas.get(componentType));
                case "replace_node" -> validateReplaceNode(map, schemas.get(componentType));
                case "delete_node" -> validateNodeIdPatch(map, "delete_node");
                case "insert_node_between" -> validateInsertNodeBetween(map, schemas.get(componentType));
                case "add_edge" -> validateEdgeEndpoints(map, "add_edge");
                case "remove_edge" -> validateEdgeId(map, "remove_edge");
                case "rewire_edge" -> validateRewireEdge(map);
                default -> reject("AI 返回了不支持的节点补丁操作: " + op);
            }
        }
        validateGraphStructure(patches, canvasGraph);
    }

    private boolean requiresComponentType(String op) {
        return switch (op) {
            case "add_edge", "remove_edge", "rewire_edge", "delete_node" -> false;
            default -> true;
        };
    }

    private void validateUpdateForm(Map<?, ?> patch, Map<String, Object> schema) {
        if (stringValue(patch.get("nodeId")).isBlank()) {
            reject("update_form 缺少 nodeId");
        }
        validatePath(stringValue(patch.get("path")), schema);
    }

    private void validateArrayPatch(Map<?, ?> patch, Map<String, Object> schema, boolean applyDefaults) {
        if (stringValue(patch.get("nodeId")).isBlank()) {
            reject("数组补丁缺少 nodeId");
        }
        validatePath(stringValue(patch.get("path")), schema);
        if (applyDefaults) {
            applyArrayValueDefaults(patch.get("path"), patch.get("value"), schema);
        }
    }

    private void validateAppendNode(Map<?, ?> patch, Map<String, Object> schemaEnvelope) {
        if (stringValue(patch.get("afterNodeId")).isBlank()) {
            reject("append_node_after 缺少 afterNodeId");
        }
        if (!(patch.get("form") instanceof Map<?, ?>)) {
            throw badRequest("append_node_after 缺少 form");
        }
        applyFormDefaults(patch.get("form"), schemaEnvelope);
    }

    private void validateAddNode(Map<?, ?> patch, Map<String, Object> schemaEnvelope) {
        if (stringValue(patch.get("nodeId")).isBlank()) {
            reject("add_node 缺少 nodeId");
        }
        if (!(patch.get("form") instanceof Map<?, ?>)) {
            throw badRequest("add_node 缺少 form");
        }
        applyFormDefaults(patch.get("form"), schemaEnvelope);
    }

    private void validateReplaceNode(Map<?, ?> patch, Map<String, Object> schemaEnvelope) {
        if (stringValue(patch.get("nodeId")).isBlank()) {
            reject("replace_node 缺少 nodeId");
        }
        if (!(patch.get("form") instanceof Map<?, ?>)) {
            throw badRequest("replace_node 缺少 form");
        }
        applyFormDefaults(patch.get("form"), schemaEnvelope);
    }

    private void validateInsertNodeBetween(Map<?, ?> patch, Map<String, Object> schemaEnvelope) {
        if (stringValue(patch.get("sourceNodeId")).isBlank()) {
            reject("insert_node_between 缺少 sourceNodeId");
        }
        if (stringValue(patch.get("targetNodeId")).isBlank()) {
            reject("insert_node_between 缺少 targetNodeId");
        }
        if (stringValue(patch.get("nodeId")).isBlank()) {
            reject("insert_node_between 缺少 nodeId");
        }
        if (!(patch.get("form") instanceof Map<?, ?>)) {
            throw badRequest("insert_node_between 缺少 form");
        }
        applyFormDefaults(patch.get("form"), schemaEnvelope);
    }

    private void validateNodeIdPatch(Map<?, ?> patch, String op) {
        if (stringValue(patch.get("nodeId")).isBlank()) {
            reject(op + " 缺少 nodeId");
        }
    }

    private void validateEdgeEndpoints(Map<?, ?> patch, String op) {
        if (stringValue(patch.get("edgeId")).isBlank()) {
            reject(op + " 缺少 edgeId");
        }
        if (stringValue(patch.get("sourceNodeId")).isBlank()) {
            reject(op + " 缺少 sourceNodeId");
        }
        if (stringValue(patch.get("targetNodeId")).isBlank()) {
            reject(op + " 缺少 targetNodeId");
        }
    }

    private void validateEdgeId(Map<?, ?> patch, String op) {
        if (stringValue(patch.get("edgeId")).isBlank()) {
            reject(op + " 缺少 edgeId");
        }
    }

    private void validateRewireEdge(Map<?, ?> patch) {
        validateEdgeEndpoints(patch, "rewire_edge");
    }

    private void validateGraphStructure(List<?> patches, Map<String, Object> canvasGraph) {
        GraphIndex graph = GraphIndex.from(canvasGraph);
        if (graph.nodeIds().isEmpty()) {
            return;
        }
        Set<String> currentNodeIds = new HashSet<>(graph.nodeIds());
        Set<String> currentEdges = new HashSet<>(graph.edgeKeys());
        Set<String> addedEdges = new HashSet<>();
        for (Object rawPatch : patches) {
            if (!(rawPatch instanceof Map<?, ?> patch)) {
                continue;
            }
            String op = stringValue(patch.get("op"));
            switch (op) {
                case "add_node" -> currentNodeIds.add(stringValue(patch.get("nodeId")));
                case "replace_node" -> requireExistingNode(patch, "nodeId", "replace_node", graph);
                case "update_form", "append_array_item", "replace_array" ->
                        requireExistingNode(patch, "nodeId", op, graph);
                case "append_node_after" -> requireExistingNode(patch, "afterNodeId", "append_node_after", graph);
                case "insert_node_between" -> {
                    requireNodeIdPresent(patch, "sourceNodeId", "insert_node_between", currentNodeIds);
                    requireNodeIdPresent(patch, "targetNodeId", "insert_node_between", currentNodeIds);
                    currentNodeIds.add(stringValue(patch.get("nodeId")));
                }
                case "add_edge" -> {
                    requireNodeIdPresent(patch, "sourceNodeId", "add_edge", currentNodeIds);
                    requireNodeIdPresent(patch, "targetNodeId", "add_edge", currentNodeIds);
                    String edgeKey = edgeKey(patch.get("sourceNodeId"), patch.get("targetNodeId"));
                    if (currentEdges.contains(edgeKey) || !addedEdges.add(edgeKey)) {
                        reject("add_edge 不能重复连接已存在的边: " + edgeKey);
                    }
                }
                case "rewire_edge" -> {
                    requireNodeIdPresent(patch, "sourceNodeId", "rewire_edge", currentNodeIds);
                    requireNodeIdPresent(patch, "targetNodeId", "rewire_edge", currentNodeIds);
                }
                case "delete_node" -> validateDeleteNodeGraphSafety(patch, graph);
                default -> {
                }
            }
        }
    }

    private void requireExistingNode(Map<?, ?> patch, String key, String op, GraphIndex graph) {
        String nodeId = stringValue(patch.get(key));
        if (!graph.nodeIds().contains(nodeId)) {
            reject(op + " " + key + " 不存在于当前画布: " + nodeId);
        }
    }

    private void requireNodeIdPresent(Map<?, ?> patch, String key, String op, Set<String> nodeIds) {
        String nodeId = stringValue(patch.get(key));
        if (!nodeIds.contains(nodeId)) {
            reject(op + " " + key + " 不存在于当前画布: " + nodeId);
        }
    }

    private void validateDeleteNodeGraphSafety(Map<?, ?> patch, GraphIndex graph) {
        String nodeId = stringValue(patch.get("nodeId"));
        if (!graph.nodeIds().contains(nodeId)) {
            reject("delete_node nodeId 不存在于当前画布: " + nodeId);
        }
        boolean connected = graph.incoming(nodeId) > 0 || graph.outgoing(nodeId) > 0;
        boolean reconnectDeclared = booleanValue(patch.get("reconnect"))
                || !stringValue(patch.get("strategy")).isBlank();
        if (connected && !reconnectDeclared) {
            reject("delete_node 会断开已有上下游连接，需要声明 reconnect 或 strategy: " + nodeId);
        }
    }

    private String edgeKey(Object sourceNodeId, Object targetNodeId) {
        return stringValue(sourceNodeId) + " -> " + stringValue(targetNodeId);
    }

    @SuppressWarnings("unchecked")
    private void applyFormDefaults(Object rawForm, Map<String, Object> schemaEnvelope) {
        if (componentFormDefaultService == null || schemaEnvelope == null || !(rawForm instanceof Map<?, ?> form)) {
            return;
        }
        componentFormDefaultService.applyPropertyDefaults((Map<String, Object>) form, schemaEnvelope.get("propertyPaths"));
    }

    @SuppressWarnings("unchecked")
    private void applyArrayValueDefaults(Object rawPath, Object rawValue, Map<String, Object> schemaEnvelope) {
        if (componentFormDefaultService == null || schemaEnvelope == null) {
            return;
        }
        String path = stringValue(rawPath);
        String key = path.startsWith("$.") ? path.substring(2).replaceAll("\\[\\*].*$", "") : "";
        if (key.isBlank()) {
            return;
        }
        Map<String, Object> wrapper = new java.util.LinkedHashMap<>();
        if (rawValue instanceof List<?> values) {
            wrapper.put(key, values);
        } else if (rawValue instanceof Map<?, ?> item) {
            wrapper.put(key, java.util.List.of(item));
        } else {
            return;
        }
        componentFormDefaultService.applyPropertyDefaults(wrapper, schemaEnvelope.get("propertyPaths"));
    }

    private void validatePath(String path, Map<String, Object> schemaEnvelope) {
        if (path.isBlank() || !path.startsWith("$.")) {
            reject("节点补丁 path 必须是 $. 开头的 form_json_path");
        }
        if (schemaEnvelope == null) {
            return;
        }
        Object rawPaths = schemaEnvelope.get("propertyPaths");
        if (rawPaths instanceof List<?> paths) {
            boolean matched = paths.stream()
                    .filter(Map.class::isInstance)
                    .map(Map.class::cast)
                    .map(item -> item.get("formJsonPath"))
                    .anyMatch(path::equals);
            if (matched) {
                return;
            }
        }
        Object rawSchema = schemaEnvelope.get("formSchema");
        if (rawSchema instanceof Map<?, ?> schema && !schemaContainsPath(schema, path)) {
            reject("节点补丁 path 不在组件 form_schema 中: " + path);
        }
    }

    private boolean schemaContainsPath(Map<?, ?> schema, String path) {
        String relative = path.substring(2);
        String[] parts = relative.split("\\.");
        Map<?, ?> current = schema;
        for (String part : parts) {
            String key = part.endsWith("[*]") ? part.substring(0, part.length() - 3) : part;
            Object properties = current.get("properties");
            if (!(properties instanceof Map<?, ?> propMap)) {
                return false;
            }
            Object next = propMap.get(key);
            if (!(next instanceof Map<?, ?> nextMap)) {
                return false;
            }
            current = nextMap;
            if (part.endsWith("[*]")) {
                Object items = current.get("items");
                if (!(items instanceof Map<?, ?> itemMap)) {
                    return false;
                }
                current = itemMap;
            }
        }
        return true;
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(stringValue(value));
    }

    private void reject(String message) {
        throw badRequest(message);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private record GraphIndex(Set<String> nodeIds, Set<String> edgeKeys, Map<String, Integer> incoming, Map<String, Integer> outgoing) {
        static GraphIndex from(Map<String, Object> canvasGraph) {
            Set<String> nodeIds = new HashSet<>();
            Map<String, Integer> incoming = new java.util.HashMap<>();
            Map<String, Integer> outgoing = new java.util.HashMap<>();
            Object rawNodes = canvasGraph == null ? null : canvasGraph.get("nodes");
            if (rawNodes instanceof List<?> nodes) {
                for (Object rawNode : nodes) {
                    if (rawNode instanceof Map<?, ?> node) {
                        String id = stringValueStatic(node.get("id"));
                        if (!id.isBlank()) {
                            nodeIds.add(id);
                            incoming.put(id, listSize(node.get("incoming")));
                            outgoing.put(id, listSize(node.get("outgoing")));
                        }
                    }
                }
            }
            Set<String> edgeKeys = new HashSet<>();
            Object rawEdges = canvasGraph == null ? null : canvasGraph.get("edges");
            if (rawEdges instanceof List<?> edges) {
                for (Object rawEdge : edges) {
                    if (rawEdge instanceof Map<?, ?> edge) {
                        String from = firstNonBlankStatic(edge.get("from"), edge.get("source"), edge.get("sourceNodeId"));
                        String to = firstNonBlankStatic(edge.get("to"), edge.get("target"), edge.get("targetNodeId"));
                        if (!from.isBlank() && !to.isBlank()) {
                            edgeKeys.add(from + " -> " + to);
                            outgoing.merge(from, 1, Integer::sum);
                            incoming.merge(to, 1, Integer::sum);
                        }
                    }
                }
            }
            return new GraphIndex(nodeIds, edgeKeys, incoming, outgoing);
        }

        int incoming(String nodeId) {
            return incoming.getOrDefault(nodeId, 0);
        }

        int outgoing(String nodeId) {
            return outgoing.getOrDefault(nodeId, 0);
        }

        private static int listSize(Object value) {
            return value instanceof List<?> list ? list.size() : 0;
        }

        private static String firstNonBlankStatic(Object... values) {
            for (Object value : values) {
                String text = stringValueStatic(value);
                if (!text.isBlank()) {
                    return text;
                }
            }
            return "";
        }

        private static String stringValueStatic(Object value) {
            return value == null ? "" : String.valueOf(value).trim();
        }
    }
}
