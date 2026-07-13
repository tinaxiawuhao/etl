package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.config.AiVectorProperties;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EmbeddingClient {
    private static final int MAX_EMBEDDING_BATCH_SIZE = 10;

    @Autowired
    private AiVectorProperties properties;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private SysConfigService sysConfigService;

    private RestClient restClient;
    private volatile String currentBaseUrl;
    private volatile String currentApiKey;
    private volatile String currentModel;
    private volatile int currentTimeout;

    @PostConstruct
    void init() {
        rebuildClient();
    }

    public synchronized void rebuildClient() {
        currentBaseUrl = orDefault(sysConfigService.get("ai.vector.embedding.base-url"), properties.getEmbedding().getBaseUrl());
        currentApiKey = orDefault(sysConfigService.get("ai.vector.embedding.api-key"), properties.getEmbedding().getApiKey());
        currentModel = orDefault(sysConfigService.get("ai.vector.embedding.model"), properties.getEmbedding().getModel());
        currentTimeout = parseIntOr(sysConfigService.get("ai.vector.embedding.timeout"), properties.getEmbedding().getTimeoutSeconds());

        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(currentTimeout));

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(currentBaseUrl)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, "application/json");
        if (currentApiKey != null && !currentApiKey.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + currentApiKey);
        }
        restClient = builder.build();
    }

    public List<List<Float>> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (currentBaseUrl == null || currentBaseUrl.isBlank() || currentModel == null || currentModel.isBlank()) {
            throw new IllegalStateException("向量模型未配置，请在 sys_config 中配置 ai.vector.embedding.base-url 和 ai.vector.embedding.model");
        }
        if (texts.size() > MAX_EMBEDDING_BATCH_SIZE) {
            List<List<Float>> allEmbeddings = new ArrayList<>();
            for (int start = 0; start < texts.size(); start += MAX_EMBEDDING_BATCH_SIZE) {
                List<String> batch = texts.subList(start, Math.min(start + MAX_EMBEDDING_BATCH_SIZE, texts.size()));
                allEmbeddings.addAll(embed(batch));
            }
            return allEmbeddings;
        }
        try {
            Map<String, Object> requestBody = new LinkedHashMap<>();
            requestBody.put("model", currentModel);
            requestBody.put("input", texts);

            String responseJson = restClient.post()
                    .uri("/embeddings")
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            JsonNode data = objectMapper.readTree(responseJson).path("data");
            List<List<Float>> embeddings = new ArrayList<>();
            for (JsonNode item : data) {
                List<Float> vector = new ArrayList<>();
                for (JsonNode value : item.path("embedding")) {
                    vector.add((float) value.asDouble());
                }
                embeddings.add(vector);
            }
            if (embeddings.size() != texts.size()) {
                throw new IllegalStateException("Embedding 返回数量与输入文本数量不一致");
            }
            return embeddings;
        } catch (Exception error) {
            throw new IllegalStateException("Embedding 服务调用失败", error);
        }
    }

    public List<Float> embedOne(String text) {
        List<List<Float>> embeddings = embed(List.of(text == null ? "" : text));
        return embeddings.isEmpty() ? List.of() : embeddings.get(0);
    }

    private String orDefault(String dbValue, String yamlDefault) {
        return (dbValue != null && !dbValue.isBlank()) ? dbValue : yamlDefault;
    }

    private int parseIntOr(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }
}
