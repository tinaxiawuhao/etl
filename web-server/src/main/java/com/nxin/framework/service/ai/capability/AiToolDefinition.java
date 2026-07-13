package com.nxin.framework.service.ai.capability;

import java.util.Map;

public record AiToolDefinition(
        String name,
        String description,
        Map<String, Object> inputSchema,
        AiToolMetadata metadata
) {
    public AiToolDefinition(String name, String description, Map<String, Object> inputSchema) {
        this(name, description, inputSchema, AiToolMetadata.defaults());
    }

    public AiToolDefinition {
        inputSchema = inputSchema == null ? Map.of() : Map.copyOf(inputSchema);
        metadata = metadata == null ? AiToolMetadata.defaults() : metadata;
    }
}
