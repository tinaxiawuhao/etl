<script lang="ts" setup>
import type { Project } from '#/api/basic';
import type { LineageAsset } from '#/api/lineage';
import type { Shell } from '#/api/shell';
import type {
  TraceAsset,
  TraceRun,
  TraceRunDetail,
  TraceRunFieldMapping,
} from '#/api/trace';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElDatePicker,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElDrawer,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
  ElTag,
} from 'element-plus';

import { searchProjectsApi } from '#/api/basic';
import { pageLineageAssetsApi } from '#/api/lineage';
import { fetchShellsByParentApi, fetchShellsByProjectApi } from '#/api/shell';
import { fetchBatchTaskLogApi, fetchStreamingTaskLogApi } from '#/api/task';
import {
  fetchTraceRunDetailApi,
  fetchTraceRunFieldsApi,
  pageTraceRunsApi,
} from '#/api/trace';
import TraceFieldMappingTable from '#/components/etl-designer/trace/TraceFieldMappingTable.vue';
import TraceRunTable from '#/components/etl-designer/trace/TraceRunTable.vue';
import { formatDateTime } from '#/utils/date';

const router = useRouter();
const projects = ref<Project[]>([]);
const assetOptions = ref<LineageAsset[]>([]);
const shellOptions = ref<Shell[]>([]);
const runs = ref<TraceRun[]>([]);
const total = ref(0);
const pageNo = ref(1);
const pageSize = ref(10);
const loading = ref(false);
const optionLoading = ref(false);
const detailLoading = ref(false);
const fieldMappingLoading = ref(false);
const drawerVisible = ref(false);
const detail = ref<null | TraceRunDetail>(null);
const fieldMappings = ref<TraceRunFieldMapping[]>([]);
const activeTab = ref('relations');
const logDialogVisible = ref(false);
const logLoading = ref(false);
const logContent = ref('');
let keywordSearchTimer: ReturnType<typeof setTimeout> | undefined;

const filters = reactive({
  assetId: undefined as number | undefined,
  dateRange: [] as string[],
  fieldName: '',
  keyword: '',
  projectId: undefined as number | undefined,
  runType: '',
  shellId: undefined as number | undefined,
  status: '',
});

const selectableProjects = computed(() => {
  return projects.value.filter(
    (item): item is { id: number } & Project => item.id !== undefined,
  );
});

const selectableShells = computed(() => {
  return shellOptions.value.filter(
    (item): item is { id: number } & Shell => item.id !== undefined,
  );
});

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

function scriptName(run?: TraceRun) {
  if (!run) return '-';
  return run.shellName || (run.shellId ? String(run.shellId) : '-');
}

function formatDuration(value?: number) {
  if (value === undefined || value === null) return '-';
  if (value < 1000) return `${value} ms`;
  return `${(value / 1000).toFixed(2)} s`;
}

async function loadProjects() {
  projects.value = await searchProjectsApi();
  const first = selectableProjects.value[0];
  if (!filters.projectId && first?.id) {
    filters.projectId = first.id;
  }
}

async function loadAssetOptions() {
  if (!filters.projectId) return;
  const result = await pageLineageAssetsApi({
    pageNo: 1,
    pageSize: 100,
    projectId: filters.projectId,
  });
  assetOptions.value = result.items;
}

async function loadShellOptions() {
  if (!filters.projectId) return;
  const roots = await fetchShellsByProjectApi(filters.projectId);
  const result: Shell[] = [];
  async function collect(items: Shell[]) {
    for (const item of items) {
      if (item.category === '0' && item.id) {
        await collect(await fetchShellsByParentApi(filters.projectId!, item.id));
      } else {
        result.push(item);
      }
    }
  }
  await collect(roots);
  shellOptions.value = result;
}

async function loadOptions() {
  if (!filters.projectId) return;
  optionLoading.value = true;
  try {
    await Promise.all([loadAssetOptions(), loadShellOptions()]);
  } finally {
    optionLoading.value = false;
  }
}

async function loadRuns() {
  if (!filters.projectId) return;
  loading.value = true;
  try {
    const result = await pageTraceRunsApi({
      assetId: filters.assetId || undefined,
      fieldName: filters.fieldName || undefined,
      keyword: filters.keyword || undefined,
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      projectId: filters.projectId,
      runType: filters.runType || undefined,
      shellId: filters.shellId || undefined,
      startedFrom: filters.dateRange[0],
      startedTo: filters.dateRange[1],
      status: filters.status || undefined,
    });
    runs.value = result.items;
    total.value = result.total;
  } finally {
    loading.value = false;
  }
}

async function search() {
  pageNo.value = 1;
  await loadRuns();
}

async function handleProjectChange() {
  filters.assetId = undefined;
  filters.shellId = undefined;
  await loadOptions();
  await search();
}

