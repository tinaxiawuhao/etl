<script lang="ts" setup>
import type {
  BatchTaskHistory,
  StreamingTask,
  TaskDependencyShell,
} from '#/api/task';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElDatePicker,
  ElDialog,
  ElEmpty,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import { fetchShellPublishContentApi } from '#/api/shell';
import {
  fetchStreamingTaskHistoryApi,
  fetchStreamingTaskLogApi,
  fetchStreamingTasksApi,
  stopStreamingTaskApi,
} from '#/api/task';
import { useStomp } from '#/components/etl-designer/composables';
import PublishGraphPreview from '#/components/etl-designer/PublishGraphPreview.vue';
import { formatTaskDate } from '#/utils/date';

const loading = ref(false);
const rows = ref<StreamingTask[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });
const { subscribe } = useStomp();

const currentTask = ref<StreamingTask>();
const historyDialogVisible = ref(false);
const historyLoading = ref(false);
const historyRows = ref<BatchTaskHistory[]>([]);
const historyTotal = ref(0);
const historyQuery = reactive({ pageNo: 1, pageSize: 10 });
const historyDateRange = ref<string[] | undefined>([]);

const logDialogVisible = ref(false);
const logLoading = ref(false);
const logContent = ref('');

const graphDialogVisible = ref(false);
const graphPreviewLoading = ref(false);
const graphPreviewContent = ref('');
const graphPreviewTitle = ref('');

function getStateLabel(value?: string) {
  return value === 'RUNNING' ? '运行中' : value || '-';
}

function getStateType(value?: string) {
  return value === 'RUNNING' ? 'success' : 'info';
}

function getHistoryStatusLabel(value?: string) {
  const labels: Record<string, string> = {
    CANCELLED: '已取消',
    FAILED: '失败',
    RUNNING: '运行中',
    SHUTDOWN: '停机中断',
    SKIPPED_RUNNING: '上次未结束',
    SUCCESS: '成功',
    TIMEOUT: '超时',
  };
  return value ? labels[value] || value : '-';
}

function getHistoryStatusType(value?: string) {
  if (value === 'SUCCESS') return 'success';
  if (['FAILED', 'TIMEOUT', 'SHUTDOWN'].includes(value || '')) return 'danger';
  if (['RUNNING', 'SKIPPED_RUNNING'].includes(value || '')) return 'warning';
  return 'info';
}

function getCategoryLabel(category?: string) {
  switch (category) {
    case '1': {
      return '任务(Job)';
    }
    case '2': {
      return '转换(Transform)';
    }
    default: {
      return category || '-';
    }
  }
}

function getCategoryTagType(category?: string) {
  switch (category) {
    case '1': {
      return 'primary';
    }
    case '2': {
      return 'success';
    }
    default: {
      return 'info';
    }
  }
}

async function loadRows() {
  console.info('[TaskPush][streaming] load rows');
  loading.value = true;
  try {
    const result = await fetchStreamingTasksApi({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      payload: query.payload,
    });
    rows.value = result.items ?? [];
    total.value = result.total ?? 0;
    console.info('[TaskPush][streaming] rows loaded', {
      projectIds: [...new Set(rows.value.map((row) => row.projectId))],
      total: total.value,
    });
  } catch {
    rows.value = [];
    total.value = 0;
    ElMessage.error('加载流处理任务失败');
  } finally {
    loading.value = false;
  }
}

function isTaskMessage(body: any, headers: Record<string, string>) {
  return (
    headers.type === 'task_completed' ||
    headers.type === 'task_failure' ||
    (body?.shellPublishId !== undefined &&
      (body?.status === 'SUCCESS' || body?.status === 'FAILED'))
  );
}

function isCurrentTaskMessage(body: any) {
  return (
    currentTask.value?.id !== undefined &&
    body?.shellPublishId !== undefined &&
    String(currentTask.value.id) === String(body.shellPublishId)
  );
}

