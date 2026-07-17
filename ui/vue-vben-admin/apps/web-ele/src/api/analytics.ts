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

export interface AnalyticsDailyPoint {
  /** 日期标签，例如 07-10 */
  label: string;
  /** 消息数（执行次数） */
  messageCount: number;
  /** 工具调用次数 */
  toolCount: number;
  /** Token 消耗 */
  tokenCount: number;
}

export interface AnalyticsPeriodMetric {
  conversationCount: number;
  messageCount: number;
  tokenCount: number;
}

export interface AnalyticsPeriodCompare {
  day: AnalyticsPeriodMetric;
  month: AnalyticsPeriodMetric;
  week: AnalyticsPeriodMetric;
}

export interface AnalyticsLlmProvider {
  name: string;
  ready: boolean;
  models: string[];
}

export interface AnalyticsRuntimeConfig {
  /** 当前生效模型 */
  currentModel: string;
  /** 当前数据库 */
  database: string;
  /** LLM Provider 列表 */
  providers: AnalyticsLlmProvider[];
}

export interface AnalyticsTodaySnapshot {
  conversationCount: number;
  messageCount: number;
}

export interface AnalyticsOverview {
  assets: AnalyticsAssets;
  dailyTrend: AnalyticsDailyPoint[];
  hourlyTrend: AnalyticsTrendPoint[];
  periodCompare: AnalyticsPeriodCompare;
  riskyTasks: AnalyticsRiskyTask[];
  runtime: AnalyticsRuntimeConfig;
  statusDistribution: AnalyticsNameValue[];
  summary: AnalyticsSummary;
  today: AnalyticsTodaySnapshot;
  upcomingTriggers: AnalyticsUpcomingTrigger[];
  workerResource: AnalyticsWorkerResource;
}

export function fetchAnalyticsOverviewApi() {
  return requestClient.get<AnalyticsOverview>('/analytics/overview');
}
