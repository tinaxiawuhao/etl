package com.nxin.framework.service.ai.capability;

import java.util.Map;

public record AiToolResult(
        Type type,
        String text,
        Map<String, Object> payload
) {
    public enum Type {
        FORM_SUGGESTION,
        COMMAND,
        TEXT
    }

    public boolean readOnly() {
        return type == Type.TEXT;
    }

    public boolean applicable() {
        return type == Type.FORM_SUGGESTION || type == Type.COMMAND;
    }

    public static AiToolResult formSuggestion(String text, Map<String, Object> payload) {
        return new AiToolResult(Type.FORM_SUGGESTION, text, withInteraction(payload, false, true, "node_form_suggestion"));
    }

    public static AiToolResult text(String text) {
        return new AiToolResult(Type.TEXT, text, withInteraction(Map.of(), true, false, "text"));
    }

    public static AiToolResult text(String text, Map<String, Object> payload) {
        return new AiToolResult(Type.TEXT, text, withInteraction(payload, true, false, "text"));
    }

    public static AiToolResult command(String text,
                                       String commandType,
                                       Map<String, Object> commandPayload,
                                       String canvasXml,
                                       String promptVersions) {
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("commandType", commandType);
        payload.put("commandPayload", commandPayload == null ? Map.of() : commandPayload);
        if (canvasXml != null) {
            payload.put("canvasXml", canvasXml);
        }
        if (promptVersions != null) {
            payload.put("promptVersions", promptVersions);
        }
        return new AiToolResult(Type.COMMAND, text, withInteraction(payload, false, true, commandType));
    }

    private static Map<String, Object> withInteraction(Map<String, Object> source,
                                                       boolean readOnly,
                                                       boolean applicable,
                                                       String applyMode) {
        Map<String, Object> payload = new java.util.LinkedHashMap<>(source == null ? Map.of() : source);
        payload.put("readOnly", readOnly);
        payload.put("applicable", applicable);
        payload.put("applyMode", applyMode == null ? "" : applyMode);
        return payload;
    }
}
