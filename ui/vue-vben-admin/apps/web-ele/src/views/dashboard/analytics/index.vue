<script lang="ts" setup>
import type { EchartsUIType } from '@vben/plugins/echarts';

import type { AnalyticsOverview } from '#/api/analytics';

import { computed, nextTick, onMounted, ref } from 'vue';

import { IconifyIcon } from '@vben/icons';
import { EchartsUI, useEcharts } from '@vben/plugins/echarts';

import { ElEmpty, ElSkeleton, ElTable, ElTableColumn, ElTag } from 'element-plus';

import { fetchAnalyticsOverviewApi } from '#/api/analytics';

const loading = ref(false);
const overview = ref<AnalyticsOverview>();
const trendChartRef = ref<EchartsUIType>();
const statusChartRef = ref<EchartsUIType>();

const { renderEcharts: renderTrendChart } = useEcharts(trendChartRef);
const { renderEcharts: renderStatusChart } = useEcharts(statusChartRef);

const hourlyFallback: Array<{ label: string; totalCount: number; failureCount: number }> = [];

const emptyOverview: AnalyticsOverview = {
  assets: {
    datasourceCount: 0,
    ftpCount: 0,
    projectCount: 0,
    publishedShellCount: 0,
  },
  dailyTrend: [],
  hourlyTrend: hourlyFallback,
  periodCompare: {
    day: { conversationCount: 0, messageCount: 0, tokenCount: 0 },
    month: { conversationCount: 0, messageCount: 0, tokenCount: 0 },
    week: { conversationCount: 0, messageCount: 0, tokenCount: 0 },
  },
  riskyTasks: [],
  runtime: {
    currentModel: '',
    database: '',
    providers: [],
  },
  statusDistribution: [],
  summary: {
    activeLastHourTaskCount: 0,
    averageDurationSeconds: 0,
    batchTaskCount: 0,
    runningCount: 0,
    streamingTaskCount: 0,
    todayFailureCount: 0,
    todaySuccessRate: 100,
    todayTotal: 0,
  },
  today: { conversationCount: 0, messageCount: 0 },
  upcomingTriggers: [],
  workerResource: {
    availableSlotCount: 0,
    maxSlotCount: 0,
    onlineWorkerCount: 0,
    runningSlotCount: 0,
    staleWorkerCount: 0,
    totalWorkerCount: 0,
  },
};

async function loadOverview() {
  loading.value = true;
  try {
    const data = await fetchAnalyticsOverviewApi();
    overview.value = {
      ...emptyOverview,
      ...data,
      assets: { ...emptyOverview.assets, ...(data.assets || {}) },
      summary: { ...emptyOverview.summary, ...(data.summary || {}) },
      workerResource: {
        ...emptyOverview.workerResource,
        ...(data.workerResource || {}),
      },
      hourlyTrend: data.hourlyTrend?.length ? data.hourlyTrend : hourlyFallback,
      statusDistribution: data.statusDistribution || [],
      riskyTasks: data.riskyTasks || [],
      upcomingTriggers: data.upcomingTriggers || [],
    } as AnalyticsOverview;
    await nextTick();
    renderCharts();
  } finally {
    loading.value = false;
  }
}

function renderCharts() {
  const data = overview.value || emptyOverview;
  const trendData = data.hourlyTrend.length ? data.hourlyTrend : hourlyFallback;

  renderTrendChart({
    grid: {
      bottom: 24,
      containLabel: true,
      left: 8,
      right: 24,
      top: 32,
    },
    legend: {
      right: 0,
      top: 0,
      data: ['执行次数', '失败次数'],
      icon: 'circle',
      itemHeight: 10,
      itemWidth: 10,
      textStyle: { color: '#64748b', fontSize: 13 },
    },
    series: [
      {
        data: trendData.map((item) => item.totalCount),
        itemStyle: { color: '#4A67C8' },
        lineStyle: { color: '#4A67C8', width: 3 },
        name: '执行次数',
        showSymbol: true,
        smooth: true,
        symbol: 'circle',
        symbolSize: 8,
        type: 'line',
      },
      {
        data: trendData.map((item) => item.failureCount),
        itemStyle: { color: '#7BC66E' },
        lineStyle: { color: '#7BC66E', width: 3 },
        name: '失败次数',
        showSymbol: true,
        smooth: true,
        symbol: 'circle',
        symbolSize: 8,
        type: 'line',
      },
    ],
    tooltip: { trigger: 'axis' },
    xAxis: {
      axisLabel: { color: '#94a3b8', fontSize: 12 },
      axisLine: { lineStyle: { color: '#e2e8f0' } },
      boundaryGap: false,
      data: trendData.map((item) => item.label),
      type: 'category',
    },
    yAxis: {
      axisLabel: { color: '#94a3b8', fontSize: 12 },
      axisLine: { show: false },
      splitLine: { lineStyle: { color: '#f1f5f9' } },
      type: 'value',
    },
  });

  renderStatusChart({
    color: ['#4A67C8', '#7BC66E'],
    legend: {
      bottom: 0,
      icon: 'square',
      itemHeight: 12,
      itemWidth: 14,
      textStyle: { color: '#4e5969', fontSize: 13 },
    },
    series: [
      {
        data: data.statusDistribution,
        emphasis: {
          itemStyle: {
            shadowBlur: 12,
            shadowColor: 'rgba(74, 103, 200, 0.25)',
          },
        },
        label: {
          color: '#475569',
          fontSize: 13,
        },
        labelLine: {
          length: 20,
          length2: 30,
        },
        radius: ['55%', '80%'],
        type: 'pie',
      },
    ],
    tooltip: { trigger: 'item' },
  });
}

