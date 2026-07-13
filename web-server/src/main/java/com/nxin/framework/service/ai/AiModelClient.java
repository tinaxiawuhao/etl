package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.config.AiModelProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiModelClient {

    private static final Logger log = LoggerFactory.getLogger(AiModelClient.class);

    @Autowired
    private AiModelProperties aiModelProperties;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private SysConfigService sysConfigService;

    private RestClient restClient;

    /** 当前生效的运行时配置（优先 DB，fallback YAML） */
    private volatile String currentBaseUrl;
    private volatile String currentApiKey;
    private volatile String currentModel;
    private volatile int currentMaxTokens;
    private volatile double currentTemperature;
    private volatile int currentTimeout;

    @PostConstruct
    void init() {
        rebuildClient();
    }

    /**
     * 从配置中心读取 AI 配置并重建 RestClient。
     * 若 DB 中有 apiKey 则使用 DB 值，否则 fallback 到 YAML 配置。
     */
    public synchronized void rebuildClient() {
        currentBaseUrl = orDefault(sysConfigService.get("ai.model.base-url"), aiModelProperties.getBaseUrl());
        currentApiKey = orDefault(sysConfigService.get("ai.model.api-key"), aiModelProperties.getApiKey());
        currentModel = orDefault(sysConfigService.get("ai.model.model"), aiModelProperties.getModel());
        currentMaxTokens = parseIntOr(sysConfigService.get("ai.model.max-tokens"), aiModelProperties.getMaxTokens());
        currentTemperature = parseDoubleOr(sysConfigService.get("ai.model.temperature"), aiModelProperties.getTemperature());
        currentTimeout = parseIntOr(sysConfigService.get("ai.model.timeout"), aiModelProperties.getTimeout());

        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(currentTimeout));
        restClient = RestClient.builder()
                .baseUrl(currentBaseUrl)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + currentApiKey)
                .build();

        log.info("AI 模型客户端已重建：baseUrl={}, model={}, apiKey={}",
                currentBaseUrl, currentModel,
                currentApiKey != null && !currentApiKey.isEmpty() ? "***configured***" : "***empty***");
    }

    public String complete(String systemPrompt, String userMessage) {
        return complete(systemPrompt, userMessage, null);
    }

    public String complete(String systemPrompt, String userMessage, String purpose) {
        return complete(systemPrompt, userMessage, purpose, List.of());
    }

    public String complete(String systemPrompt, String userMessage, String purpose, List<ChatMessage> history) {
        if (currentApiKey == null || currentApiKey.isBlank()) {
            throw new IllegalStateException("AI 模型 API 密钥未配置，请联系管理员配置。");
        }
        try {
            List<Map<String, String>> messages = new java.util.ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt));
            for (ChatMessage item : history == null ? List.<ChatMessage>of() : history) {
                if (item == null || item.role() == null || item.role().isBlank()
                        || item.content() == null || item.content().isBlank()) {
                    continue;
                }
                messages.add(Map.of("role", item.role(), "content", item.content()));
            }
            messages.add(Map.of("role", "user", "content", userMessage));
            Map<String, Object> requestBody = new LinkedHashMap<>();
            requestBody.put("model", currentModel);
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", currentMaxTokens);
            requestBody.put("temperature", currentTemperature);

            AiLlmUsageTracker.recordCall(resolvePurpose(purpose), systemPrompt, userMessage);
            String responseJson = restClient.post()
                    .uri("/v1/chat/completions")
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(responseJson);
            recordUsage(root);
            String content = root.path("choices").path(0)
                    .path("message").path("content").asText("");
            AiLlmUsageTracker.recordResponse(content);
            return content;
        } catch (Exception error) {
            log.error("AI 模型调用失败", error);
            throw new IllegalStateException("AI 服务暂时不可用，请稍后重试。", error);
        }
    }

    public record ChatMessage(String role, String content) {
    }

    // ─── 工具方法 ─────────────────────────────────────────────────────

    private String orDefault(String dbValue, String yamlDefault) {
        return (dbValue != null && !dbValue.isBlank()) ? dbValue : yamlDefault;
    }

    private int parseIntOr(String value, int defaultValue) {
        if (value == null || value.isBlank()) return defaultValue;
        try { return Integer.parseInt(value.trim()); } catch (NumberFormatException e) { return defaultValue; }
    }

    private double parseDoubleOr(String value, double defaultValue) {
        if (value == null || value.isBlank()) return defaultValue;
        try { return Double.parseDouble(value.trim()); } catch (NumberFormatException e) { return defaultValue; }
    }

    private void recordUsage(JsonNode root) {
        JsonNode usage = root.path("usage");
        long inputTokens = usage.path("prompt_tokens").asLong(0);
        long outputTokens = usage.path("completion_tokens").asLong(0);
        long totalTokens = usage.path("total_tokens").asLong(inputTokens + outputTokens);
        AiLlmUsageTracker.recordUsage(
                inputTokens,
                outputTokens,
                totalTokens
        );
    }

    private String resolvePurpose(String explicitPurpose) {
        if (explicitPurpose != null && !explicitPurpose.isBlank()) {
            return explicitPurpose;
        }
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        for (StackTraceElement element : stack) {
            String className = element.getClassName();
            if (className.equals(Thread.class.getName())
                    || className.equals(AiModelClient.class.getName())) {
                continue;
            }
            int lastDot = className.lastIndexOf('.');
            String simpleClassName = lastDot >= 0 ? className.substring(lastDot + 1) : className;
            return simpleClassName + "." + element.getMethodName();
        }
        return "unknown";
    }
}
