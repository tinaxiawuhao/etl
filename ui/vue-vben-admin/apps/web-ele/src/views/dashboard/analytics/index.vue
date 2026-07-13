<script lang="ts" setup>
import type { EchartsUIType } from '@vben/plugins/echarts';

import type { AnalyticsOverview } from '#/api/analytics';

import { nextTick, onMounted, ref } from 'vue';

import { IconifyIcon } from '@vben/icons';
import { EchartsUI, useEcharts } from '@vben/plugins/echarts';

import {
  ElEmpty,
  ElSkeleton,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import { fetchAnalyticsOverviewApi } from '#/api/analytics';

const loading = ref(false);
const overview = ref<AnalyticsOverview>();
const trendChartRef = ref<EchartsUIType>();
const statusChartRef = ref<EchartsUIType>();
const { renderEcharts: renderTrendChart } = useEcharts(trendChartRef);
const { renderEcharts: renderStatusChart } = useEcharts(statusChartRef);

const emptyOverview: AnalyticsOverview = {
  assets: {
    datasourceCount: 0,
    ftpCount: 0,
    projectCount: 0,
    publishedShellCount: 0,
  },
  hourlyTrend: [],
  riskyTasks: [],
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
    overview.value = await fetchAnalyticsOverviewApi();
    await nextTick();
    renderCharts();
  } finally {
    loading.value = false;
  }
}

function renderCharts() {
  const data = overview.value || emptyOverview;
  renderTrendChart({
    grid: {
      bottom: 8,
      containLabel: true,
      left: 8,
      right: 12,
      top: 24,
    },
    legend: {
      data: ['执行次数', '失败次数'],
      right: 8,
      top: 0,
    },
    series: [
      {
        data: data.hourlyTrend.map((item) => item.totalCount),
        name: '执行次数',
        smooth: true,
        type: 'line',
      },
      {
        data: data.hourlyTrend.map((item) => item.failureCount),
        name: '失败次数',
        smooth: true,
        type: 'line',
      },
    ],
    tooltip: {
      trigger: 'axis',
    },
    xAxis: {
      boundaryGap: false,
      data: data.hourlyTrend.map((item) => item.label),
      type: 'category',
    },
    yAxis: {
      minInterval: 1,
      splitNumber: 4,
      type: 'value',
    },
  });
  renderStatusChart({
    legend: {
      bottom: 0,
    },
    series: [
      {
        data: data.statusDistribution,
        emphasis: {
          itemStyle: {
            shadowBlur: 8,
            shadowColor: 'rgba(0, 0, 0, 0.18)',
          },
        },
        radius: ['48%', '70%'],
        type: 'pie',
      },
    ],
    tooltip: {
      trigger: 'item',
    },
  });
}

function formatDuration(seconds?: number) {
  const value = seconds || 0;
  if (value < 60) {
    return `${value}s`;
  }
  if (value < 3600) {
    return `${Math.round(value / 60)}m`;
  }
  return `${(value / 3600).toFixed(1)}h`;
}

function getSuccessRateType(rate?: number) {
  if ((rate || 0) >= 95) {
    return 'success';
  }
  if ((rate || 0) >= 80) {
    return 'warning';
  }
  return 'danger';
}

onMounted(loadOverview);
</script>