function formatDuration(seconds?: number) {
  const value = seconds || 0;
  if (value < 60) {
    return `${value}s`;
  }
  return `${Math.round(value / 60)}m`;
}

const riskyColumns = [
  { prop: 'name', label: '任务名称' },
  { prop: 'failureCount', label: '失败次数', width: 100, align: 'center' as const },
  {
    prop: 'averageDurationSeconds',
    label: '平均耗时',
    width: 120,
    align: 'center' as const,
    formatter: (row: any) => formatDuration(row.averageDurationSeconds),
  },
];

onMounted(loadOverview);
</script>

<template>
  <div class="dashboard">
    <ElSkeleton :loading="loading && !overview" animated>
      <template #template>
        <div class="dashboard__skeleton">
          <div class="dashboard__skeleton-grid">
            <div v-for="i in 4" :key="i" class="dashboard__skeleton-card"></div>
          </div>
        </div>
      </template>

      <template #default>
        <!-- 顶部四个统计卡片 -->
        <div class="dashboard__stats">
          <div class="dashboard__stat-card">
            <div class="dashboard__stat-title">近 1 小时活跃任务</div>
            <div class="dashboard__stat-value">
              {{ overview?.summary.activeLastHourTaskCount ?? 0 }}
            </div>
            <div class="dashboard__stat-desc">按最近一个已闭合小时统计</div>
            <div class="dashboard__stat-icon dashboard__stat-icon--blue">
              <IconifyIcon icon="lucide:activity" />
            </div>
          </div>

          <div class="dashboard__stat-card">
            <div class="dashboard__stat-title">今日成功率</div>
            <div class="dashboard__stat-value">
              {{ overview?.summary.todaySuccessRate ?? 100 }}%
            </div>
            <div class="dashboard__stat-desc">按今日已结束任务计算</div>
            <ElTag type="success" effect="light" class="dashboard__stat-tag">
              {{ overview?.summary.todayTotal ?? 0 }} 次
            </ElTag>
          </div>

          <div class="dashboard__stat-card">
            <div class="dashboard__stat-title">今日失败任务</div>
            <div class="dashboard__stat-value dashboard__stat-value--danger">
              {{ overview?.summary.todayFailureCount ?? 0 }}
            </div>
            <div class="dashboard__stat-desc">最近失败优先进入风险排行</div>
            <div class="dashboard__stat-icon dashboard__stat-icon--red">
              <IconifyIcon icon="lucide:alert-circle" />
            </div>
          </div>

          <div class="dashboard__stat-card">
            <div class="dashboard__stat-title">平均执行耗时</div>
            <div class="dashboard__stat-value">
              {{ formatDuration(overview?.summary.averageDurationSeconds) }}
            </div>
            <div class="dashboard__stat-desc">今日已结束任务平均值</div>
            <div class="dashboard__stat-icon dashboard__stat-icon--amber">
              <IconifyIcon icon="lucide:clock" />
            </div>
          </div>
        </div>

        <!-- 近24小时执行趋势 -->
        <div class="dashboard__section">
          <div class="dashboard__section-head">
            <h3 class="dashboard__section-title">近 24 小时执行趋势</h3>
            <span class="dashboard__section-sub">按开始时间分桶</span>
          </div>
          <div class="dashboard__chart">
            <EchartsUI ref="trendChartRef" class="!h-80" />
          </div>
        </div>

        <!-- 任务状态分布 -->
        <div class="dashboard__section">
          <div class="dashboard__section-head">
            <h3 class="dashboard__section-title">任务状态分布</h3>
            <span class="dashboard__section-sub">今日统计</span>
          </div>
          <div class="dashboard__chart">
            <EchartsUI v-if="overview?.statusDistribution?.length" ref="statusChartRef" class="!h-80" />
            <ElEmpty v-else :image-size="80" description="今日暂无任务数据" />
          </div>
        </div>

        <!-- 数据资产 -->
        <div class="dashboard__section">
          <div class="dashboard__section-head">
            <h3 class="dashboard__section-title">数据资产</h3>
            <span class="dashboard__section-sub">主数据规模</span>
          </div>
          <div class="dashboard__assets">
            <div class="dashboard__asset-card">
              <div class="dashboard__asset-label">项目</div>
              <div class="dashboard__asset-value">{{ overview?.assets.projectCount ?? 0 }}</div>
            </div>
            <div class="dashboard__asset-card">
              <div class="dashboard__asset-label">发布脚本</div>
              <div class="dashboard__asset-value">{{ overview?.assets.publishedShellCount ?? 0 }}</div>
            </div>
            <div class="dashboard__asset-card">
              <div class="dashboard__asset-label">数据源</div>
              <div class="dashboard__asset-value">{{ overview?.assets.datasourceCount ?? 0 }}</div>
            </div>
            <div class="dashboard__asset-card">
              <div class="dashboard__asset-label">FTP</div>
              <div class="dashboard__asset-value">{{ overview?.assets.ftpCount ?? 0 }}</div>
            </div>
          </div>
        </div>

        <!-- Worker 执行资源 -->
        <div class="dashboard__section">
          <div class="dashboard__section-head">
            <h3 class="dashboard__section-title">Worker 执行资源</h3>
            <ElTag type="success" effect="light">
              {{ overview?.workerResource.onlineWorkerCount ?? 0 }} /
              {{ overview?.workerResource.totalWorkerCount ?? 0 }}
            </ElTag>
          </div>
          <div class="dashboard__worker-grid">
            <div class="dashboard__worker-card">
              <div class="dashboard__worker-label">空闲任务位</div>
              <div class="dashboard__worker-value dashboard__worker-value--green">
                {{ overview?.workerResource.availableSlotCount ?? 0 }}
              </div>
            </div>
            <div class="dashboard__worker-card">
              <div class="dashboard__worker-label">执行中任务位</div>
              <div class="dashboard__worker-value">
                {{ overview?.workerResource.runningSlotCount ?? 0 }}
                <span class="dashboard__worker-suffix">
                  / {{ overview?.workerResource.maxSlotCount ?? 0 }}
                </span>
              </div>
            </div>
            <div class="dashboard__worker-card">
              <div class="dashboard__worker-label">在线 Worker</div>
              <div class="dashboard__worker-value">
                {{ overview?.workerResource.onlineWorkerCount ?? 0 }}
              </div>
            </div>
            <div class="dashboard__worker-card">
              <div class="dashboard__worker-label">心跳过期</div>
              <div class="dashboard__worker-value">
                {{ overview?.workerResource.staleWorkerCount ?? 0 }}
              </div>
            </div>
          </div>
        </div>

        <!-- 即将触发 -->
        <div class="dashboard__section">
          <div class="dashboard__section-head">
            <h3 class="dashboard__section-title">即将触发</h3>
            <span class="dashboard__section-sub">后续调度</span>
          </div>
          <div v-if="overview?.upcomingTriggers.length" class="dashboard__trigger-list">
            <div
              v-for="item in overview.upcomingTriggers"
              :key="item.shellPublishId"
              class="dashboard__trigger-item"
            >
              <div class="dashboard__trigger-name">{{ item.name || '未命名任务' }}</div>
              <ElTag size="small" type="info" effect="plain">
                {{ item.state || '-' }}
              </ElTag>
              <div class="dashboard__trigger-time">{{ item.nextFireTime || '暂无下次触发时间' }}</div>
            </div>
          </div>
          <ElEmpty v-else :image-size="72" description="暂无即将触发任务" />
        </div>

        <!-- 高风险任务排行 -->
        <div class="dashboard__section">
          <div class="dashboard__section-head">
            <h3 class="dashboard__section-title">高风险任务排行</h3>
            <span class="dashboard__section-sub">近 7 天失败次数</span>
          </div>
          <ElTable
            v-if="overview?.riskyTasks.length"
            :data="overview.riskyTasks"
            stripe
            :show-header="true"
          >
            <ElTableColumn prop="name" label="任务名称" />
            <ElTableColumn prop="failureCount" label="失败次数" width="120" align="center" />
            <ElTableColumn
              prop="averageDurationSeconds"
              label="平均耗时"
              width="120"
              align="center"
            >
              <template #default="{ row }">
                {{ formatDuration(row.averageDurationSeconds) }}
              </template>
            </ElTableColumn>
          </ElTable>
          <ElEmpty v-else :image-size="72" description="近 7 天暂无失败任务" />
        </div>
      </template>
    </ElSkeleton>
  </div>
