<script lang="ts" setup>
import type { Project } from '#/api/basic';
import type {
  LineageAsset,
  LineageGraph,
  LineageRelation,
} from '#/api/lineage';

import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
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
  ElTag,
} from 'element-plus';

import { searchProjectsApi } from '#/api/basic';
import {
  fetchAssetDownstreamGraphApi,
  fetchAssetUpstreamGraphApi,
  fetchShellLineageGraphApi,
  pageLineageAssetsApi,
  pageLineageLogsApi,
  rebuildProjectLineageApi,
} from '#/api/lineage';

import LineageGraphView from '#/components/etl-designer/lineage/LineageGraph.vue';
import { formatDateTime } from '#/utils/date';

const route = useRoute();
const projects = ref<Project[]>([]);
const assets = ref<LineageAsset[]>([]);
const relations = ref<LineageRelation[]>([]);
const graph = ref<LineageGraph | null>(null);
const logs = ref<any[]>([]);

const loading = ref(false);
const graphLoading = ref(false);
const logLoading = ref(false);
const rebuilding = ref(false);

const total = ref(0);
const pageNo = ref(1);
const pageSize = ref(10);
let keywordSearchTimer: ReturnType<typeof setTimeout> | undefined;

const filters = reactive({
  assetType: '',
  keyword: '',
  projectId: undefined as number | undefined,
});

const assetTypes = [
  'DATABASE_TABLE',
  'FILE',
  'KAFKA_TOPIC',
  'JMS_DESTINATION',
  'MONGODB_COLLECTION',
  'ES_INDEX',
  'REST_API',
  'UNKNOWN',
];

const selectedProjectName = computed(() => {
  return projects.value.find((item) => item.id === filters.projectId)?.name || '';
});

const selectableProjects = computed(() => {
  return projects.value.filter((item): item is Project & { id: number } => item.id !== undefined);
});

function typeLabel(type?: string) {
  const labels: Record<string, string> = {
    DATABASE_TABLE: '数据库表',
    ES_INDEX: 'ES索引',
    FILE: '文件',
    JMS_DESTINATION: 'JMS',
    KAFKA_TOPIC: 'Kafka',
    MONGODB_COLLECTION: 'Mongo集合',
    REST_API: 'REST API',
    UNKNOWN: '未知',
  };
  return type ? labels[type] || type : '-';
}

function relationLabel(type?: string) {
  const labels: Record<string, string> = {
    DIRECT: '直接',
    JOB_AGGREGATED: 'Job聚合',
    READ_WRITE: '读写',
    REFERENCE: '引用',
  };
  return type ? labels[type] || type : '-';
}

function confidenceType(confidence?: string) {
  if (confidence === 'HIGH') return 'success';
  if (confidence === 'LOW') return 'warning';
  return 'info';
}

async function loadProjects() {
  projects.value = await searchProjectsApi();
  const firstProject = selectableProjects.value[0];
  if (!filters.projectId && firstProject) {
    filters.projectId = firstProject.id;
  }
}

async function loadAssets() {
  if (!filters.projectId) return;
  loading.value = true;
  try {
    const result = await pageLineageAssetsApi({
      assetType: filters.assetType || undefined,
      keyword: filters.keyword || undefined,
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      projectId: filters.projectId,
    });
    assets.value = result.items;
    total.value = result.total;
  } finally {
    loading.value = false;
  }
}

async function loadLogs() {
  if (!filters.projectId) return;
  logLoading.value = true;
  try {
    const result = await pageLineageLogsApi({
      pageNo: 1,
      pageSize: 8,
      projectId: filters.projectId,
    });
    logs.value = result.items;
  } finally {
    logLoading.value = false;
  }
}

async function loadUpstream(row: LineageAsset) {
  graphLoading.value = true;
  try {
    graph.value = await fetchAssetUpstreamGraphApi(row.id, 3);
    relations.value = graph.value.relations;
  } finally {
    graphLoading.value = false;
  }
}