function subscribeTaskMessages() {
  console.info('[TaskPush][streaming] subscribe user task messages');
  subscribe('/user/queue/message', async (body: any, headers) => {
    console.info('[TaskPush][streaming] user message received', { body, headers });
    if (!isTaskMessage(body, headers)) {
      console.info('[TaskPush][streaming] ignore non-task message', { body, headers });
      return;
    }
    console.info('[TaskPush][streaming] task event received', { body, headers });
    await loadRows();
    if (historyDialogVisible.value && isCurrentTaskMessage(body)) {
      console.info('[TaskPush][streaming] refresh opened history', body.shellPublishId);
      await loadHistory();
    }
  });
}

async function stopTask(row: StreamingTask) {
  await ElMessageBox.confirm(
    `确认停止并下线任务「${row.name || row.id}」？`,
    '下线确认',
    {
      type: 'warning',
    },
  );
  await stopStreamingTaskApi(row.id);
  ElMessage.success('下线成功');
  await loadRows();
}

async function openHistory(row: StreamingTask) {
  currentTask.value = row;
  historyDialogVisible.value = true;
  historyQuery.pageNo = 1;
  historyDateRange.value = [];
  await loadHistory();
}

async function loadHistory() {
  if (!currentTask.value) return;
  historyLoading.value = true;
  try {
    const result = await fetchStreamingTaskHistoryApi({
      beginTime: historyDateRange.value?.[0],
      endTime: historyDateRange.value?.[1],
      pageNo: historyQuery.pageNo,
      pageSize: historyQuery.pageSize,
      shellPublishId: currentTask.value.id,
    });
    historyRows.value = result.items ?? [];
    historyTotal.value = result.total ?? 0;
  } catch {
    historyRows.value = [];
    historyTotal.value = 0;
    ElMessage.error('加载执行历史失败');
  } finally {
    historyLoading.value = false;
  }
}

async function openLog(row: BatchTaskHistory) {
  logDialogVisible.value = true;
  logLoading.value = true;
  logContent.value = '';
  try {
    logContent.value = await fetchStreamingTaskLogApi(row.id);
  } catch {
    ElMessage.error('日志不存在');
  } finally {
    logLoading.value = false;
  }
}

async function openGraphPreview(row: TaskDependencyShell) {
  graphDialogVisible.value = true;
  graphPreviewLoading.value = true;
  graphPreviewContent.value = '';
  graphPreviewTitle.value = row.name || `发布脚本 ${row.id}`;
  try {
    graphPreviewContent.value = await fetchShellPublishContentApi(row.id);
  } catch {
    ElMessage.error('加载流程图失败');
  } finally {
    graphPreviewLoading.value = false;
  }
}

onMounted(() => {
  subscribeTaskMessages();
  loadRows();
});
</script>

