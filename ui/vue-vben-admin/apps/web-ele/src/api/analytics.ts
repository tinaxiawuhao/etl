import { requestClient } from '#/api/request';

export interface AnalyticsSummary {
  activeLastHourTaskCount: number;
  averageDurationSeconds: number;
  batchTaskCount: number;
  runningCount: number;
  streamingTaskCount: number;
  todayFailureCount: number;
  todaySuccessRate: number;
  todayTotal: number;
}

export interface AnalyticsAssets {
  datasourceCount: number;
  ftpCount: number;
  projectCount: number;
  publishedShellCount: number;
}

export interface AnalyticsWorkerResource {
  availableSlotCount: number;
  maxSlotCount: number;
  onlineWorkerCount: number;
  runningSlotCount: number;
  staleWorkerCount: number;
  totalWorkerCount: number;
}

export interface AnalyticsTrendPoint {
  failureCount: number;
  label: string;
  totalCount: number;
}

export interface AnalyticsNameValue {
  name: string;
  value: number;
}

export interface AnalyticsRiskyTask {
  averageDurationSeconds: number;
  failureCount: number;
  name: string;
  shellId: number;
  shellPublishId: number;
}

export interface AnalyticsUpcomingTrigger {
  cron?: string;
  name?: string;
  nextFireTime?: string;
  shellPublishId: number;
  state?: string;
}

export interface AnalyticsOverview {
  assets: AnalyticsAssets;
  hourlyTrend: AnalyticsTrendPoint[];
  riskyTasks: AnalyticsRiskyTask[];
  statusDistribution: AnalyticsNameValue[];
  summary: AnalyticsSummary;
  upcomingTriggers: AnalyticsUpcomingTrigger[];
  workerResource: AnalyticsWorkerResource;
}

export function fetchAnalyticsOverviewApi() {
  return requestClient.get<AnalyticsOverview>('/analytics/overview');
}
