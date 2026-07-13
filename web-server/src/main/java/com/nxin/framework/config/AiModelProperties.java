package com.nxin.framework.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 模型配置属性，绑定 ai.model.* 前缀
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai.model")
public class AiModelProperties {

    /** API 基地址，如 https://api.deepseek.com */
    private String baseUrl = "https://api.deepseek.com";

    /** API 密钥 */
    private String apiKey;

    /** 模型名称，如 deepseek-chat */
    private String model = "deepseek-chat";

    /** 最大输出 token 数 */
    private int maxTokens = 4096;

    /** 生成温度（0-2） */
    private double temperature = 0.7;

    /** HTTP 请求超时秒数 */
    private int timeout = 120;
}