function handleKeywordInput() {
  if (keywordSearchTimer) {
    clearTimeout(keywordSearchTimer);
  }
  keywordSearchTimer = setTimeout(() => {
    search();
  }, 300);
}

function resetFilters() {
  filters.assetId = undefined;
  filters.dateRange = [];
  filters.fieldName = '';
  filters.keyword = '';
  filters.runType = '';
  filters.shellId = undefined;
  filters.status = '';
  search();
}

function handleSizeChange(size: number) {
  pageSize.value = size;
  loadRuns();
}

function handlePageChange(page: number) {
  pageNo.value = page;
  loadRuns();
}

async function openDetail(row: TraceRun) {
  detailLoading.value = true;
  fieldMappingLoading.value = true;
  drawerVisible.value = true;
  activeTab.value = 'relations';
  fieldMappings.value = [];
  try {
    const [detailResult, fieldResult] = await Promise.all([
      fetchTraceRunDetailApi(row.id),
      fetchTraceRunFieldsApi(row.id),
    ]);
    detail.value = detailResult;
    fieldMappings.value = fieldResult;
  } finally {
    detailLoading.value = false;
    fieldMappingLoading.value = false;
  }
}

async function openLog(row: TraceRun) {
  if (!row.etlRunId) {
    ElMessage.info('暂无任务历史日志');
    return;
  }
  logDialogVisible.value = true;
  logLoading.value = true;
  logContent.value = '';
  try {
    try {
      logContent.value = await fetchBatchTaskLogApi(row.etlRunId);
    } catch {
      logContent.value = await fetchStreamingTaskLogApi(row.etlRunId);
    }
  } catch {
    logContent.value = '暂无日志';
  } finally {
    logLoading.value = false;
  }
}

function openGraph(row: TraceRun) {
  if (!row.shellId && !row.projectId) {
    ElMessage.info('暂无可跳转的血缘图');
    return;
  }
  router.push({
    path: '/etl-lineage',
    query: {
      projectId: row.projectId,
      shellId: row.shellId,
    },
  });
}

onMounted(async () => {
  await loadProjects();
  await loadOptions();
  await loadRuns();
});
</script>

