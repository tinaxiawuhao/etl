package com.nxin.framework.service.ai.agent.runtime;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.nxin.framework.config.AiModelProperties;
import com.nxin.framework.service.ai.AiLlmUsageTracker;
import com.nxin.framework.service.ai.SysConfigService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Flux;

@Configuration
public class SpringAiAlibabaChatModelConfig {
    @Bean
    @ConditionalOnMissingBean(ChatModel.class)
    public ChatModel springAiAlibabaChatModel(SysConfigService sysConfigService,
                                              AiModelProperties aiModelProperties) {
        return new ConfigurableSpringAiChatModel(sysConfigService, aiModelProperties);
    }

    private static final class ConfigurableSpringAiChatModel implements ChatModel {
        private final SysConfigService sysConfigService;
        private final AiModelProperties properties;
        private volatile String signature;
        private volatile ChatModel delegate;

        private ConfigurableSpringAiChatModel(SysConfigService sysConfigService,
                                              AiModelProperties properties) {
            this.sysConfigService = sysConfigService;
            this.properties = properties;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            AiLlmUsageTracker.recordCall("spring_ai_chat_model:" + providerName(), systemText(prompt), userText(prompt));
            ChatResponse response = delegate().call(prompt);
            recordUsage(response);
            AiLlmUsageTracker.recordResponse(responseText(response));
            return response;
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            AiLlmUsageTracker.recordCall("spring_ai_chat_model_stream:" + providerName(), systemText(prompt), userText(prompt));
            StringBuilder responseText = new StringBuilder();
            return delegate().stream(prompt)
                    .doOnNext(response -> {
                        recordUsage(response);
                        String text = responseText(response);
                        if (text != null && !text.isBlank()) {
                            responseText.append(text);
                        }
                    })
                    .doFinally(signal -> AiLlmUsageTracker.recordResponse(responseText.toString()));
        }

        private ChatModel delegate() {
            ModelConfig config = currentConfig();
            if (delegate == null || !config.signature().equals(signature)) {
                synchronized (this) {
                    if (delegate == null || !config.signature().equals(signature)) {
                        delegate = build(config);
                        signature = config.signature();
                    }
                }
            }
            return delegate;
        }

        private ChatModel build(ModelConfig config) {
            return switch (config.provider()) {
                case "dashscope" -> buildDashScope(config);
                case "openai", "openai-compatible", "deepseek" -> buildOpenAiCompatible(config);
                default -> throw new IllegalStateException("不支持的 Spring AI ChatModel provider：" + config.provider());
            };
        }

        private ChatModel buildOpenAiCompatible(ModelConfig config) {
            if (config.apiKey().isBlank()) {
                throw new IllegalStateException("Spring AI ChatModel API key 未配置，请配置 ai.model.api-key。");
            }
            if (config.baseUrl().isBlank()) {
                throw new IllegalStateException("Spring AI ChatModel base-url 未配置，请配置 ai.model.base-url。");
            }
            OpenAiApi.Builder apiBuilder = OpenAiApi.builder()
                    .baseUrl(config.baseUrl())
                    .apiKey(config.apiKey());
            if (!config.completionsPath().isBlank()) {
                apiBuilder.completionsPath(config.completionsPath());
            }
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                    .model(config.model())
                    .temperature(config.temperature())
                    .maxTokens(config.maxTokens())
                    .parallelToolCalls(false)
                    .build();
            return OpenAiChatModel.builder()
                    .openAiApi(apiBuilder.build())
                    .defaultOptions(options)
                    .build();
        }

        private ChatModel buildDashScope(ModelConfig config) {
            if (config.apiKey().isBlank()) {
                throw new IllegalStateException("Spring AI DashScope API key 未配置，请配置 ai.model.api-key。");
            }
            DashScopeApi.Builder apiBuilder = DashScopeApi.builder().apiKey(config.apiKey());
            if (!config.baseUrl().isBlank()) {
                apiBuilder.baseUrl(config.baseUrl());
            }
            DashScopeChatOptions options = DashScopeChatOptions.builder()
                    .model(config.model())
                    .temperature(config.temperature())
                    .maxToken(config.maxTokens())
                    .parallelToolCalls(false)
                    .build();
            return DashScopeChatModel.builder()
                    .dashScopeApi(apiBuilder.build())
                    .defaultOptions(options)
                    .build();
        }

        private ModelConfig currentConfig() {
            String provider = firstNonBlank(
                    sysConfigService.get("ai.model.provider"),
                    sysConfigService.get("ai.alibaba.chat-model.provider"),
                    "openai-compatible"
            ).toLowerCase();
            if ("dashscope".equals(provider)) {
                return dashScopeConfig(provider);
            }
            return openAiCompatibleConfig(provider);
        }