async function loadDownstream(row: LineageAsset) {
  graphLoading.value = true;
  try {
    graph.value = await fetchAssetDownstreamGraphApi(row.id, 3);
    relations.value = graph.value.relations;
  } finally {
    graphLoading.value = false;
  }
}

async function loadShellGraph(shellId: number) {
  graphLoading.value = true;
  try {
    graph.value = await fetchShellLineageGraphApi(shellId);
    relations.value = graph.value.relations;
  } finally {
    graphLoading.value = false;
  }
}

async function rebuildProject() {
  if (!filters.projectId) return;
  rebuilding.value = true;
  try {
    const count = await rebuildProjectLineageApi(filters.projectId);
    ElMessage.success(`已提交重建，处理 ${count} 个脚本`);
    await Promise.all([loadAssets(), loadLogs()]);
  } finally {
    rebuilding.value = false;
  }
}

async function search() {
  pageNo.value = 1;
  await Promise.all([loadAssets(), loadLogs()]);
}

function handleKeywordInput() {
  if (keywordSearchTimer) {
    clearTimeout(keywordSearchTimer);
  }
  keywordSearchTimer = setTimeout(() => {
    search();
  }, 300);
}

function handleSizeChange(size: number) {
  pageSize.value = size;
  loadAssets();
}

function handlePageChange(page: number) {
  pageNo.value = page;
  loadAssets();
}

function handleNodeClick(id: string) {
  const asset = assets.value.find((item) => String(item.id) === id);
  if (asset) {
    loadDownstream(asset);
  }
}

onMounted(async () => {
  await loadProjects();
  const projectId = Number(route.query.projectId);
  if (projectId) {
    filters.projectId = projectId;
  }
  await Promise.all([loadAssets(), loadLogs()]);
  const shellId = Number(route.query.shellId);
  if (shellId) {
    await loadShellGraph(shellId);
  }
});

onBeforeUnmount(() => {
  if (keywordSearchTimer) {
    clearTimeout(keywordSearchTimer);
  }
});
</script>

