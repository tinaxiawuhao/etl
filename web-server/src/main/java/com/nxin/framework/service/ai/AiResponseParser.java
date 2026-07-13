package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class AiResponseParser {
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");
    private static final Pattern ANY_CODE_BLOCK = Pattern.compile("(?s)```.*?```");
    private static final String DESIGN_ADVICE = "design_advice";
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired
    private CanvasXmlBuilder canvasXmlBuilder;

    public AiAssistantService.AiResponse parseModelResponse(String response, String promptVersions) {
        return parseModelResponse(response, promptVersions, null);
    }

    public AiAssistantService.AiResponse parseModelResponse(String response,
                                                            String promptVersions,
                                                            String defaultCommandType) {
        if (DESIGN_ADVICE.equals(defaultCommandType)) {
            return new AiAssistantService.AiResponse(
                    sanitizeDisplayText(response),
                    DESIGN_ADVICE,
                    Map.of(),
                    null,
                    promptVersions
            );
        }
        Map<String, Object> jsonPayload = extractJsonPayload(response);
        if (jsonPayload != null) {
            Object type = jsonPayload.get("type");
            if ("ask_clarification".equals(type)) {
                jsonPayload.remove("type");
                return new AiAssistantService.AiResponse(
                        "",
                        "ask_clarification",
                        jsonPayload,
                        null,
                        promptVersions
                );
            }
            if (isCanvasPayload(jsonPayload)) {
                try {
                    return new AiAssistantService.AiResponse(
                            "",
                            "canvas_xml",
                            Map.of(),
                            canvasXmlBuilder.build(objectMapper.writeValueAsString(jsonPayload)),
                            promptVersions
                    );
                } catch (Exception ignored) {
                    // 继续走旧格式兜底。
                }
            }
        }
        Map<String, Object> clarification = extractClarification(response);
        if (clarification != null) {
            return new AiAssistantService.AiResponse(
                    "",
                    "ask_clarification",
                    clarification,
                    null,
                    promptVersions
            );
        }
        String xml = extractCanvasJson(response);
        String displayText = xml == null ? sanitizeDisplayText(response) : "";
        return new AiAssistantService.AiResponse(
                displayText,
                xml == null ? null : "canvas_xml",
                Map.of(),
                xml,
                promptVersions
        );
    }

    private String extractCanvasJson(String response) {
        if (response == null || response.isBlank()) {
            return null;
        }
        var matcher = JSON_CODE_BLOCK.matcher(response);
        while (matcher.find()) {
            String jsonText = matcher.group(1).trim();
            if (jsonText.contains("\"canvas\"") && jsonText.contains("\"cells\"")) {
                try {
                    return canvasXmlBuilder.build(jsonText);
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    private Map<String, Object> extractJsonPayload(String response) {
        if (response == null || response.isBlank()) {
            return null;
        }
        String candidate = extractJsonCandidate(response);
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(candidate, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ignored) {
            return null;
        }
    }

    private String extractJsonCandidate(String response) {
        var matcher = JSON_CODE_BLOCK.matcher(response);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        String candidate = response.trim();
        int start = candidate.indexOf('{');
        int end = candidate.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return candidate.substring(start, end + 1);
        }
        return null;
    }

    private boolean isCanvasPayload(Map<String, Object> payload) {
        Object canvas = payload.get("canvas");
        return canvas instanceof Map<?, ?> canvasMap && canvasMap.get("cells") instanceof List<?>;
    }

    private Map<String, Object> extractClarification(String response) {
        if (response == null || response.isBlank()) {
            return null;
        }
        var matcher = JSON_CODE_BLOCK.matcher(response);
        while (matcher.find()) {
            Map<String, Object> payload = parseClarification(matcher.group(1).trim());
            if (payload != null) {
                return payload;
            }
        }
        return parseClarification(response.trim());
    }

    private Map<String, Object> parseClarification(String candidate) {
        if (candidate == null || !candidate.contains("ask_clarification")) {
            return null;
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(
                    candidate,
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    }
            );
            if ("ask_clarification".equals(payload.get("type"))) {
                payload.remove("type");
                return payload;
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private String removeCodeBlocks(String response) {
        if (response == null) {
            return "";
        }
        return ANY_CODE_BLOCK.matcher(response).replaceAll("").trim();
    }

    private String sanitizeDisplayText(String response) {
        String text = removeCodeBlocks(response);
        if (looksLikeStructuredPayload(text)) {
            return "";
        }
        return text;
    }

    private boolean looksLikeStructuredPayload(String text) {
        if (text == null) {
            return false;
        }
        String trimmed = text.trim();
        return trimmed.startsWith("{")
                || trimmed.startsWith("[")
                || trimmed.startsWith("<")
                || trimmed.startsWith("```");
    }
}
