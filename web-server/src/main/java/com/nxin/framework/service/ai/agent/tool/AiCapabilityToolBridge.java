package com.nxin.framework.service.ai.agent.tool;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nxin.framework.service.ai.agent.AiAgentRequest;
import com.nxin.framework.service.ai.agent.AiAgentResult;
import com.nxin.framework.service.ai.capability.AiCapabilityRegistry;
import com.nxin.framework.service.ai.capability.AiToolCall;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class AiCapabilityToolBridge {
    private final AiCapabilityRegistry capabilityRegistry;
    private final ObjectMapper objectMapper;
    private final ConcurrentMap<String, AiToolResult> lastResults = new ConcurrentHashMap<>();

    public AiCapabilityToolBridge(AiCapabilityRegistry capabilityRegistry, ObjectMapper objectMapper) {
        this.capabilityRegistry = capabilityRegistry;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper.copy();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    public List<AiToolDefinition> definitions(AiAgentRequest request) {
        if (capabilityRegistry == null || request == null) {
            return List.of();
        }
        return capabilityRegistry.definitions(context(request));
    }

    public ToolCallback toToolCallback(AiAgentRequest request, AiToolDefinition definition) {
        return toToolCallback(request, definition, 0);
    }

    public ToolCallback toToolCallback(AiAgentRequest request, AiToolDefinition definition, int maxObservationChars) {
        return new BridgedToolCallback(request, definition, maxObservationChars);
    }

    public void clearLastResult(AiAgentRequest request) {
        String key = requestKey(request);
        if (key != null) {
            lastResults.remove(key);
        }
    }

    public Optional<AiToolResult> lastResult(AiAgentRequest request) {
        String key = requestKey(request);
        if (key == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(lastResults.get(key));
    }

    public AiAgentResult invoke(AiAgentRequest request, String toolName, Map<String, Object> arguments, String reason) {
        if (capabilityRegistry == null || request == null || toolName == null || toolName.isBlank()) {
            return AiAgentResult.skipped("tool_bridge_unavailable");
        }
        AiToolResult result = capabilityRegistry.execute(new AiToolCall(
                toolName,
                arguments == null ? Map.of() : arguments,
                0.9,
                reason == null ? "Spring AI Alibaba Agent Tool Call" : reason
        ), context(request));
        String key = requestKey(request);
        if (key != null && result != null) {
            lastResults.put(key, result);
        }
        return AiAgentResult.handled(result, "tool_result");
    }

    private AiToolContext context(AiAgentRequest request) {
        return new AiToolContext(request.session(), request.chat(), request.nodeContext(), request.semanticState());
    }

    private final class BridgedToolCallback implements ToolCallback {
        private final AiAgentRequest request;
        private final AiToolDefinition definition;
        private final int maxObservationChars;

        private BridgedToolCallback(AiAgentRequest request, AiToolDefinition definition, int maxObservationChars) {
            this.request = request;
            this.definition = definition;
            this.maxObservationChars = maxObservationChars;
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return DefaultToolDefinition.builder()
                    .name(springToolName(definition.name()))
                    .description(definition.description())
                    .inputSchema(toSchema(definition.inputSchema()))
                    .build();
        }

        @Override
        public String call(String toolInput) {
            Map<String, Object> arguments = parseArguments(toolInput);
            AiAgentResult result = invoke(request, definition.name(), arguments, "Spring AI ToolCallback");
            try {
                return truncateObservation(objectMapper.writeValueAsString(observation(result.result())), maxObservationChars);
            } catch (Exception ignored) {
                return truncateObservation(String.valueOf(observation(result.result())), maxObservationChars);
            }
        }
    }

    private Map<String, Object> observation(AiToolResult result) {
        if (result == null) {
            return Map.of("status", "empty");
        }
        if (result.applicable()) {
            return Map.of(
                    "status", "applied_suggestion",
                    "stop", true,
                    "resultType", result.type().name()
            );
        }
        Map<String, Object> payload = result.payload() == null ? Map.of() : result.payload();
        Map<String, Object> facts = compactFacts(payload);
        if (!facts.isEmpty()) {
            Map<String, Object> observation = new LinkedHashMap<>();
            observation.put("status", "facts");
            observation.putAll(facts);
            return observation;
        }
        return Map.of(
                "status", "text",
                "text", result.text() == null ? "" : result.text()
        );
    }

    private Map<String, Object> compactFacts(Map<String, Object> payload) {
        Map<String, Object> facts = new LinkedHashMap<>();
        List<String> tables = names(payload.get("tables"), "tableName", "name");
        List<String> fields = names(payload.get("fields"), "fieldName", "columnName", "name");
        if (!tables.isEmpty()) {
            facts.put("tables", tables);
        }
        if (!fields.isEmpty()) {
            facts.put("fields", fields);
        }
        return facts;
    }

    private List<String> names(Object raw, String... preferredKeys) {
        if (!(raw instanceof Iterable<?> iterable)) {
            String value = name(raw, preferredKeys);
            return value.isBlank() ? List.of() : List.of(value);
        }
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        for (Object item : iterable) {
            String value = name(item, preferredKeys);
            if (!value.isBlank() && !result.contains(value)) {
                result.add(value);
            }
            if (result.size() >= 40) {
                break;
            }
        }
        return result;
    }

    private String name(Object raw, String... preferredKeys) {
        if (raw instanceof Map<?, ?> map) {
            for (String key : preferredKeys) {
                Object value = map.get(key);
                if (value != null && !String.valueOf(value).isBlank()) {
                    return String.valueOf(value).trim();
                }
            }
            return "";
        }
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    private String truncateObservation(String observation, int maxChars) {
        if (observation == null) {
            return "";
        }
        if (maxChars <= 0 || observation.length() <= maxChars) {
            return observation;
        }
        return observation.substring(0, maxChars) + "...";
    }

    private String toSchema(Map<String, Object> schema) {
        try {
            return objectMapper.writeValueAsString(normalizeSchema(schema));
        } catch (Exception ignored) {
            return "{\"type\":\"object\",\"properties\":{}}";
        }
    }

    private Map<String, Object> normalizeSchema(Map<String, Object> schema) {
        if (schema == null || schema.isEmpty()) {
            return Map.of("type", "object", "properties", Map.of());
        }
        Object type = schema.get("type");
        if ("object".equals(type)) {
            Map<String, Object> normalized = new LinkedHashMap<>(schema);
            if (!(normalized.get("properties") instanceof Map<?, ?>)) {
                normalized.put("properties", Map.of());
            }
            return normalized;
        }
        Map<String, Object> properties = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : schema.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.isBlank()) {
                continue;
            }
            properties.put(key, normalizeProperty(entry.getValue()));
        }
        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("type", "object");
        normalized.put("properties", properties);
        return normalized;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeProperty(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> property = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    property.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
            return property;
        }
        return Map.of("description", value == null ? "" : String.valueOf(value));
    }

    private Map<String, Object> parseArguments(String toolInput) {
        if (toolInput == null || toolInput.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(toolInput, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ignored) {
            return Map.of("input", toolInput);
        }
    }

    private String springToolName(String name) {
        if (name == null || name.isBlank()) {
            return "nxin_tool";
        }
        String normalized = name.trim().replaceAll("[^A-Za-z0-9_-]", "_");
        if (!Character.isLetter(normalized.charAt(0)) && normalized.charAt(0) != '_') {
            normalized = "tool_" + normalized;
        }
        return normalized;
    }

    private String requestKey(AiAgentRequest request) {
        if (request == null || request.chat() == null) {
            return null;
        }
        String requestId = request.chat().getRequestId();
        if (requestId == null || requestId.isBlank()) {
            return null;
        }
        return requestId;
    }
}
