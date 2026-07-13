package com.nxin.framework.service.ai.ir;

import java.util.Map;

public record PdiIntentEnvelope(
        String intentType,
        Map<String, Object> payload
) {
    public PdiIntentEnvelope {
        intentType = intentType == null ? "" : intentType.trim();
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }

    public static PdiIntentEnvelope from(NodeSemanticIntent intent) {
        if (intent == null) {
            return new PdiIntentEnvelope("", Map.of());
        }
        return new PdiIntentEnvelope(intent.intentType(), intent.payload());
    }

    public NodeSemanticIntent toSemanticIntent() {
        return new NodeSemanticIntent(
                intentType,
                payload,
                Map.of(),
                0.0,
                "",
                "",
                java.util.List.of()
        );
    }
}
