<script lang="ts" setup>
import type { RunningProcess } from '#/api/task';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import {
  fetchRunningProcessesApi,
  shutdownRunningProcessApi,
} from '#/api/task';
import { formatTaskDate } from '#/utils/date';

const loading = ref(false);
const rows = ref<RunningProcess[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });

function getCategoryLabel(value?: string) {
  if (value === '1') return '作业';
  if (value === '2') return '转换';
  return value || '-';
}

function getCategoryType(value?: string) {
  if (value === '1') return 'primary';
  if (value === '2') return 'success';
  return 'info';
}

function getOwnerLabel(value?: string) {
  if (value === 'designer') return '调试';
  if (value === 'task') return '任务';
  return value || '-';
}

function getProdLabel(value?: string) {
  return value === '1' ? '生产' : '调试';
}

function getProdType(value?: string) {
  return value === '1' ? 'success' : 'info';
}

async function loadRows() {
  loading.value = true;
  try {
    const result = await fetchRunningProcessesApi({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      payload: query.payload,
    });
    rows.value = result.items ?? [];
    total.value = result.total ?? 0;
  } catch {
    rows.value = [];
    total.value = 0;
    ElMessage.error('加载运行实例失败');
  } finally {
    loading.value = false;
  }
}

async function shutdownProcess(row: RunningProcess) {
  await ElMessageBox.confirm(
    `确认停止运行实例「${row.instanceName || row.instanceId || row.id}」？该操作不会下线发布任务。`,
    '停止确认',
    {
      type: 'warning',
    },
  );
  const result = await shutdownRunningProcessApi(row.id);
  ElMessage.success(result?.message || '停止指令已发送');
  await loadRows();
}

async function shutdownProcessRow(row: unknown) {
  await shutdownProcess(row as RunningProcess);
}

onMounted(loadRows);
</script>

<template>
  <Page title="任务子进程管理">
    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <ElInput
        v-model="query.payload"
        clearable
        class="w-72"
        placeholder="搜索运行实例"
        @clear="loadRows"
        @keyup.enter="loadRows"
      >
        <template #prefix>
          <IconifyIcon icon="lucide:search" />
        </template>
      </ElInput>
      <ElButton @click="loadRows">
        <IconifyIcon class="mr-1" icon="lucide:refresh-cw" />
        刷新
      </ElButton>
    </div>

    <ElTable v-loading="loading" :data="rows" border stripe>
      <ElTableColumn
        label="实例名称"
        min-width="190"
        prop="instanceName"
        show-overflow-tooltip
      />
      <ElTableColumn align="center" label="类型" width="90">
        <template #default="{ row }">
          <ElTag :type="getCategoryType(row.category)" size="small">
            {{ getCategoryLabel(row.category) }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn align="center" label="来源" width="90">
        <template #default="{ row }">
          {{ getOwnerLabel(row.owner) }}
        </template>
      </ElTableColumn>
      <ElTableColumn align="center" label="环境" width="90">
        <template #default="{ row }">
          <ElTag :type="getProdType(row.prod)" size="small">
            {{ getProdLabel(row.prod) }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn label="启动时间" min-width="170">
        <template #default="{ row }">
          {{ formatTaskDate(row.createTime) }}
        </template>
      </ElTableColumn>
      <ElTableColumn
        label="运行实例"
        min-width="220"
        prop="instanceId"
        show-overflow-tooltip
      />
      <ElTableColumn align="center" label="发布ID" width="100">
        <template #default="{ row }">
          {{ row.shellPublishId || '-' }}
        </template>
      </ElTableColumn>
      <ElTableColumn align="center" label="脚本ID" width="100">
        <template #default="{ row }">
          {{ row.shellId || '-' }}
        </template>
      </ElTableColumn>
      <ElTableColumn fixed="right" label="操作" width="90">
        <template #default="{ row }">
          <ElButton link type="danger" @click="shutdownProcessRow(row)">
            停止
          </ElButton>
        </template>
      </ElTableColumn>
    </ElTable>

    <div class="mt-4 flex justify-end">
      <ElPagination
        v-model:current-page="query.pageNo"
        v-model:page-size="query.pageSize"
        :page-sizes="[18, 36, 60]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="loadRows"
        @size-change="loadRows"
      />
    </div>
  </Page>
</template>