</template>

<style scoped>
.dashboard {
  padding: 16px 20px 32px;
  min-height: 100%;
  color: #1d2129;
}

.dashboard__skeleton-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.dashboard__skeleton-card {
  height: 120px;
  border-radius: 12px;
  background: #fff;
}

/* ---------- 统计卡片 ---------- */
.dashboard__stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.dashboard__stat-card {
  position: relative;
  background: #fff;
  border: 1px solid #e5e6eb;
  border-radius: 12px;
  padding: 20px;
  min-height: 120px;
}

.dashboard__stat-title {
  font-size: 15px;
  color: #4e5969;
  font-weight: 500;
  margin-bottom: 12px;
}

.dashboard__stat-value {
  font-size: 36px;
  font-weight: 600;
  color: #1d2129;
  line-height: 1.1;
  margin-bottom: 8px;
}

.dashboard__stat-value--danger {
  color: #f53f3f;
}

.dashboard__stat-desc {
  font-size: 13px;
  color: #86909c;
}

.dashboard__stat-icon {
  position: absolute;
  top: 20px;
  right: 20px;
  width: 36px;
  height: 36px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
}

.dashboard__stat-icon--blue {
  background: rgba(22, 93, 255, 0.08);
  color: #165dff;
}

.dashboard__stat-icon--red {
  background: rgba(245, 63, 63, 0.08);
  color: #f53f3f;
}

