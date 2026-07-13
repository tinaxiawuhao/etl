<script lang="ts" setup>
import type { TraceAsset, TraceRun } from '#/api/trace';

import { IconifyIcon } from '@vben/icons';

import { ElButton, ElEmpty, ElTable, ElTableColumn, ElTag } from 'element-plus';

import { formatDateTime } from '#/utils/date';

defineProps<{
  loading?: boolean;
  rows: TraceRun[];
}>();

const emit = defineEmits<{
  detail: [row: TraceRun];
  graph: [row: TraceRun];
  log: [row: TraceRun];
}>();

function statusType(status?: string) {
  if (status === 'SUCCESS') return 'success';
  if (status === 'FAILED') return 'danger';
  if (status === 'RUNNING') return 'warning';
  return 'info';
}

function statusLabel(status?: string) {
  const labels: Record<string, string> = {
    FAILED: '失败',
    RUNNING: '运行中',
    SUCCESS: '成功',
  };
  return status ? labels[status] || status : '-';
}

function runTypeLabel(type?: string) {
  const labels: Record<string, string> = {
    JOB: '作业',
    TRANSFORM: '转换',
  };
  return type ? labels[type] || type : '-';
}

function assetName(asset?: TraceAsset) {
  if (!asset) return '-';
  return (
    asset.assetName ||
    asset.tableName ||
    asset.location ||
    asset.assetKey ||
    String(asset.id || '-')
  );
}

function assetSummary(assets?: TraceAsset[]) {
  if (!assets || assets.length === 0) return '-';
  return assets.map((item) => assetName(item)).join('、');
}

function scriptName(run?: TraceRun) {
  if (!run) return '-';
  return run.shellName || (run.shellId ? String(run.shellId) : '-');
}

function formatDuration(value?: number) {
  if (value === undefined || value === null) return '-';
  if (value < 1000) return `${value} ms`;
  return `${(value / 1000).toFixed(2)} s`;
}
</script>

<template>
  <ElTable :data="rows" border class="trace-run-table" height="100%" v-loading="loading">
    <ElTableColumn label="批次ID" prop="id" width="92" />
    <ElTableColumn label="状态" width="96">
      <template #default="{ row }">
        <ElTag :type="statusType(row.status)" effect="plain">
          {{ statusLabel(row.status) }}
        </ElTag>
      </template>
    </ElTableColumn>
    <ElTableColumn label="类型" width="88">
      <template #default="{ row }">
        {{ runTypeLabel(row.runType) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="目标资产" min-width="180" show-overflow-tooltip>
      <template #default="{ row }">
        {{ assetSummary(row.targetAssets) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="来源资产" min-width="180" show-overflow-tooltip>
      <template #default="{ row }">
        {{ assetSummary(row.sourceAssets) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="脚本/运行" min-width="160" show-overflow-tooltip>
      <template #default="{ row }">
        {{ scriptName(row) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="开始时间" width="168">
      <template #default="{ row }">
        {{ formatDateTime(row.startedAt) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="结束时间" width="168">
      <template #default="{ row }">
        {{ formatDateTime(row.finishedAt) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="耗时" width="104">
      <template #default="{ row }">
        {{ formatDuration(row.durationMs) }}
      </template>
    </ElTableColumn>
    <ElTableColumn label="读取" prop="totalLinesRead" width="90" />
    <ElTableColumn label="写入" prop="totalLinesWritten" width="90" />
    <ElTableColumn label="更新" prop="totalLinesUpdated" width="90" />
    <ElTableColumn label="拒绝" prop="totalLinesRejected" width="90" />
    <ElTableColumn label="错误" prop="totalErrors" width="82" />
    <ElTableColumn fixed="right" label="操作" width="168">
      <template #default="{ row }">
        <ElButton link type="primary" @click="emit('detail', row)">
          详情
        </ElButton>
        <ElButton link type="primary" @click="emit('log', row)">
          <IconifyIcon icon="lucide:file-text" />
        </ElButton>
        <ElButton link type="primary" @click="emit('graph', row)">
          <IconifyIcon icon="lucide:network" />
        </ElButton>
      </template>
    </ElTableColumn>
    <template #empty>
      <ElEmpty description="暂无溯源运行批次" />
    </template>
  </ElTable>
</template>

<style scoped>
.trace-run-table {
  min-height: 0;
  flex: 1;
}
</style>
