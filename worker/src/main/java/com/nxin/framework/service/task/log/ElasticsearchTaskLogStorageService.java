package com.nxin.framework.service.task.log;

import com.nxin.framework.log.TaskLogRecord;
import com.nxin.framework.log.TaskLogStorageService;
import com.nxin.framework.log.TaskLogStorageType;
import org.elasticsearch.action.get.GetRequest;
import org.elasticsearch.action.get.GetResponse;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.common.xcontent.XContentType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@ConditionalOnProperty(prefix = "etl.log", name = "storage", havingValue = TaskLogStorageType.ELASTICSEARCH)
public class ElasticsearchTaskLogStorageService implements TaskLogStorageService {

    private final RestHighLevelClient client;
    private final String index;
    private final String type;

    public ElasticsearchTaskLogStorageService(
            @Qualifier("taskLogElasticsearchClient") RestHighLevelClient client,
            @Value("${etl.log.elasticsearch.index:log_history}") String index,
            @Value("${etl.log.elasticsearch.type:_doc}") String type) {
        this.client = client;
        this.index = index;
        this.type = type;
    }

    @Override
    public void save(TaskLogRecord record) {
        if (record.getCreateTime() == null) {
            record.setCreateTime(LocalDateTime.now());
        }
        if (record.getVersion() == null) {
            record.setVersion(1);
        }
        IndexRequest request = new IndexRequest(index, type, String.valueOf(record.getEtlRunId()))
                .source(toSource(record), XContentType.JSON);
        try {
            client.index(request, RequestOptions.DEFAULT);
        } catch (IOException e) {
            throw new IllegalStateException("Save task log to elasticsearch failed", e);
        }
    }

    @Override
    public Optional<TaskLogRecord> findByEtlRunId(Long etlRunId) {
        GetRequest request = new GetRequest(index, type, String.valueOf(etlRunId));
        try {
            GetResponse response = client.get(request, RequestOptions.DEFAULT);
            if (!response.isExists()) {
                return Optional.empty();
            }
            TaskLogRecord record = toRecord(response.getSourceAsMap());
            record.setId(etlRunId);
            return Optional.of(record);
        } catch (IOException e) {
            throw new IllegalStateException("Read task log from elasticsearch failed", e);
        }
    }

    private Map<String, Object> toSource(TaskLogRecord record) {
        Map<String, Object> source = new HashMap<>();
        source.put("etlRunId", record.getEtlRunId());
        source.put("shellPublishId", record.getShellPublishId());
        source.put("shellId", record.getShellId());
        source.put("projectId", record.getProjectId());
        source.put("logChannelId", record.getLogChannelId());
        source.put("content", record.getContent());
        source.put("createTime", record.getCreateTime().toString());
        source.put("version", record.getVersion());
        return source;
    }

    private TaskLogRecord toRecord(Map<String, Object> source) {
        TaskLogRecord record = new TaskLogRecord();
        record.setEtlRunId(toLong(source.get("etlRunId")));
        record.setShellPublishId(toLong(source.get("shellPublishId")));
        record.setShellId(toLong(source.get("shellId")));
        record.setProjectId(toLong(source.get("projectId")));
        record.setLogChannelId((String) source.get("logChannelId"));
        record.setContent((String) source.get("content"));
        Object createTime = source.get("createTime");
        if (createTime != null) {
            record.setCreateTime(LocalDateTime.parse(String.valueOf(createTime)));
        }
        record.setVersion(toInteger(source.get("version")));
        return record;
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }

    private Integer toInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return value == null ? null : Integer.valueOf(String.valueOf(value));
    }
}