<template>
  <Page title="流处理任务管理">
    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <ElInput
        v-model="query.payload"
        class="w-72"
        clearable
        placeholder="搜索任务"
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

    <ElTable :data="rows" border stripe v-loading="loading">
      <ElTableColumn type="expand" width="48">
        <template #default="{ row }">
          <div class="dependency-shells">
            <ElTable
              v-if="row.dependencyShells?.length"
              :data="row.dependencyShells"
              border
              size="small"
            >
              <ElTableColumn label="脚本名称" prop="name" width="300" />
              <ElTableColumn align="center" label="类型" width="140">
                <template #default="{ row: shell }">
                  <ElTag
                    :type="getCategoryTagType(shell.category)"
                    size="small"
                  >
                    {{ getCategoryLabel(shell.category) }}
                  </ElTag>
                </template>
              </ElTableColumn>
              <ElTableColumn align="center" label="发布ID" width="100">
                <template #default="{ row: shell }">
                  {{ shell.id }}
                </template>
              </ElTableColumn>
              <ElTableColumn align="center" label="脚本ID" width="100">
                <template #default="{ row: shell }">
                  {{ shell.shellId || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn fixed="right" label="操作" width="120">
                <template #default="{ row: shell }">
                  <ElButton
                    link
                    type="primary"
                    @click="openGraphPreview(shell)"
                  >
                    查看流程图
                  </ElButton>
                </template>
              </ElTableColumn>
            </ElTable>
            <ElEmpty v-else :image-size="72" description="暂无依赖脚本" />
          </div>
        </template>
      </ElTableColumn>
      <ElTableColumn label="任务名称" prop="name" width="300" />
      <ElTableColumn align="center" label="状态" width="80">
        <template #default="{ row }">
          <ElTag :type="getStateType(row.state)" size="small">
            {{ getStateLabel(row.state) }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn label="启动时间" min-width="170">
        <template #default="{ row }">
          {{ formatTaskDate(row.startTime) }}
        </template>
      </ElTableColumn>
      <ElTableColumn
        label="运行实例"
        min-width="220"
        prop="instanceId"
        show-overflow-tooltip
      />
      <ElTableColumn fixed="right" label="操作" width="160">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openHistory(row)">
            历史
          </ElButton>
          <ElButton link type="danger" @click="stopTask(row)">下线</ElButton>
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

    <ElDialog
      v-model="historyDialogVisible"
      :close-on-click-modal="false"
      :title="`${currentTask?.name || ''} 执行历史`"
      class="task-history-dialog"
      width="980px"
    >
      <div class="history-body">
        <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
          <ElDatePicker
            v-model="historyDateRange"
            clearable
            end-placeholder="结束日期"
            range-separator="至"
            start-placeholder="开始日期"
            type="daterange"
            value-format="YYYY-MM-DD"
          />
          <ElButton @click="loadHistory">
            <IconifyIcon class="mr-1" icon="lucide:search" />
            查询
          </ElButton>
        </div>

        <ElTable :data="historyRows" border stripe v-loading="historyLoading">
          <ElTableColumn label="开始时间" min-width="170">
            <template #default="{ row }">
              {{ formatTaskDate(row.beginTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="结束时间" min-width="170">
            <template #default="{ row }">
              {{ formatTaskDate(row.endTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn align="center" label="状态" width="90">
            <template #default="{ row }">
              <ElTag :type="getHistoryStatusType(row.status)" size="small">
                {{ getHistoryStatusLabel(row.status) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn
            label="日志通道"
            min-width="220"
            prop="logChannelId"
            show-overflow-tooltip
          />
          <ElTableColumn fixed="right" label="操作" width="90">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openLog(row)">
                日志
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>

        <div class="mt-3 flex justify-end">
          <ElPagination
            v-model:current-page="historyQuery.pageNo"
            v-model:page-size="historyQuery.pageSize"
            :page-sizes="[10, 20, 50]"
            :total="historyTotal"
            layout="total, sizes, prev, pager, next"
            size="small"
            @current-change="loadHistory"
            @size-change="loadHistory"
          />
        </div>
      </div>
    </ElDialog>

    <ElDialog
      v-model="logDialogVisible"
      :close-on-click-modal="false"
      class="task-log-dialog"
      title="任务日志"
      width="760px"
    >
      <div class="log-body" v-loading="logLoading">
        <pre>{{ logContent || '暂无日志' }}</pre>
      </div>
    </ElDialog>

    <ElDialog
      v-model="graphDialogVisible"
      :close-on-click-modal="false"
      :title="`${graphPreviewTitle} 流程图`"
      class="task-graph-dialog"
      width="980px"
    >
      <div class="graph-preview-body" v-loading="graphPreviewLoading">
        <PublishGraphPreview :content="graphPreviewContent" />
      </div>
    </ElDialog>
  </Page>
</template>

<style scoped>
:deep(.task-history-dialog),
:deep(.task-graph-dialog) {
  display: flex;
  flex-direction: column;
  height: 70vh;
}

:deep(.task-history-dialog .el-dialog__body),
:deep(.task-graph-dialog .el-dialog__body) {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.dependency-shells {
  padding: 10px 56px 10px 12px;
  background: var(--el-fill-color-lighter);
}

.history-body {
  display: flex;
  min-height: 0;
  height: 100%;
  flex-direction: column;
}

.log-body {
  min-height: 320px;
  max-height: 560px;
  overflow: auto;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  background: #111827;
  color: #e5e7eb;
}

.log-body pre {
  margin: 0;
  padding: 12px;
  white-space: pre-wrap;
  word-break: break-word;
}

.graph-preview-body {
  height: 100%;
}
</style>
