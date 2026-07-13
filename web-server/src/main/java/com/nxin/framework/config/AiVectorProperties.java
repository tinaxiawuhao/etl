package com.nxin.framework.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "ai.vector")
public class AiVectorProperties {

    private final Embedding embedding = new Embedding();
    private int batchSize = 1;
    private int tableRecallTopK = 1;

    @Data
    public static class Embedding {
        private String baseUrl = "";
        private String apiKey = "";
        private String model = "";
        private int timeoutSeconds = 60;
    }
}
