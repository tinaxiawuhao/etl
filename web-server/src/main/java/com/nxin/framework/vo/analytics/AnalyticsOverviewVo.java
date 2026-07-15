package com.nxin.framework.vo.analytics;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
public class AnalyticsOverviewVo implements Serializable {
    private SummaryVo summary = new SummaryVo();
    private AssetVo assets = new AssetVo();
    private WorkerResourceVo workerResource = new WorkerResourceVo();
    private List<TrendPointVo> hourlyTrend = new ArrayList<>();
    private List<NameValueVo> statusDistribution = new ArrayList<>();
    private List<RiskyTaskVo> riskyTasks = new ArrayList<>();
    private List<UpcomingTriggerVo> upcomingTriggers = new ArrayList<>();

    @Data
    public static class SummaryVo implements Serializable {
        private long runningCount;
        private long activeLastHourTaskCount;
        private long todayTotal;
        private long todayFailureCount;
        private int todaySuccessRate;
        private long averageDurationSeconds;
        private long batchTaskCount;
        private long streamingTaskCount;
    }

    @Data
    public static class AssetVo implements Serializable {
        private long projectCount;
        private long datasourceCount;
        private long ftpCount;
        private long publishedShellCount;
    }

    @Data
    public static class WorkerResourceVo implements Serializable {
        private long totalWorkerCount;
        private long onlineWorkerCount;
        private long staleWorkerCount;
        private long maxSlotCount;
        private long runningSlotCount;
        private long availableSlotCount;
    }

    @Data
    public static class TrendPointVo implements Serializable {
        private String label;
        private long totalCount;
        private long failureCount;
    }

    @Data
    public static class NameValueVo implements Serializable {
        private String name;
        private long value;

        public NameValueVo() {
        }

        public NameValueVo(String name, long value) {
            this.name = name;
            this.value = value;
        }
    }

    @Data
    public static class RiskyTaskVo implements Serializable {
        private Long shellId;
        private Long shellPublishId;
        private String name;
        private long failureCount;
        private long averageDurationSeconds;
    }

    @Data
    public static class UpcomingTriggerVo implements Serializable {
        private Long shellPublishId;
        private String name;
        private String cron;
        private String state;
        private String nextFireTime;
    }
}
