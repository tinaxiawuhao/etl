package com.nxin.framework.service.task.log;

import com.nxin.framework.log.TaskLogStorageType;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestHighLevelClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.util.Arrays;

@Configuration
@ConditionalOnProperty(prefix = "etl.log", name = "storage", havingValue = TaskLogStorageType.ELASTICSEARCH)
public class TaskLogElasticsearchConfig {

    @Bean(name = "taskLogElasticsearchClient", destroyMethod = "close")
    public RestHighLevelClient taskLogElasticsearchClient(
            @Value("${etl.log.elasticsearch.uris:http://127.0.0.1:9200}") String uris) {
        HttpHost[] hosts = Arrays.stream(uris.split(","))
                .map(String::trim)
                .filter(uri -> !uri.isEmpty())
                .map(this::toHost)
                .toArray(HttpHost[]::new);
        return new RestHighLevelClient(RestClient.builder(hosts));
    }

    private HttpHost toHost(String value) {
        URI uri = URI.create(value);
        return new HttpHost(uri.getHost(), uri.getPort(), uri.getScheme());
    }
}