.dashboard__stat-icon--amber {
  background: rgba(247, 186, 30, 0.08);
  color: #f7ba1e;
}

.dashboard__stat-tag {
  position: absolute;
  top: 20px;
  right: 20px;
}

/* ---------- 通用 section ---------- */
.dashboard__section {
  background: #fff;
  border: 1px solid #e5e6eb;
  border-radius: 12px;
  padding: 20px;
  margin-bottom: 16px;
}

.dashboard__section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.dashboard__section-title {
  font-size: 16px;
  font-weight: 600;
  color: #1d2129;
  margin: 0;
}

.dashboard__section-sub {
  font-size: 13px;
  color: #86909c;
}

.dashboard__chart {
  width: 100%;
}

/* ---------- 数据资产 ---------- */
.dashboard__assets {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.dashboard__asset-card {
  border: 1px solid #e5e6eb;
  border-radius: 8px;
  padding: 16px;
}

.dashboard__asset-label {
  font-size: 13px;
  color: #86909c;
  margin-bottom: 8px;
}

.dashboard__asset-value {
  font-size: 24px;
  font-weight: 600;
  color: #1d2129;
}

/* ---------- Worker 资源 ---------- */
.dashboard__worker-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.dashboard__worker-card {
  border: 1px solid #e5e6eb;
  border-radius: 8px;
  padding: 16px;
}

.dashboard__worker-label {
  font-size: 13px;
  color: #86909c;
  margin-bottom: 8px;
}

.dashboard__worker-value {
  font-size: 20px;
  font-weight: 600;
  color: #1d2129;
}

.dashboard__worker-value--green {
  color: #00b42a;
}

.dashboard__worker-suffix {
  font-size: 14px;
  font-weight: 400;
  color: #86909c;
  margin-left: 4px;
}

/* ---------- 即将触发 ---------- */
.dashboard__trigger-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dashboard__trigger-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 16px;
  border: 1px solid #e5e6eb;
  border-radius: 8px;
}

.dashboard__trigger-name {
  font-size: 14px;
  color: #1d2129;
  font-weight: 500;
}

.dashboard__trigger-time {
  font-size: 13px;
  color: #86909c;
}
</style>
