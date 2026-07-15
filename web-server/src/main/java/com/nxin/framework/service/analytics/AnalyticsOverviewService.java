package com.nxin.framework.service.analytics;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.entity.basic.Project;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.entity.task.WorkerInstance;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.task.EtlRunMapper;
import com.nxin.framework.response.CronTriggerRes;
import com.nxin.framework.service.basic.DatasourceService;
import com.nxin.framework.service.basic.FtpService;
import com.nxin.framework.service.basic.ProjectService;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.task.WorkerInstanceService;
import com.nxin.framework.vo.analytics.AnalyticsOverviewVo;
import com.nxin.framework.vo.analytics.AnalyticsStatisticsVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AnalyticsOverviewService {
    private static final DateTimeFormatter HOUR_FORMATTER = DateTimeFormatter.ofPattern("HH:00");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private ProjectService projectService;
    @Autowired
    private DatasourceService datasourceService;
    @Autowired
    private FtpService ftpService;
    @Autowired
    private ShellPublishService shellPublishService;
    @Autowired
    private EtlRunMapper etlRunMapper;
    @Autowired
    private WorkerInstanceService workerInstanceService;
    @Value("${etl.dispatch.worker-heartbeat-stale-seconds:90}")
    private long workerHeartbeatStaleSeconds;

    public AnalyticsOverviewVo overview(List<Long> projectIds, List<CronTriggerRes> upcomingTriggers) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime workerHeartbeatAfter = now.minusSeconds(workerHeartbeatStaleSeconds);
        List<WorkerInstance> workerInstances = workerInstanceService.listWorkers();
        List<Long> safeProjectIds = safe(projectIds).stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (safeProjectIds.isEmpty()) {
            return optimizedOverview(now, 0, 0, 0, 0, 0, 0, 0, new AnalyticsStatisticsVo.SummaryRow(), List.of(), List.of(), List.of(), upcomingTriggers, workerInstances, workerHeartbeatAfter);
        }

        LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        LocalDateTime firstTrendHour = now.minusHours(23).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime trendEnd = firstTrendHour.plusHours(24);
        LocalDateTime riskyStart = now.minusDays(7).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime activeLastHourEnd = now.withMinute(0).withSecond(0).withNano(0);
        LocalDateTime activeLastHourStart = activeLastHourEnd.minusHours(1);

        long projectCount = projectService.count(new LambdaQueryWrapper<Project>()
                .in(Project::getId, safeProjectIds)
                .eq(Project::getStatus, Constant.ACTIVE));
        long datasourceCount = datasourceService.count(new LambdaQueryWrapper<Datasource>()
                .in(Datasource::getProjectId, safeProjectIds)
                .eq(Datasource::getStatus, Constant.ACTIVE));
        long ftpCount = ftpService.count(new LambdaQueryWrapper<Ftp>()
                .in(Ftp::getProjectId, safeProjectIds)
                .eq(Ftp::getStatus, Constant.ACTIVE));

        LambdaQueryWrapper<ShellPublish> publishWrapper = new LambdaQueryWrapper<>();
        publishWrapper.in(ShellPublish::getProjectId, safeProjectIds);
        publishWrapper.eq(ShellPublish::getStatus, Constant.ACTIVE);
        long publishedShellCount = shellPublishService.count(publishWrapper);
        long batchTaskCount = shellPublishService.count(new LambdaQueryWrapper<ShellPublish>()
                .in(ShellPublish::getProjectId, safeProjectIds)
                .eq(ShellPublish::getStatus, Constant.ACTIVE)
                .eq(ShellPublish::getStreaming, Constant.BATCH));
        long streamingTaskCount = shellPublishService.count(new LambdaQueryWrapper<ShellPublish>()
                .in(ShellPublish::getProjectId, safeProjectIds)
                .eq(ShellPublish::getStatus, Constant.ACTIVE)
                .eq(ShellPublish::getStreaming, Constant.STREAMING));

        long activeLastHourTaskCount = defaultValue(etlRunMapper.activeTaskCount(safeProjectIds, activeLastHourStart, activeLastHourEnd));
        AnalyticsStatisticsVo.SummaryRow todaySummary = etlRunMapper.summary(safeProjectIds, todayStart, tomorrowStart);
        List<AnalyticsStatisticsVo.HourlyTrendRow> trendRows = etlRunMapper.hourlyTrend(safeProjectIds, firstTrendHour, trendEnd);
        List<AnalyticsStatisticsVo.RiskyTaskRow> riskyRows = etlRunMapper.riskyTasks(safeProjectIds, riskyStart, trendEnd, 5);
        List<AnalyticsStatisticsVo.StatusRow> statusRows = etlRunMapper.statusDistribution(safeProjectIds, todayStart, tomorrowStart);

        return optimizedOverview(
                now,
                projectCount,
                datasourceCount,
                ftpCount,
                publishedShellCount,
                batchTaskCount,
                streamingTaskCount,
                activeLastHourTaskCount,
                todaySummary,
                trendRows,
                riskyRows,
                statusRows,
                upcomingTriggers,
                workerInstances,
                workerHeartbeatAfter);
    }

    private static AnalyticsOverviewVo optimizedOverview(
            LocalDateTime now,
            long projectCount,
            long datasourceCount,
            long ftpCount,
            long publishedShellCount,
            long batchTaskCount,
            long streamingTaskCount,
            long activeLastHourTaskCount,
            AnalyticsStatisticsVo.SummaryRow todaySummary,
            List<AnalyticsStatisticsVo.HourlyTrendRow> trendRows,
            List<AnalyticsStatisticsVo.RiskyTaskRow> riskyRows,
            List<AnalyticsStatisticsVo.StatusRow> statusRows,
            List<CronTriggerRes> upcomingTriggers,
            List<WorkerInstance> workerInstances,
            LocalDateTime workerHeartbeatAfter) {
        AnalyticsOverviewVo overview = new AnalyticsOverviewVo();
        AnalyticsStatisticsVo.SummaryRow safeTodaySummary = todaySummary == null ? new AnalyticsStatisticsVo.SummaryRow() : todaySummary;
        long todayTotal = defaultValue(safeTodaySummary.getTotalCount());
        long todaySuccesses = defaultValue(safeTodaySummary.getSuccessCount());
        long todayFailures = defaultValue(safeTodaySummary.getFailureCount());
        long durationSum = defaultValue(safeTodaySummary.getTotalDurationSeconds());

        AnalyticsOverviewVo.AssetVo assets = overview.getAssets();
        assets.setProjectCount(projectCount);
        assets.setDatasourceCount(datasourceCount);
        assets.setFtpCount(ftpCount);
        assets.setPublishedShellCount(publishedShellCount);
        overview.setWorkerResource(workerResource(workerInstances, workerHeartbeatAfter));

        AnalyticsOverviewVo.SummaryVo summary = overview.getSummary();
        summary.setRunningCount(statusCount(statusRows, EtlRunStatusCategory.RUNNING));
        summary.setActiveLastHourTaskCount(activeLastHourTaskCount);
        summary.setTodayTotal(todayTotal);
        summary.setTodayFailureCount(todayFailures);
        summary.setTodaySuccessRate(todayTotal == 0 ? 100 : Math.round(todaySuccesses * 100F / todayTotal));
        summary.setAverageDurationSeconds(todayTotal == 0 ? 0 : Math.round(durationSum * 1F / todayTotal));
        summary.setBatchTaskCount(batchTaskCount);
        summary.setStreamingTaskCount(streamingTaskCount);

        overview.setStatusDistribution(statusDistribution(statusRows));
        overview.setHourlyTrend(hourlyTrend(now, safe(trendRows)));
        overview.setRiskyTasks(safe(riskyRows).stream()
                .map(AnalyticsOverviewService::riskyTask)
                .collect(Collectors.toList()));
        overview.setUpcomingTriggers(upcomingTriggers(safe(upcomingTriggers)));
        return overview;
    }

    public static AnalyticsOverviewVo aggregate(
            LocalDateTime now,
            List<Project> projects,
            List<Datasource> datasources,
            List<Ftp> ftps,
            List<ShellPublish> publishes,
            long activeLastHourTaskCount,
            AnalyticsStatisticsVo.SummaryRow todaySummary,
            List<AnalyticsStatisticsVo.HourlyTrendRow> trendRows,
            List<AnalyticsStatisticsVo.RiskyTaskRow> riskyRows,
            List<AnalyticsStatisticsVo.StatusRow> statusRows,
            List<CronTriggerRes> upcomingTriggers) {
        return aggregate(now, projects, datasources, ftps, publishes, activeLastHourTaskCount, todaySummary, trendRows, riskyRows, statusRows, upcomingTriggers, List.of(), null);
    }

    public static AnalyticsOverviewVo aggregate(
            LocalDateTime now,
            List<Project> projects,
            List<Datasource> datasources,
            List<Ftp> ftps,
            List<ShellPublish> publishes,
            long activeLastHourTaskCount,
            AnalyticsStatisticsVo.SummaryRow todaySummary,
            List<AnalyticsStatisticsVo.HourlyTrendRow> trendRows,
            List<AnalyticsStatisticsVo.RiskyTaskRow> riskyRows,
            List<AnalyticsStatisticsVo.StatusRow> statusRows,
            List<CronTriggerRes> upcomingTriggers,
            List<WorkerInstance> workerInstances,
            LocalDateTime workerHeartbeatAfter) {
        List<Project> safeProjects = safe(projects);
        List<Datasource> safeDatasources = safe(datasources);
        List<Ftp> safeFtps = safe(ftps);
        List<ShellPublish> safePublishes = safe(publishes);
        return optimizedOverview(
                now,
                safeProjects.size(),
                safeDatasources.size(),
                safeFtps.size(),
                safePublishes.size(),
                safePublishes.stream().filter(item -> Constant.BATCH.equals(item.getStreaming())).count(),
                safePublishes.stream().filter(item -> Constant.STREAMING.equals(item.getStreaming())).count(),
                activeLastHourTaskCount,
                todaySummary,
                trendRows,
                riskyRows,
                statusRows,
                upcomingTriggers,
                workerInstances,
                workerHeartbeatAfter);
    }

    public static AnalyticsOverviewVo.WorkerResourceVo workerResource(List<WorkerInstance> workerInstances, LocalDateTime heartbeatAfter) {
        AnalyticsOverviewVo.WorkerResourceVo resource = new AnalyticsOverviewVo.WorkerResourceVo();
        List<WorkerInstance> safeWorkers = safe(workerInstances);

        long currentWorkers = 0;
        long onlineWorkers = 0;
        long staleWorkers = 0;
        long maxSlots = 0;
        long runningSlots = 0;
        long availableSlots = 0;
        for (WorkerInstance worker : safeWorkers) {
            if (worker == null) {
                continue;
            }
            boolean activeStatus = WorkerInstance.STATUS_ONLINE.equals(worker.getStatus())
                    || WorkerInstance.STATUS_DRAINING.equals(worker.getStatus());
            boolean stale = isStale(worker, heartbeatAfter);
            if (activeStatus && stale) {
                staleWorkers++;
            }
            boolean freshOnline = !stale && WorkerInstance.STATUS_ONLINE.equals(worker.getStatus());
            boolean freshExecuting = !stale && activeStatus;
            if (freshExecuting) {
                currentWorkers++;
            }
            int runningCount = safeInt(worker.getRunningCount());
            int maxConcurrency = safeInt(worker.getMaxConcurrency());
            if (freshOnline) {
                onlineWorkers++;
                maxSlots += maxConcurrency;
                availableSlots += Math.max(maxConcurrency - runningCount, 0);
            }
            if (freshExecuting) {
                runningSlots += runningCount;
            }
        }
        resource.setTotalWorkerCount(currentWorkers);
        resource.setOnlineWorkerCount(onlineWorkers);
        resource.setStaleWorkerCount(staleWorkers);
        resource.setMaxSlotCount(maxSlots);
        resource.setRunningSlotCount(runningSlots);
        resource.setAvailableSlotCount(availableSlots);
        return resource;
    }

    private static List<AnalyticsOverviewVo.TrendPointVo> hourlyTrend(LocalDateTime now, List<AnalyticsStatisticsVo.HourlyTrendRow> rows) {
        LocalDateTime firstHour = now.minusHours(23).withMinute(0).withSecond(0).withNano(0);
        List<AnalyticsOverviewVo.TrendPointVo> points = new ArrayList<>();
        for (int index = 0; index < 24; index++) {
            LocalDateTime bucket = firstHour.plusHours(index);
            long total = rows.stream()
                    .filter(item -> bucket.equals(item.getStatisticHour()))
                    .mapToLong(item -> defaultValue(item.getTotalCount()))
                    .sum();
            long failures = rows.stream()
                    .filter(item -> bucket.equals(item.getStatisticHour()))
                    .mapToLong(item -> defaultValue(item.getFailureCount()))
                    .sum();
            AnalyticsOverviewVo.TrendPointVo point = new AnalyticsOverviewVo.TrendPointVo();
            point.setLabel(bucket.format(HOUR_FORMATTER));
            point.setTotalCount(total);
            point.setFailureCount(failures);
            points.add(point);
        }
        return points;
    }

    private static AnalyticsOverviewVo.RiskyTaskVo riskyTask(AnalyticsStatisticsVo.RiskyTaskRow row) {
        AnalyticsOverviewVo.RiskyTaskVo vo = new AnalyticsOverviewVo.RiskyTaskVo();
        vo.setShellId(row.getShellId());
        vo.setShellPublishId(row.getShellPublishId());
        vo.setName(row.getName() == null || row.getName().isBlank() ? "未命名任务" : row.getName());
        long total = defaultValue(row.getTotalCount());
        long duration = defaultValue(row.getTotalDurationSeconds());
        vo.setFailureCount(defaultValue(row.getFailureCount()));
        vo.setAverageDurationSeconds(total == 0 ? 0 : Math.round(duration * 1F / total));
        return vo;
    }

    private static List<AnalyticsOverviewVo.NameValueVo> statusDistribution(List<AnalyticsStatisticsVo.StatusRow> rows) {
        Map<EtlRunStatusCategory, Long> counts = new LinkedHashMap<>();
        for (AnalyticsStatisticsVo.StatusRow row : safe(rows)) {
            EtlRunStatusCategory category = EtlRunStatusCategory.from(row.getStatus());
            counts.merge(category, defaultValue(row.getCount()), Long::sum);
        }
        return List.of(
                        EtlRunStatusCategory.SUCCESS,
                        EtlRunStatusCategory.FAILURE,
                        EtlRunStatusCategory.RUNNING,
                        EtlRunStatusCategory.SKIPPED,
                        EtlRunStatusCategory.DISPATCHING,
                        EtlRunStatusCategory.OTHER)
                .stream()
                .map(category -> new AnalyticsOverviewVo.NameValueVo(category.label, counts.getOrDefault(category, 0L)))
                .filter(item -> item.getValue() > 0)
                .collect(Collectors.toList());
    }

    private static long statusCount(List<AnalyticsStatisticsVo.StatusRow> rows, EtlRunStatusCategory target) {
        return safe(rows).stream()
                .filter(row -> EtlRunStatusCategory.from(row.getStatus()) == target)
                .map(AnalyticsStatisticsVo.StatusRow::getCount)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
    }

    private static List<AnalyticsOverviewVo.UpcomingTriggerVo> upcomingTriggers(List<CronTriggerRes> triggers) {
        return triggers.stream()
                .filter(trigger -> trigger.getShellPublishId() != null)
                .sorted(Comparator.comparing(CronTriggerRes::getNextFireTime, Comparator.nullsLast(Date::compareTo)))
                .limit(5)
                .map(AnalyticsOverviewService::upcomingTrigger)
                .collect(Collectors.toList());
    }

    private static AnalyticsOverviewVo.UpcomingTriggerVo upcomingTrigger(CronTriggerRes trigger) {
        AnalyticsOverviewVo.UpcomingTriggerVo vo = new AnalyticsOverviewVo.UpcomingTriggerVo();
        vo.setShellPublishId(trigger.getShellPublishId());
        vo.setName(trigger.getName());
        vo.setCron(trigger.getCron());
        vo.setState(trigger.getState());
        vo.setNextFireTime(formatDate(trigger.getNextFireTime()));
        return vo;
    }

    private static long defaultValue(Long value) {
        return value == null ? 0 : value;
    }

    private static boolean isStale(WorkerInstance worker, LocalDateTime heartbeatAfter) {
        return heartbeatAfter != null && (worker.getLastHeartbeatTime() == null || worker.getLastHeartbeatTime().isBefore(heartbeatAfter));
    }

    private static int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private static String formatDate(Date date) {
        if (date == null) {
            return null;
        }
        return DATE_TIME_FORMATTER.format(date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
    }

    private static <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }

    private enum EtlRunStatusCategory {
        SUCCESS("成功"),
        FAILURE("失败"),
        RUNNING("运行中"),
        SKIPPED("跳过"),
        DISPATCHING("调度中"),
        OTHER("其他");

        private final String label;

        EtlRunStatusCategory(String label) {
            this.label = label;
        }

        private static EtlRunStatusCategory from(String status) {
            if ("SUCCESS".equals(status)) {
                return SUCCESS;
            }
            if ("FAILED".equals(status) || "TIMEOUT".equals(status) || "CANCELLED".equals(status) || "SHUTDOWN".equals(status)) {
                return FAILURE;
            }
            if ("RUNNING".equals(status)) {
                return RUNNING;
            }
            if ("SKIPPED_RUNNING".equals(status)) {
                return SKIPPED;
            }
            if ("CREATED".equals(status) || "PENDING".equals(status) || "DISPATCHING".equals(status) || "DISPATCHED".equals(status)) {
                return DISPATCHING;
            }
            return OTHER;
        }
    }
}
