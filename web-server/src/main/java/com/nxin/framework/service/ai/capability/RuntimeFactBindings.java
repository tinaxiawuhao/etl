package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.NodeRuntimeFactResolver;

public final class RuntimeFactBindings {
    private RuntimeFactBindings() {
    }

    public static NodeRuntimeFactResolver.NodeRuntimeFact fact(NodeRuntimeFactResolver resolver,
                                                        AiToolContext context,
                                                        String resourceType) {
        if (resolver == null || resourceType == null || resourceType.isBlank()) {
            return NodeRuntimeFactResolver.NodeRuntimeFact.empty();
        }
        return resolver.fact(context, resourceType);
    }

    public static Long longFact(NodeRuntimeFactResolver resolver,
                         AiToolContext context,
                         String resourceType) {
        return fact(resolver, context, resourceType).longValue();
    }

    public static String textFact(NodeRuntimeFactResolver resolver,
                           AiToolContext context,
                           String resourceType) {
        return fact(resolver, context, resourceType).textValue();
    }
}
