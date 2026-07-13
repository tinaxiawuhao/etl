package com.nxin.framework.service.ai;

import java.util.List;
import java.util.Map;

public record ComponentMetadata(
        String componentType,
        String componentName,
        Map<String, Object> formSchema,
        List<ComponentPropertyMetadata> properties
) {
    public ComponentMetadata {
        formSchema = formSchema == null ? Map.of() : Map.copyOf(formSchema);
        properties = properties == null ? List.of() : List.copyOf(properties);
    }

    public static ComponentMetadata empty(String componentType) {
        return new ComponentMetadata(componentType, "", Map.of(), List.of());
    }
}
