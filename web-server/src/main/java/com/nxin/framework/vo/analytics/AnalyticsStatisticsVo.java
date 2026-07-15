package com.nxin.framework.vo.analytics;

import java.io.Serializable;
import java.time.LocalDateTime;

public class AnalyticsStatisticsVo {

    public static class SummaryRow implements Serializable {
        private Long totalCount;
        private Long successCount;
        private Long failureCount;
        private Long totalDurationSeconds;

        public Long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(Long totalCount) {
            this.totalCount = totalCount;
        }

        public Long getSuccessCount() {
            return successCount;
        }

        public void setSuccessCount(Long successCount) {
            this.successCount = successCount;
        }

        public Long getFailureCount() {
            return failureCount;
        }

        public void setFailureCount(Long failureCount) {
            this.failureCount = failureCount;
        }

        public Long getTotalDurationSeconds() {
            return totalDurationSeconds;
        }

        public void setTotalDurationSeconds(Long totalDurationSeconds) {
            this.totalDurationSeconds = totalDurationSeconds;
        }
    }

    public static class HourlyTrendRow implements Serializable {
        private LocalDateTime statisticHour;
        private Long totalCount;
        private Long failureCount;

        public LocalDateTime getStatisticHour() {
            return statisticHour;
        }

        public void setStatisticHour(LocalDateTime statisticHour) {
            this.statisticHour = statisticHour;
        }

        public Long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(Long totalCount) {
            this.totalCount = totalCount;
        }

        public Long getFailureCount() {
            return failureCount;
        }

        public void setFailureCount(Long failureCount) {
            this.failureCount = failureCount;
        }
    }

    public static class RiskyTaskRow implements Serializable {
        private Long shellId;
        private Long shellPublishId;
        private String name;
        private Long totalCount;
        private Long failureCount;
        private Long totalDurationSeconds;

        public Long getShellId() {
            return shellId;
        }

        public void setShellId(Long shellId) {
            this.shellId = shellId;
        }

        public Long getShellPublishId() {
            return shellPublishId;
        }

        public void setShellPublishId(Long shellPublishId) {
            this.shellPublishId = shellPublishId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public Long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(Long totalCount) {
            this.totalCount = totalCount;
        }

        public Long getFailureCount() {
            return failureCount;
        }

        public void setFailureCount(Long failureCount) {
            this.failureCount = failureCount;
        }

        public Long getTotalDurationSeconds() {
            return totalDurationSeconds;
        }

        public void setTotalDurationSeconds(Long totalDurationSeconds) {
            this.totalDurationSeconds = totalDurationSeconds;
        }
    }

    public static class StatusRow implements Serializable {
        private String status;
        private Long count;

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Long getCount() {
            return count;
        }

        public void setCount(Long count) {
            this.count = count;
        }
    }
}
