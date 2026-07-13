package com.nxin.framework.service.basic;

import com.alibaba.fastjson.JSONObject;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

@Slf4j
@Service
public class DatasourceMetadataExtractJobService {

    private static final Duration LOCK_TTL = Duration.ofHours(2);
    private static final String LOCK_KEY_PREFIX = "metadata:extract:lock:";
    private static final String WATCHER_KEY_PREFIX = "metadata:extract:watchers:";
    private static final String TYPE_COMPLETED = "metadata_extract_completed";
    private static final String TYPE_FAILURE = "metadata_extract_failure";
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    @Autowired
    private DatasourceService datasourceService;
    @Autowired
    private DatasourceMetadataService datasourceMetadataService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private Executor taskExecutor;
    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;

    public Map<String, Object> submit(Long datasourceId, String operator) {
        Datasource datasource = datasourceService.one(datasourceId);
        if (datasource == null) {
            throw new IllegalArgumentException("Datasource不存在或已删除");
        }
        String lockKey = lockKey(datasourceId);
        String watcherKey = watcherKey(datasourceId);
        String requestId = UUID.randomUUID().toString();
        Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, requestId, LOCK_TTL);
        if (!Boolean.TRUE.equals(acquired)) {
            String runningRequestId = stringRedisTemplate.opsForValue().get(lockKey);
            log.info("元数据提取任务已存在, datasourceId={}, operator={}, runningRequestId={}",
                    datasourceId, operator, runningRequestId);
            addWatcher(watcherKey, operator);
            return response(datasourceId, datasource.getName(), false, runningRequestId);
        }
        addWatcher(watcherKey, operator);
        try {
            taskExecutor.execute(() -> runExtract(datasourceId, datasource.getName(), operator, requestId, lockKey, watcherKey));
        } catch (RuntimeException error) {
            release(lockKey, requestId);
            stringRedisTemplate.delete(watcherKey);
            throw error;
        }
        return response(datasourceId, datasource.getName(), true, requestId);
    }

    private void runExtract(Long datasourceId, String datasourceName, String operator, String requestId, String lockKey, String watcherKey) {
        try {
            log.info("后台元数据提取开始, datasourceId={}, operator={}, requestId={}", datasourceId, operator, requestId);
            Map<String, Object> result = datasourceMetadataService.extract(datasourceId, operator);
            JSONObject body = new JSONObject();
            body.put("datasourceId", datasourceId);
            body.put("datasourceName", datasourceName);
            body.put("requestId", requestId);
            body.put("status", "SUCCESS");
            body.put("tableCount", result.get("tableCount"));
            body.put("fieldCount", result.get("fieldCount"));
            sendToWatchers(watcherKey, operator, body, TYPE_COMPLETED);
            log.info("后台元数据提取完成, datasourceId={}, operator={}, requestId={}", datasourceId, operator, requestId);
        } catch (Exception error) {
            log.error("后台元数据提取失败, datasourceId={}, operator={}, requestId={}", datasourceId, operator, requestId, error);
            JSONObject body = new JSONObject();
            body.put("datasourceId", datasourceId);
            body.put("datasourceName", datasourceName);
            body.put("requestId", requestId);
            body.put("status", "FAILED");
            body.put("message", error.getMessage());
            sendToWatchers(watcherKey, operator, body, TYPE_FAILURE);
        } finally {
            release(lockKey, requestId);
            stringRedisTemplate.delete(watcherKey);
        }
    }

    private void addWatcher(String watcherKey, String operator) {
        if (!StringUtils.hasText(operator)) {
            log.warn("元数据提取通知 watcher 为空, watcherKey={}", watcherKey);
            return;
        }
        stringRedisTemplate.opsForSet().add(watcherKey, operator);
        stringRedisTemplate.expire(watcherKey, LOCK_TTL);
        log.info("元数据提取通知 watcher 已登记, watcherKey={}, operator={}", watcherKey, operator);
    }

    private void sendToWatchers(String watcherKey, String fallbackOperator, JSONObject body, String type) {
        Set<String> watchers = stringRedisTemplate.opsForSet().members(watcherKey);
        log.info("准备推送元数据提取通知, watcherKey={}, fallbackOperator={}, watchers={}, type={}, body={}",
                watcherKey, fallbackOperator, watchers, type, body.toJSONString());
        if (watchers == null || watchers.isEmpty()) {
            send(fallbackOperator, body, type);
            return;
        }
        for (String watcher : watchers) {
            send(watcher, body, type);
        }
    }

    private void send(String operator, JSONObject body, String type) {
        if (!StringUtils.hasText(operator)) {
            return;
        }
        Map<String, Object> headers = new LinkedHashMap<>();
        headers.put("type", type);
        log.info("推送元数据提取通知, user={}, destination={}, type={}, datasourceId={}, requestId={}, body={}",
                operator, Constant.WEB_SOCKET_DESTINATION_MESSAGE, type, body.get("datasourceId"), body.get("requestId"),
                body.toJSONString());
        simpMessagingTemplate.convertAndSendToUser(operator, Constant.WEB_SOCKET_DESTINATION_MESSAGE, body, headers);
    }

    private void release(String lockKey, String requestId) {
        stringRedisTemplate.execute(RELEASE_LOCK_SCRIPT, java.util.List.of(lockKey), requestId);
    }

    private Map<String, Object> response(Long datasourceId, String datasourceName, boolean accepted, String requestId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasourceId", datasourceId);
        result.put("datasourceName", datasourceName);
        result.put("accepted", accepted);
        result.put("running", true);
        result.put("requestId", requestId);
        return result;
    }

    private String lockKey(Long datasourceId) {
        return LOCK_KEY_PREFIX + datasourceId;
    }

    private String watcherKey(Long datasourceId) {
        return WATCHER_KEY_PREFIX + datasourceId;
    }
}