<template>
  <div class="p-5">
    <ElSkeleton :loading="loading && !overview" animated>
      <template #template>
        <div class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-4">
          <div
            v-for="item in 4"
            :key="item"
            class="bg-card h-32 rounded-lg border p-4"
          ></div>
        </div>
      </template>
      <template #default>
        <div class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-4">
          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="flex items-start justify-between">
              <div>
                <p class="text-muted-foreground text-sm">近 1 小时活跃任务</p>
                <p class="mt-3 text-3xl font-semibold">
                  {{ overview?.summary.activeLastHourTaskCount || 0 }}
                </p>
              </div>
              <span class="rounded-md bg-blue-50 p-2 text-blue-600">
                <IconifyIcon icon="lucide:activity" />
              </span>
            </div>
            <p class="text-muted-foreground mt-3 text-xs">
              按最近一个已闭合小时统计
            </p>
          </div>

          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="flex items-start justify-between">
              <div>
                <p class="text-muted-foreground text-sm">今日成功率</p>
                <p class="mt-3 text-3xl font-semibold">
                  {{ overview?.summary.todaySuccessRate ?? 100 }}%
                </p>
              </div>
              <ElTag
                :type="getSuccessRateType(overview?.summary.todaySuccessRate)"
              >
                {{ overview?.summary.todayTotal || 0 }} 次
              </ElTag>
            </div>
            <p class="text-muted-foreground mt-3 text-xs">
              按今日已结束任务计算
            </p>
          </div>

          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="flex items-start justify-between">
              <div>
                <p class="text-muted-foreground text-sm">今日失败任务</p>
                <p class="mt-3 text-3xl font-semibold text-red-600">
                  {{ overview?.summary.todayFailureCount || 0 }}
                </p>
              </div>
              <span class="rounded-md bg-red-50 p-2 text-red-600">
                <IconifyIcon icon="lucide:circle-alert" />
              </span>
            </div>
            <p class="text-muted-foreground mt-3 text-xs">
              最近失败优先进入风险排行
            </p>
          </div>

          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="flex items-start justify-between">
              <div>
                <p class="text-muted-foreground text-sm">平均执行耗时</p>
                <p class="mt-3 text-3xl font-semibold">
                  {{ formatDuration(overview?.summary.averageDurationSeconds) }}
                </p>
              </div>
              <span class="rounded-md bg-amber-50 p-2 text-amber-600">
                <IconifyIcon icon="lucide:timer" />
              </span>
            </div>
            <p class="text-muted-foreground mt-3 text-xs">
              今日已结束任务平均值
            </p>
          </div>
        </div>

        <div class="mt-4 grid grid-cols-1 gap-4 xl:grid-cols-3">
          <div
            class="bg-card border-border rounded-lg border p-4 shadow-sm xl:col-span-2"
          >
            <div class="mb-3 flex items-center justify-between">
              <h2 class="text-base font-semibold">近 24 小时执行趋势</h2>
              <span class="text-muted-foreground text-xs">按开始时间分桶</span>
            </div>
            <div class="h-72">
              <EchartsUI ref="trendChartRef" />
            </div>
          </div>

          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="mb-3 flex items-center justify-between">
              <h2 class="text-base font-semibold">任务状态分布</h2>
              <span class="text-muted-foreground text-xs">今日统计</span>
            </div>
            <div class="h-72">
              <EchartsUI ref="statusChartRef" />
            </div>
          </div>
        </div>

        <div class="mt-4 grid grid-cols-1 gap-4 xl:grid-cols-3">
          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="grid grid-cols-1 gap-4 2xl:grid-cols-2">
              <div>
                <div class="mb-3 flex h-6 items-center justify-between">
                  <h2 class="text-sm font-semibold">数据资产</h2>
                  <span class="text-muted-foreground text-xs">主数据规模</span>
                </div>
                <div
                  class="grid grid-cols-2 gap-3 sm:grid-cols-4 xl:grid-cols-2"
                >
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">项目</p>
                    <p class="mt-2 text-xl font-semibold">
                      {{ overview?.assets.projectCount || 0 }}
                    </p>
                  </div>
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">发布脚本</p>
                    <p class="mt-2 text-xl font-semibold">
                      {{ overview?.assets.publishedShellCount || 0 }}
                    </p>
                  </div>
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">数据源</p>
                    <p class="mt-2 text-xl font-semibold">
                      {{ overview?.assets.datasourceCount || 0 }}
                    </p>
                  </div>
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">FTP</p>
                    <p class="mt-2 text-xl font-semibold">
                      {{ overview?.assets.ftpCount || 0 }}
                    </p>
                  </div>
                </div>
              </div>

              <div>
                <div class="mb-3 flex h-6 items-center justify-between">
                  <h2 class="text-sm font-semibold">Worker 执行资源</h2>
                  <ElTag
                    size="small"
                    :type="
                      overview?.workerResource?.staleWorkerCount
                        ? 'warning'
                        : 'success'
                    "
                  >
                    {{ overview?.workerResource?.onlineWorkerCount || 0 }} /
                    {{ overview?.workerResource?.totalWorkerCount || 0 }}
                  </ElTag>
                </div>
                <div class="grid grid-cols-2 gap-3">
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">可用槽位</p>
                    <p class="mt-2 text-xl font-semibold text-green-600">
                      {{ overview?.workerResource?.availableSlotCount || 0 }}
                    </p>
                  </div>
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">运行槽位</p>
                    <p class="mt-2 text-xl font-semibold">
                      {{ overview?.workerResource?.runningSlotCount || 0 }}
                      <span class="text-muted-foreground text-sm">
                        / {{ overview?.workerResource?.maxSlotCount || 0 }}
                      </span>
                    </p>
                  </div>
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">在线 Worker</p>
                    <p class="mt-2 text-xl font-semibold">
                      {{ overview?.workerResource?.onlineWorkerCount || 0 }}
                    </p>
                  </div>
                  <div class="rounded-md border p-3">
                    <p class="text-muted-foreground text-xs">心跳过期</p>
                    <p
                      class="mt-2 text-xl font-semibold"
                      :class="
                        overview?.workerResource?.staleWorkerCount
                          ? 'text-amber-600'
                          : ''
                      "
                    >
                      {{ overview?.workerResource?.staleWorkerCount || 0 }}
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="mb-3 flex items-center justify-between">
              <h2 class="text-base font-semibold">即将触发</h2>
              <span class="text-muted-foreground text-xs">后续调度</span>
            </div>
            <div
              v-if="overview?.upcomingTriggers.length"
              class="grid grid-cols-1 gap-3"
            >
              <div
                v-for="item in overview.upcomingTriggers"
                :key="item.shellPublishId"
                class="rounded-md border p-3"
              >
                <div class="flex items-center justify-between gap-2">
                  <span class="truncate text-sm font-medium">
                    {{ item.name || '未命名任务' }}
                  </span>
                  <ElTag size="small" type="info">
                    {{ item.state || '-' }}
                  </ElTag>
                </div>
                <p class="text-muted-foreground mt-2 text-xs">
                  {{ item.nextFireTime || '暂无下次触发时间' }}
                </p>
              </div>
            </div>
            <ElEmpty v-else :image-size="64" description="暂无即将触发任务" />
          </div>

          <div class="bg-card border-border rounded-lg border p-4 shadow-sm">
            <div class="mb-3 flex items-center justify-between">
              <h2 class="text-base font-semibold">高风险任务排行</h2>
              <span class="text-muted-foreground text-xs">近 7 天失败次数</span>
            </div>
            <ElTable
              v-if="overview?.riskyTasks.length"
              :data="overview.riskyTasks"
              border
              stripe
            >
              <ElTableColumn label="任务名称" min-width="180" prop="name" />
              <ElTableColumn label="失败次数" prop="failureCount" width="110" />
              <ElTableColumn label="平均耗时" width="120">
                <template #default="{ row }">
                  {{ formatDuration(row.averageDurationSeconds) }}
                </template>
              </ElTableColumn>
            </ElTable>
            <ElEmpty
              v-else
              :image-size="72"
              description="近 7 天暂无失败任务"
            />
          </div>
        </div>
      </template>
    </ElSkeleton>
  </div>
</template>
