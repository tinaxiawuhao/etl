package com.nxin.framework.service.task;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class EtlRunClient {
    static final String STATUS_DISPATCHING = "DISPATCHING";
    static final String STATUS_PENDING = "PENDING";
    static final String STATUS_DISPATCHED = "DISPATCHED";
    static final String STATUS_RUNNING = "RUNNING";
    static final String STATUS_SUCCESS = "SUCCESS";
    static final String STATUS_FAILED = "FAILED";
    static final String STATUS_CANCELLED = "CANCELLED";
    static final String STATUS_TIMEOUT = "TIMEOUT";
    static final String STATUS_SHUTDOWN = "SHUTDOWN";
    private static final String ACTIVE = "1";
    private static final int ERROR_MESSAGE_MAX_LENGTH = 2000;

    private final JdbcTemplate jdbcTemplate;

    public EtlRunClient(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void markRunning(Long etlRunId,
                            String workerId,
                            String instanceId,
                            Long runningProcessId,
                            String logChannelId) {
        if (etlRunId == null) {
            return;
        }
        jdbcTemplate.update("""
                        UPDATE etl_run
                           SET status = ?,
                               start_time = COALESCE(start_time, ?),
                               worker_id = ?,
                               instance_id = ?,
                               running_process_id = ?,
                               log_channel_id = ?,
                               heartbeat_time = ?,
                               modify_time = ?,
                               version = version + 1
                         WHERE id = ?
                           AND (status IN (?, ?, ?)
                                OR (status = ? AND instance_id IS NULL))
                        """,
                STATUS_RUNNING,
                LocalDateTime.now(),
                workerId,
                instanceId,
                runningProcessId,
                logChannelId,
                LocalDateTime.now(),
                LocalDateTime.now(),
                etlRunId,
                STATUS_PENDING,
                STATUS_DISPATCHING,
                STATUS_DISPATCHED,
                STATUS_RUNNING);
    }

    public boolean canStart(Long etlRunId) {
        if (etlRunId == null) {
            return false;
        }
        Integer count = jdbcTemplate.queryForObject("""
                        SELECT COUNT(1)
                          FROM etl_run
                         WHERE id = ?
                           AND (status IN (?, ?, ?)
                                OR (status = ? AND instance_id IS NULL))
                        """,
                Integer.class,
                etlRunId,
                STATUS_PENDING,
                STATUS_DISPATCHING,
                STATUS_DISPATCHED,
                STATUS_RUNNING);
        return count != null && count > 0;
    }

    public boolean claimPending(Long etlRunId, String workerId) {
        if (etlRunId == null) {
            return false;
        }
        int updated = jdbcTemplate.update("""
                        UPDATE etl_run
                           SET status = ?,
                               worker_id = ?,
                               start_time = ?,
                               heartbeat_time = ?,
                               modify_time = ?,
                               version = version + 1
                         WHERE id = ?
                           AND status = ?
                        """,
                STATUS_RUNNING,
                workerId,
                LocalDateTime.now(),
                LocalDateTime.now(),
                LocalDateTime.now(),
                etlRunId,
                STATUS_PENDING);
        return updated > 0;
    }

    public DispatchRun dispatchRun(Long etlRunId) {
        if (etlRunId == null) {
            return null;
        }
        List<DispatchRun> runs = jdbcTemplate.query("""
                        SELECT id, project_id, shell_id, shell_publish_id, run_type
                          FROM etl_run
                         WHERE id = ?
                        """,
                (rs, rowNum) -> new DispatchRun(
                        rs.getLong("id"),
                        rs.getLong("project_id"),
                        rs.getLong("shell_id"),
                        rs.getLong("shell_publish_id"),
                        rs.getString("run_type")),
                etlRunId);
        return runs.isEmpty() ? null : runs.get(0);
    }

    public void heartbeat(Long etlRunId, String workerId, String instanceId) {
        if (etlRunId == null) {
            return;
        }
        jdbcTemplate.update("""
                        UPDATE etl_run
                           SET worker_id = ?,
                               instance_id = ?,
                               heartbeat_time = ?,
                               modify_time = ?,
                               version = version + 1
                         WHERE id = ?
                           AND status = ?
                        """,
                workerId,
                instanceId,
                LocalDateTime.now(),
                LocalDateTime.now(),
                etlRunId,
                STATUS_RUNNING);
    }

    public List<RunningEtlRun> runningRuns(String workerId) {
        if (workerId == null || workerId.isBlank()) {
            return List.of();
        }
        return jdbcTemplate.query("""
                        SELECT id, worker_id, instance_id, running_process_id
                          FROM etl_run
                         WHERE status = ?
                           AND instance_id IS NOT NULL
                           AND worker_id = ?
                        """,
                (rs, rowNum) -> new RunningEtlRun(
                        rs.getLong("id"),
                        rs.getString("worker_id"),
                        rs.getString("instance_id"),
                        rs.getObject("running_process_id", Long.class)),
                STATUS_RUNNING,
                workerId);
    }

    public int markShutdownRunningRuns(String workerId, String errorMessage) {
        if (workerId == null || workerId.isBlank()) {
            return 0;
        }
        return jdbcTemplate.update("""
                        UPDATE etl_run
                           SET status = ?,
                               end_time = ?,
                               error_message = ?,
                               modify_time = ?,
                               version = version + 1
                         WHERE status = ?
                           AND worker_id = ?
                        """,
                STATUS_SHUTDOWN,
                LocalDateTime.now(),
                errorMessage,
                LocalDateTime.now(),
                STATUS_RUNNING,
                workerId);
    }

    public void markSuccess(Long etlRunId, String logChannelId) {
        finish(etlRunId, STATUS_SUCCESS, logChannelId, null);
    }

    public void markFailed(Long etlRunId, String logChannelId, String errorMessage) {
        finish(etlRunId, STATUS_FAILED, logChannelId, errorMessage);
    }

    public void markCancelled(Long etlRunId, String logChannelId, String errorMessage) {
        finish(etlRunId, STATUS_CANCELLED, logChannelId, errorMessage);
    }

    private void finish(Long etlRunId, String status, String logChannelId, String errorMessage) {
        if (etlRunId == null) {
            return;
        }
        jdbcTemplate.update("""
                        UPDATE etl_run
                           SET status = ?,
                               end_time = ?,
                               log_channel_id = COALESCE(?, log_channel_id),
                               error_message = ?,
                               modify_time = ?,
                               version = version + 1
                         WHERE id = ?
                           AND status IN (?, ?, ?, ?)
                        """,
                status,
                LocalDateTime.now(),
                logChannelId,
                truncateErrorMessage(errorMessage),
                LocalDateTime.now(),
                etlRunId,
                STATUS_DISPATCHING,
                STATUS_PENDING,
                STATUS_DISPATCHED,
                STATUS_RUNNING);
    }

    public void saveStepMetrics(Long etlRunId, List<Map<String, Object>> steps) {
        if (etlRunId == null || steps == null || steps.isEmpty()) {
            return;
        }
        for (Map<String, Object> step : steps) {
            jdbcTemplate.update("""
                            INSERT INTO etl_run_step_metric
                                (etl_run_id, step_name, step_copy, lines_read, lines_written,
                                 lines_input, lines_output, lines_updated, lines_rejected, errors,
                                 duration_ms, speed, status, create_time, modify_time, version)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    etlRunId,
                    stringValue(step.get("stepName")),
                    stringValue(step.get("stepCopy")),
                    longValue(step.get("totalLinesRead")),
                    longValue(step.get("totalLinesWritten")),
                    longValue(step.get("totalLinesInput")),
                    longValue(step.get("totalLinesOutput")),
                    longValue(step.get("totalLinesUpdated")),
                    longValue(step.get("totalLinesRejected")),
                    longValue(step.get("totalErrors")),
                    durationMillis(step.get("second")),
                    stringValue(step.get("speed")),
                    ACTIVE,
                    LocalDateTime.now(),
                    LocalDateTime.now(),
                    1);
        }
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        String string = numericString(value);
        try {
            return string.isEmpty() ? 0L : new BigDecimal(string).longValue();
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static Long durationMillis(Object value) {
        if (value == null) {
            return null;
        }
        String string = numericString(value);
        if (string.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(string).multiply(BigDecimal.valueOf(1000)).longValue();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String numericString(Object value) {
        return String.valueOf(value).replace(",", "").replaceAll("[^0-9.\\-]", "").trim();
    }

    private static String truncateErrorMessage(String errorMessage) {
        if (errorMessage == null || errorMessage.length() <= ERROR_MESSAGE_MAX_LENGTH) {
            return errorMessage;
        }
        return errorMessage.substring(0, ERROR_MESSAGE_MAX_LENGTH);
    }

    public record RunningEtlRun(Long etlRunId, String workerId, String instanceId, Long runningProcessId) {
    }

    public record DispatchRun(Long etlRunId, Long projectId, Long shellId, Long shellPublishId, String runType) {
    }
}
