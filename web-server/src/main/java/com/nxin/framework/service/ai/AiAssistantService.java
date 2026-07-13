package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.kettle.ComponentMeta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiAssistantService {

    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AiComponentCatalogService componentCatalogService;
    @Autowired
    private AiPromptBuilder promptBuilder;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private AiResponseParser responseParser;
    @Autowired
    private AiConversationIntentClassifier conversationIntentClassifier;

    public record AiResponse(
            String text,
            String commandType,
            Map<String, Object> commandPayload,
            String canvasXml,
            String promptVersions
    ) {
        public AiResponse(String text,
                          String commandType,
                          Map<String, Object> commandPayload,
                          String canvasXml) {
            this(text, commandType, commandPayload, canvasXml, null);
        }
    }

    public List<ComponentMeta> listAllComponents() {
        return componentCatalogService.listAllComponents();
    }

    public List<Map<String, Object>> listAllComponentsWithProperties() {
        return componentCatalogService.listAllComponentsWithProperties();
    }

    public String buildSystemPrompt(String userMessage) {
        return promptBuilder.buildSystemPrompt(userMessage);
    }

    public AiResponse respond(String userMessage, String shellCategory) {
        return respond(userMessage, shellCategory, null);
    }

    public AiResponse respond(String userMessage, String shellCategory, AiChatDtos.Chat request) {
        String trimmed = userMessage == null ? "" : userMessage.trim();
        String intent = classifyIntent(trimmed);
        return respondWithModel(trimmed, intent, request);
    }

    public AiResponse respondDesignAdvice(String userMessage, String shellCategory, AiChatDtos.Chat request) {
        String trimmed = userMessage == null ? "" : userMessage.trim();
        AiResponse response = respondWithModel(trimmed, "design_advice", request);
        Map<String, Object> formSuggestions = extractFormSuggestions(response.text());
        if (formSuggestions != null) {
            String cleanText = stripSuggestionJson(response.text());
            Map<String, Object> payload = new LinkedHashMap<>();
            Object suggestions = formSuggestions.get("suggestions");
            payload.put("suggestions", suggestions instanceof List<?> ? suggestions : List.of());
            payload.put("explanation", formSuggestions.getOrDefault("explanation", cleanText));
            payload.put("confidence", formSuggestions.getOrDefault("confidence", 0.8));
            payload.put("hasMetadata", true);
            return new AiResponse(cleanText, "node_form_suggestion", payload, null, response.promptVersions());
        }
        return response;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractFormSuggestions(String text) {
        if (text == null || text.isBlank()) return null;
        String search = text;
        int codeBlock = text.indexOf("```json");
        if (codeBlock >= 0) {
            int jsonStart = text.indexOf('\n', codeBlock);
            int codeBlockEnd = text.indexOf("```", jsonStart + 1);
            if (jsonStart >= 0 && codeBlockEnd > jsonStart) {
                search = text.substring(jsonStart + 1, codeBlockEnd).trim();
            }
        }
        int braceStart = search.indexOf('{');
        while (braceStart >= 0) {
            int braceEnd = findMatchingBrace(search, braceStart);
            if (braceEnd > braceStart) {
                String candidate = search.substring(braceStart, braceEnd + 1);
                try {
                    Map<String, Object> json = objectMapper.readValue(candidate, new TypeReference<>() {});
                    if (json.containsKey("suggestions") && json.get("suggestions") instanceof List) {
                        return json;
                    }
                    if (json.containsKey("form_patch") && json.get("form_patch") instanceof Map<?, ?> formPatch) {
                        Map<String, Object> suggestion = new LinkedHashMap<>();
                        suggestion.put("title", "应用 AI 建议");
                        suggestion.put("targetPath", "$");
                        suggestion.put("value", formPatch);
                        suggestion.put("explanation", json.getOrDefault("explanation", "将 AI 返回的配置补丁应用到当前表单"));
                        Map<String, Object> converted = new LinkedHashMap<>();
                        converted.put("suggestions", List.of(suggestion));
                        converted.put("explanation", json.getOrDefault("explanation", ""));
                        return converted;
                    }
                } catch (JsonProcessingException ignored) {
                }
            }
            braceStart = search.indexOf('{', braceStart + 1);
        }
        return null;
    }

    private int findMatchingBrace(String text, int start) {
        int depth = 0;
        boolean inString = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
                inString = !inString;
            } else if (!inString) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return -1;
    }

    private String stripSuggestionJson(String text) {
        if (text == null) return "";
        String result = text;
        int codeBlock = result.indexOf("```json");
        while (codeBlock >= 0) {
            int blockEnd = result.indexOf("```", codeBlock + 7);
            if (blockEnd < 0) break;
            String block = result.substring(codeBlock, blockEnd + 3);
            if (block.contains("form_patch") || block.contains("suggestions")) {
                result = result.substring(0, codeBlock) + result.substring(blockEnd + 3);
            }
            codeBlock = result.indexOf("```json", codeBlock + 1);
        }
        int braceStart = result.indexOf('{');
        while (braceStart >= 0) {
            int braceEnd = findMatchingBrace(result, braceStart);
            if (braceEnd <= braceStart) {
                break;
            }
            String candidate = result.substring(braceStart, braceEnd + 1);
            if (candidate.contains("\"suggestions\"") || candidate.contains("\"form_patch\"")) {
                result = result.substring(0, braceStart) + result.substring(braceEnd + 1);
                braceStart = result.indexOf('{');
            } else {
                braceStart = result.indexOf('{', braceStart + 1);
            }
        }
        return result.trim();
    }

    private String classifyIntent(String message) {
        if (message.isEmpty()) {
            return null;
        }
        if (conversationIntentClassifier == null) {
            return null;
        }
        Map<String, Object> intent = conversationIntentClassifier.classifyText(message, null, null);
        return "design_advice".equals(String.valueOf(intent.get("action"))) ? "design_advice" : null;
    }

    private AiResponse respondWithModel(String userMessage, String defaultCommandType, AiChatDtos.Chat request) {
        String systemPrompt = promptBuilder.buildSystemPrompt(userMessage, defaultCommandType, request);
        String promptVersions = promptBuilder.getVersionSnapshot();
        String modelResponse = modelClient.complete(systemPrompt, userMessage);
        return responseParser.parseModelResponse(modelResponse, promptVersions, defaultCommandType);
    }
}