<template>
  <Page title="数据血缘">
    <div class="flex min-h-0 flex-col gap-4">
      <div class="border-border bg-card border p-4">
        <ElForm :inline="true" :model="filters" class="lineage-filter">
          <ElFormItem label="工程">
            <ElSelect
              v-model="filters.projectId"
              class="!w-[220px]"
              filterable
              @change="search"
            >
              <ElOption
                v-for="project in selectableProjects"
                :key="project.id"
                :label="project.name || `项目 #${project.id}`"
                :value="project.id"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="资产类型">
            <ElSelect
              v-model="filters.assetType"
              class="!w-[180px]"
              clearable
              @change="search"
            >
              <ElOption
                v-for="type in assetTypes"
                :key="type"
                :label="typeLabel(type)"
                :value="type"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="关键词">
            <ElInput
              v-model="filters.keyword"
              class="!w-[260px]"
              clearable
              placeholder="资产名 / 数据源 / 表名"
              @clear="search"
              @input="handleKeywordInput"
              @keyup.enter="search"
            />
          </ElFormItem>
          <ElFormItem>
            <ElButton type="primary" @click="search">
              <IconifyIcon icon="lucide:search" class="mr-1" />
              查询
            </ElButton>
            <ElButton
              :loading="rebuilding"
              type="warning"
              @click="rebuildProject"
            >
              <IconifyIcon icon="lucide:refresh-cw" class="mr-1" />
              重建工程血缘
            </ElButton>
          </ElFormItem>
        </ElForm>
        <div class="text-muted-foreground text-sm">
          {{ selectedProjectName || '请选择工程' }}
          <span v-if="total"> · {{ total }} 个资产</span>
        </div>
      </div>

      <div class="grid min-h-0 grid-cols-1 gap-4 xl:grid-cols-[minmax(520px,0.9fr)_minmax(560px,1.1fr)]">
        <div class="border-border bg-card min-h-0 border">
          <div class="flex h-12 items-center justify-between border-b px-4">
            <div class="font-medium">数据资产</div>
            <ElButton text type="primary" @click="loadAssets">
              <IconifyIcon icon="lucide:rotate-cw" />
            </ElButton>
          </div>
          <ElTable
            v-loading="loading"
            :data="assets"
            border
            height="460"
            size="small"
            stripe
          >
            <ElTableColumn label="资产" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                <div class="font-medium">{{ row.assetName || row.assetKey }}</div>
                <div class="text-muted-foreground truncate text-xs">
                  {{ row.location || row.assetKey }}
                </div>
              </template>
            </ElTableColumn>
            <ElTableColumn label="类型" width="110">
              <template #default="{ row }">
                <ElTag size="small">{{ typeLabel(row.assetType) }}</ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn
              label="数据源"
              min-width="120"
              prop="datasourceName"
              show-overflow-tooltip
            />
            <ElTableColumn label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <ElButton link type="primary" @click="loadUpstream(row)">
                  上游
                </ElButton>
                <ElButton link type="primary" @click="loadDownstream(row)">
                  下游
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="flex justify-end p-3">
            <ElPagination
              :current-page="pageNo"
              :page-size="pageSize"
              :page-sizes="[10, 20, 50]"
              :total="total"
              layout="total, sizes, prev, pager, next"
              size="small"
              @current-change="handlePageChange"
              @size-change="handleSizeChange"
            />
          </div>
        </div>

        <div class="border-border bg-card min-h-0 border">
          <div class="flex h-12 items-center justify-between border-b px-4">
            <div class="font-medium">血缘图谱</div>
            <div class="text-muted-foreground text-sm">
              节点 {{ graph?.nodes.length || 0 }} · 边 {{ graph?.edges.length || 0 }}
            </div>
          </div>
          <div v-loading="graphLoading" class="h-[520px]">
            <LineageGraphView :graph="graph" @node-click="handleNodeClick" />
          </div>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-4 xl:grid-cols-2">
        <div class="border-border bg-card border">
          <div class="h-12 border-b px-4 leading-[48px] font-medium">
            关系明细
          </div>
          <ElTable :data="relations" border height="280" size="small" stripe>
            <ElTableColumn label="源资产" prop="sourceAssetName" min-width="160" show-overflow-tooltip />
            <ElTableColumn label="关系" width="100">
              <template #default="{ row }">
                <ElTag size="small" type="info">
                  {{ relationLabel(row.relationType) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn label="目标资产" prop="targetAssetName" min-width="160" show-overflow-tooltip />
            <ElTableColumn label="置信度" width="90">
              <template #default="{ row }">
                <ElTag :type="confidenceType(row.confidence)" size="small">
                  {{ row.confidence || '-' }}
                </ElTag>
              </template>
            </ElTableColumn>
          </ElTable>
        </div>

        <div class="border-border bg-card border">
          <div class="flex h-12 items-center justify-between border-b px-4">
            <div class="font-medium">分析日志</div>
            <ElButton text type="primary" @click="loadLogs">
              <IconifyIcon icon="lucide:rotate-cw" />
            </ElButton>
          </div>
          <ElTable
            v-if="logs.length > 0"
            v-loading="logLoading"
            :data="logs"
            border
            height="280"
            size="small"
            stripe
          >
            <ElTableColumn label="Shell" prop="shellId" width="90" />
            <ElTableColumn label="状态" width="90">
              <template #default="{ row }">
                <ElTag
                  :type="row.status === 'SUCCESS' ? 'success' : 'danger'"
                  size="small"
                >
                  {{ row.status }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn label="关系数" prop="relationCount" width="80" />
            <ElTableColumn label="时间" width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.finishedAt) }}
              </template>
            </ElTableColumn>
            <ElTableColumn label="消息" prop="message" min-width="180" show-overflow-tooltip />
          </ElTable>
          <ElEmpty v-else description="暂无分析日志" :image-size="80" />
        </div>
      </div>
    </div>
  </Page>
</template>

<style scoped>
.lineage-filter :deep(.el-form-item) {
  margin-bottom: 12px;
}
</style>