        private String providerName() {
            try {
                return currentConfig().provider();
            } catch (Exception ignored) {
                return "unknown";
            }
        }

        private String systemText(Prompt prompt) {
            if (prompt == null || prompt.getSystemMessages() == null) {
                return "";
            }
            return prompt.getSystemMessages().stream()
                    .map(Message::getText)
                    .filter(text -> text != null && !text.isBlank())
                    .reduce("", (left, right) -> left.isBlank() ? right : left + "\n\n" + right);
        }

        private String userText(Prompt prompt) {
            if (prompt == null || prompt.getInstructions() == null) {
                return "";
            }
            return prompt.getInstructions().stream()
                    .filter(message -> message.getMessageType() != null && !"SYSTEM".equalsIgnoreCase(message.getMessageType().name()))
                    .map(Message::getText)
                    .filter(text -> text != null && !text.isBlank())
                    .reduce("", (left, right) -> left.isBlank() ? right : left + "\n\n" + right);
        }

        private void recordUsage(ChatResponse response) {
            if (response == null || response.getMetadata() == null) {
                return;
            }
            Usage usage = response.getMetadata().getUsage();
            if (usage == null) {
                return;
            }
            long inputTokens = longValue(usage.getPromptTokens());
            long outputTokens = longValue(usage.getCompletionTokens());
            long totalTokens = longValue(usage.getTotalTokens());
            if (totalTokens <= 0) {
                totalTokens = inputTokens + outputTokens;
            }
            AiLlmUsageTracker.recordUsage(inputTokens, outputTokens, totalTokens);
        }

        private String responseText(ChatResponse response) {
            if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
                return "";
            }
            return response.getResult().getOutput().getText();
        }

        private long longValue(Number value) {
            return value == null ? 0 : value.longValue();
        }

        private ModelConfig openAiCompatibleConfig(String provider) {
            String apiKey = firstNonBlank(
                    sysConfigService.get("ai.model.api-key"),
                    sysConfigService.get("ai.alibaba.openai-compatible.api-key"),
                    properties.getApiKey()
            );
            String baseUrl = firstNonBlank(
                    sysConfigService.get("ai.model.base-url"),
                    sysConfigService.get("ai.alibaba.openai-compatible.base-url"),
                    properties.getBaseUrl()
            );
            String model = firstNonBlank(
                    sysConfigService.get("ai.model.model"),
                    sysConfigService.get("ai.alibaba.openai-compatible.model"),
                    properties.getModel()
            );
            String completionsPath = firstNonBlank(
                    sysConfigService.get("ai.model.completions-path"),
                    "/v1/chat/completions"
            );
            int maxTokens = parseIntOr(
                    sysConfigService.get("ai.model.max-tokens"),
                    properties.getMaxTokens()
            );
            double temperature = parseDoubleOr(
                    sysConfigService.get("ai.model.temperature"),
                    properties.getTemperature()
            );
            return new ModelConfig(provider, apiKey, baseUrl, completionsPath, model, maxTokens, temperature);
        }

        private ModelConfig dashScopeConfig(String provider) {
            String apiKey = firstNonBlank(
                    sysConfigService.get("ai.model.api-key"),
                    sysConfigService.get("ai.alibaba.dashscope.api-key"),
                    properties.getApiKey()
            );
            String baseUrl = firstNonBlank(
                    sysConfigService.get("ai.alibaba.dashscope.base-url")
            );
            String model = firstNonBlank(
                    sysConfigService.get("ai.model.model"),
                    sysConfigService.get("ai.alibaba.dashscope.model"),
                    "qwen-plus"
            );
            int maxTokens = parseIntOr(sysConfigService.get("ai.model.max-tokens"), properties.getMaxTokens());
            double temperature = parseDoubleOr(sysConfigService.get("ai.model.temperature"), properties.getTemperature());
            return new ModelConfig(provider, apiKey, baseUrl, "", model, maxTokens, temperature);
        }

        private String firstNonBlank(String... values) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
            return "";
        }

        private int parseIntOr(String value, int fallback) {
            if (value == null || value.isBlank()) {
                return fallback;
            }
            try {
                return Integer.parseInt(value.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }

        private double parseDoubleOr(String value, double fallback) {
            if (value == null || value.isBlank()) {
                return fallback;
            }
            try {
                return Double.parseDouble(value.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }

        private record ModelConfig(String provider,
                                   String apiKey,
                                   String baseUrl,
                                   String completionsPath,
                                   String model,
                                   int maxTokens,
                                   double temperature) {
            String signature() {
                return provider + "|" + baseUrl + "|" + completionsPath + "|" + model + "|" + maxTokens + "|" + temperature + "|" + (apiKey == null ? 0 : apiKey.hashCode());
            }
        }
    }
}
