package com.nxin.framework.service.ai;

import java.util.Map;

public record ComponentPropertyMetadata(
        String fieldName,
        String displayName,
        String formJsonPath,
        String fieldType,
        Boolean required,
        String refType,
        Map<String, Object> constraints
) {
    public ComponentPropertyMetadata {
        constraints = constraints == null ? Map.of() : Map.copyOf(constraints);
    }
}
