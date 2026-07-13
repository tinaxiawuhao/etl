package com.nxin.framework.service.task;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class WorkerRuntimeService {
    public static final String STATUS_ONLINE = "ONLINE";
    public static final String STATUS_DRAINING = "DRAINING";
    public static final String STATUS_OFFLINE = "OFFLINE";

    private final JdbcTemplate jdbcTemplate;
    private final String configuredWorkerId;
    private final int serverPort;
    private final int maxConcurrency;
    private final AtomicInteger runningCount = new AtomicInteger();
    private volatile String status = STATUS_ONLINE;

    public WorkerRuntimeService(
            JdbcTemplate jdbcTemplate,
            @Value("${worker.id:}") String configuredWorkerId,
            @Value("${server.port:0}") int serverPort,
            @Value("${worker.max-concurrency:1}") int maxConcurrency) {
        this.jdbcTemplate = jdbcTemplate;
        this.configuredWorkerId = configuredWorkerId;
        this.serverPort = serverPort;
        this.maxConcurrency = Math.max(1, maxConcurrency);
    }

    public String workerId() {
        if (StringUtils.hasLength(configuredWorkerId)) {
            return configuredWorkerId;
        }
        try {
            return InetAddress.getLocalHost().getHostName() + ":" + serverPort;
        } catch (Exception e) {
            return "worker:" + serverPort;
        }
    }

    public boolean canAcceptMore() {
        return STATUS_ONLINE.equals(status) && runningCount() < maxConcurrency;
    }

    public int availableSlots() {
        return Math.max(0, maxConcurrency - runningCount());
    }

    public int runningCount() {
        return runningCount.get();
    }

    public int maxConcurrency() {
        return maxConcurrency;
    }

    public void executionStarted() {
        runningCount.incrementAndGet();
    }

    public void executionFinished() {
        runningCount.updateAndGet(value -> Math.max(0, value - 1));
    }

    public void markDraining() {
        status = STATUS_DRAINING;
        refreshHeartbeat();
    }

    @PreDestroy
    public void markOffline() {
        status = STATUS_OFFLINE;
        refreshHeartbeat();
    }

    public void refreshHeartbeat() {
        LocalDateTime now = LocalDateTime.now();
        String currentWorkerId = workerId();
        String currentHost = host();
        markSupersededInstancesOffline(now, currentWorkerId, currentHost);
        jdbcTemplate.update("""
                        INSERT INTO worker_instance
                            (worker_id, host, port, status, running_count, max_concurrency,
                             last_heartbeat_time, create_time, modify_time, version)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1)
                        ON CONFLICT (worker_id) DO UPDATE SET
                            host = EXCLUDED.host,
                            port = EXCLUDED.port,
                            status = EXCLUDED.status,
                            running_count = EXCLUDED.running_count,
                            max_concurrency = EXCLUDED.max_concurrency,
                            last_heartbeat_time = EXCLUDED.last_heartbeat_time,
                            modify_time = EXCLUDED.modify_time,
                            version = worker_instance.version + 1
                        """,
                currentWorkerId,
                currentHost,
                serverPort,
                status,
                runningCount(),
                maxConcurrency,
                now,
                now,
                now);
    }

    private void markSupersededInstancesOffline(LocalDateTime now, String currentWorkerId, String currentHost) {
        if (!StringUtils.hasLength(currentHost)) {
            return;
        }
        jdbcTemplate.update("""
                        UPDATE worker_instance
                        SET status = ?,
                            modify_time = ?,
                            version = version + 1
                        WHERE host = ?
                          AND port = ?
                          AND worker_id <> ?
                          AND status <> ?
                        """,
                STATUS_OFFLINE,
                now,
                currentHost,
                serverPort,
                currentWorkerId,
                STATUS_OFFLINE);
    }

    private String host() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return null;
        }
    }
}