<template>
  <Page auto-content-height>
    <div class="trace-page">
      <div class="trace-toolbar">
        <ElForm :inline="true" :model="filters" class="trace-form">
          <ElFormItem label="工程">
            <ElSelect
              v-model="filters.projectId"
              class="control project-control"
              filterable
              @change="handleProjectChange"
            >
              <ElOption
                v-for="project in selectableProjects"
                :key="project.id"
                :label="project.name || project.id"
                :value="project.id"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="关键词">
            <ElInput
              v-model="filters.keyword"
              class="control keyword-control"
              clearable
              placeholder="资产、步骤"
              @clear="search"
              @input="handleKeywordInput"
              @keyup.enter="search"
            />
          </ElFormItem>
          <ElFormItem label="字段名">
            <ElInput
              v-model="filters.fieldName"
              class="control field-control"
              clearable
              placeholder="源字段、目标字段"
              @clear="search"
              @input="handleKeywordInput"
              @keyup.enter="search"
            />
          </ElFormItem>
          <ElFormItem label="资产">
            <ElSelect
              v-model="filters.assetId"
              class="control asset-control"
              clearable
              filterable
              :loading="optionLoading"
              @change="search"
            >
              <ElOption
                v-for="asset in assetOptions"
                :key="asset.id"
                :label="asset.assetName || asset.assetKey || asset.location || asset.id"
                :value="asset.id"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="脚本">
            <ElSelect
              v-model="filters.shellId"
              class="control shell-control"
              clearable
              filterable
              :loading="optionLoading"
              @change="search"
            >
              <ElOption
                v-for="shell in selectableShells"
                :key="shell.id"
                :label="shell.name || shell.id"
                :value="shell.id"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="类型">
            <ElSelect
              v-model="filters.runType"
              class="control"
              clearable
              @change="search"
            >
              <ElOption label="作业" value="JOB" />
              <ElOption label="转换" value="TRANSFORM" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="状态">
            <ElSelect
              v-model="filters.status"
              class="control"
              clearable
              @change="search"
            >
              <ElOption label="成功" value="SUCCESS" />
              <ElOption label="失败" value="FAILED" />
              <ElOption label="运行中" value="RUNNING" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="时间">
            <ElDatePicker
              v-model="filters.dateRange"
              class="date-control"
              end-placeholder="结束时间"
              range-separator="至"
              start-placeholder="开始时间"
              type="datetimerange"
              value-format="YYYY-MM-DDTHH:mm:ss"
              @change="search"
            />
          </ElFormItem>
          <ElFormItem>
            <ElButton type="primary" @click="search">
              <IconifyIcon class="mr-1" icon="lucide:search" />
              查询
            </ElButton>
            <ElButton @click="resetFilters">
              <IconifyIcon class="mr-1" icon="lucide:rotate-ccw" />
              重置
            </ElButton>
          </ElFormItem>
        </ElForm>
      </div>

      <TraceRunTable
        :loading="loading"
        :rows="runs"
        @detail="openDetail"
        @graph="openGraph"
        @log="openLog"
      />

      <div class="trace-pagination">
        <ElPagination
          v-model:current-page="pageNo"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <ElDrawer v-model="drawerVisible" size="72%" title="溯源批次详情">
      <div class="trace-detail" v-loading="detailLoading">
        <template v-if="detail?.run">
          <ElDescriptions :column="3" border class="detail-summary">
            <ElDescriptionsItem label="批次ID">
              {{ detail.run.id }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="状态">
              <ElTag :type="statusType(detail.run.status)" effect="plain">
                {{ statusLabel(detail.run.status) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="类型">
              {{ runTypeLabel(detail.run.runType) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="脚本名称">
              {{ scriptName(detail.run) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="执行实例">
              {{ detail.run.etlRunId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="耗时">
              {{ formatDuration(detail.run.durationMs) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="开始时间">
              {{ formatDateTime(detail.run.startedAt) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="结束时间">
              {{ formatDateTime(detail.run.finishedAt) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElTabs v-model="activeTab" class="detail-tabs">
            <ElTabPane label="关系快照" name="relations">
              <ElTable :data="detail.relations" border height="360">
                <ElTableColumn
                  label="来源资产"
                  min-width="180"
                  show-overflow-tooltip
                >
                  <template #default="{ row }">
                    {{ assetName(row.sourceAsset) }}
                  </template>
                </ElTableColumn>
                <ElTableColumn
                  label="目标资产"
                  min-width="180"
                  show-overflow-tooltip
                >
                  <template #default="{ row }">
                    {{ assetName(row.targetAsset) }}
                  </template>
                </ElTableColumn>
                <ElTableColumn
                  label="步骤"
                  min-width="150"
                  prop="stepName"
                  show-overflow-tooltip
                />
                <ElTableColumn
                  label="步骤类型"
                  min-width="140"
                  prop="stepType"
                  show-overflow-tooltip
                />
                <ElTableColumn
                  label="关系类型"
                  prop="relationType"
                  width="120"
                />
                <ElTableColumn label="置信度" prop="confidence" width="100" />
              </ElTable>
            </ElTabPane>
            <ElTabPane label="步骤指标" name="metrics">
              <ElTable :data="detail.metrics" border height="360">
                <ElTableColumn
                  label="步骤"
                  min-width="160"
                  prop="stepName"
                  show-overflow-tooltip
                />
                <ElTableColumn label="读取" prop="linesRead" width="100" />
                <ElTableColumn label="写入" prop="linesWritten" width="100" />
                <ElTableColumn label="输入" prop="linesInput" width="100" />
                <ElTableColumn label="输出" prop="linesOutput" width="100" />
                <ElTableColumn label="更新" prop="linesUpdated" width="100" />
                <ElTableColumn label="拒绝" prop="linesRejected" width="100" />
                <ElTableColumn label="错误" prop="errors" width="100" />
                <ElTableColumn
                  label="速度"
                  prop="speed"
                  show-overflow-tooltip
                  width="130"
                />
              </ElTable>
            </ElTabPane>
            <ElTabPane label="字段映射" name="fields">
              <TraceFieldMappingTable
                :loading="fieldMappingLoading"
                :rows="fieldMappings"
              />
            </ElTabPane>
          </ElTabs>
        </template>
        <ElEmpty v-else description="暂无详情" />
      </div>
    </ElDrawer>

    <ElDialog
      v-model="logDialogVisible"
      class="trace-log-dialog"
      title="任务日志"
      width="760px"
    >
      <div class="log-body" v-loading="logLoading">
        <pre>{{ logContent || '暂无日志' }}</pre>
      </div>
    </ElDialog>
  </Page>
</template>

<style scoped>
.trace-page {
  display: flex;
  min-height: 0;
  height: 100%;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  background: #f6f7f9;
}

.trace-toolbar {
  flex: none;
  padding: 12px 12px 0;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  background: #ffffff;
}

.trace-form {
  display: flex;
  flex-wrap: wrap;
}

.control {
  width: 150px;
}

.project-control {
  width: 190px;
}

.keyword-control {
  width: 240px;
}

.field-control {
  width: 200px;
}

.asset-control,
.shell-control {
  width: 180px;
}

.date-control {
  width: 340px;
}

.trace-pagination {
  display: flex;
  flex: none;
  justify-content: flex-end;
  padding: 8px 0 0;
}

.trace-detail {
  min-height: 420px;
}

.detail-summary {
  margin-bottom: 14px;
}

.detail-tabs {
  margin-top: 8px;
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
</style>
