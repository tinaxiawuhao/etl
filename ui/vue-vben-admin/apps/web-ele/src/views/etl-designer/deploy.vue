<script lang="ts" setup>
import type { Project } from '#/api/basic';
import type { Shell, ShellPublish } from '#/api/shell';

import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElBreadcrumb,
  ElBreadcrumbItem,
  ElButton,
  ElDialog,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElScrollbar,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
  ElTooltip,
} from 'element-plus';

import { searchProjectsApi } from '#/api/basic';
import {
  deployShellPublishApi,
  fetchShellPublishContentApi,
  fetchShellPublishesApi,
  fetchShellPublishReferencesApi,
  fetchShellsByParentApi,
  fetchShellsByProjectApi,
} from '#/api/shell';

import PublishGraphPreview from '#/components/etl-designer/PublishGraphPreview.vue';
import { formatDateTime } from '#/utils/date';

interface BreadcrumbLink {
  id: number;
  name: string;
}

const projects = ref<Project[]>([]);
const selectedProjectId = ref<null | number>(null);
const shells = ref<Shell[]>([]);
const currentDirId = ref<null | number>(null);
const breadcrumbs = ref<BreadcrumbLink[]>([]);
const selectedShell = ref<null | Shell>(null);

const projectLoading = ref(false);
const shellLoading = ref(false);
const publishLoading = ref(false);
const deploySubmitting = ref(false);
const referenceLoading = ref(false);
const previewLoading = ref(false);

const publishes = ref<ShellPublish[]>([]);
const publishPage = ref(1);
const publishPageSize = ref(10);
const publishTotal = ref(0);

const deployDialogVisible = ref(false);
const selectedPublish = ref<null | ShellPublish>(null);
const deployForm = reactive({
  cron: '',
  misfire: 2,
});

const referenceDialogVisible = ref(false);
const references = ref<ShellPublish[]>([]);
const previewContent = ref('');

const misfireOptions = [
  { label: '以错过的第一个频率时间立刻开始执行', value: -1 },
  { label: '以当前时间为触发频率立刻触发一次执行', value: 1 },
  { label: '不触发立即执行', value: 2 },
];

const currentProjectName = computed(() => {
  const project = projects.value.find(
    (item) => item.id === selectedProjectId.value,
  );
  return project?.name || '项目';
});

const selectedShellType = computed(() => {
  if (!selectedShell.value) return '';
  return getCategoryLabel(selectedShell.value.category);
});

function getCategoryIcon(category?: string) {
  switch (category) {
    case '0': {
      return 'lucide:folder';
    }
    case '1': {
      return 'lucide:workflow';
    }
    case '2': {
      return 'lucide:file-text';
    }
    default: {
      return 'lucide:file';
    }
  }
}

function getCategoryLabel(category?: string) {
  switch (category) {
    case '0': {
      return '目录';
    }
    case '1': {
      return '任务(Job)';
    }
    case '2': {
      return '转换(Transform)';
    }
    default: {
      return '未知';
    }
  }
}

function getCategoryTagType(category?: string) {
  switch (category) {
    case '0': {
      return 'warning';
    }
    case '1': {
      return 'danger';
    }
    case '2': {
      return 'success';
    }
    default: {
      return 'info';
    }
  }
}

/** 判断文本是否超出阈值，用于控制 tooltip 显示 */
function isTextOverflow(text: string | undefined, threshold: number): boolean {
  return (text?.length ?? 0) > threshold;
}

function getStreamingLabel(streaming?: string) {
  return streaming === '1' ? '流处理' : '批处理';
}

function isDeployable(shell: Shell) {
  return shell.category === '1';
}

function filterDeployShells(items: Shell[]) {
  return items.filter((item) => item.category === '0' || item.category === '1');
}

async function loadProjects() {
  projectLoading.value = true;
  try {
    projects.value = await searchProjectsApi();
    if (!selectedProjectId.value && projects.value[0]?.id) {
      await openProject(projects.value[0].id);
    }
  } catch {
    ElMessage.error('加载工程列表失败');
  } finally {
    projectLoading.value = false;
  }
}

async function openProject(projectId: number) {
  selectedProjectId.value = projectId;
  currentDirId.value = null;
  breadcrumbs.value = [];
  selectedShell.value = null;
  clearPublishes();
  await loadShells();
}

async function loadShells(parentId?: number) {
  if (!selectedProjectId.value) return;
  shellLoading.value = true;
  try {
    const data = parentId
      ? await fetchShellsByParentApi(selectedProjectId.value, parentId)
      : await fetchShellsByProjectApi(selectedProjectId.value);
    shells.value = filterDeployShells(data ?? []);
  } catch {
    shells.value = [];
    ElMessage.error('加载脚本列表失败');
  } finally {
    shellLoading.value = false;
  }
}

function clearPublishes() {
  publishes.value = [];
  publishPage.value = 1;
  publishTotal.value = 0;
}

async function handleRootClick() {
  currentDirId.value = null;
  breadcrumbs.value = [];
  await loadShells();
}

async function handleBreadcrumbClick(index: number) {
  if (index >= breadcrumbs.value.length - 1) return;
  breadcrumbs.value = breadcrumbs.value.slice(0, index + 1);
  const target = breadcrumbs.value[index]!;
  currentDirId.value = target.id;
  await loadShells(target.id);
}

async function handleShellClick(shell: Shell) {
  if (shell.category === '0') {
    currentDirId.value = shell.id!;
    breadcrumbs.value.push({
      id: shell.id!,
      name: shell.name || '未命名目录',
    });
    await loadShells(shell.id!);
    return;
  }
  if (!isDeployable(shell)) {
    return;
  }
  selectedShell.value = shell;
  publishPage.value = 1;
  await loadPublishes();
}

async function loadPublishes() {
  if (!selectedShell.value?.id) {
    clearPublishes();
    return;
  }
  publishLoading.value = true;
  try {
    const result = await fetchShellPublishesApi({
      id: selectedShell.value.id,
      pageNo: publishPage.value,
      pageSize: publishPageSize.value,
    });
    publishes.value = result.items ?? [];
    publishTotal.value = result.total ?? 0;
  } catch {
    publishes.value = [];
    publishTotal.value = 0;
    ElMessage.error('加载发布历史失败');
  } finally {
    publishLoading.value = false;
  }
}

async function refreshCurrent() {
  await Promise.all([
    loadShells(currentDirId.value ?? undefined),
    loadPublishes(),
  ]);
}

async function openDeploy(row: ShellPublish) {
  selectedPublish.value = row;
  if (row.streaming === '1') {
    await confirmStreamingDeploy(row);
    return;
  }
  deployForm.cron = '';
  deployForm.misfire = 2;
  deployDialogVisible.value = true;
}

async function confirmStreamingDeploy(row: ShellPublish) {
  try {
    await ElMessageBox.confirm(`确认部署发布版本 #${row.id}？`, '部署确认', {
      confirmButtonText: '部署',
      cancelButtonText: '取消',
      type: 'warning',
    });
    await submitDeploy(row);
  } catch {
    // user canceled
  }
}

function cronLooksValid(value: string) {
  const parts = value.trim().split(/\s+/);
  return parts.length === 6 || parts.length === 7;
}

async function submitBatchDeploy() {
  if (!selectedPublish.value) return;
  if (!deployForm.cron.trim()) {
    ElMessage.warning('请输入 CRON 表达式');
    return;
  }
  if (!cronLooksValid(deployForm.cron)) {
    ElMessage.warning('CRON 表达式应包含 6 或 7 段');
    return;
  }
  try {
    await ElMessageBox.confirm(
      `确认部署发布版本 #${selectedPublish.value.id}？`,
      '部署确认',
      {
        confirmButtonText: '部署',
        cancelButtonText: '取消',
        type: 'warning',
      },
    );
    await submitDeploy(selectedPublish.value, {
      cron: deployForm.cron.trim(),
      misfire: deployForm.misfire,
    });
    deployDialogVisible.value = false;
  } catch {
    // user canceled
  }
}

async function submitDeploy(
  row: ShellPublish,
  options?: { cron?: string; misfire?: number },
) {
  deploySubmitting.value = true;
  try {
    await deployShellPublishApi({
      id: row.id,
      ...options,
    });
    ElMessage.success('部署成功');
    await loadPublishes();
  } catch {
    ElMessage.error('部署失败');
  } finally {
    deploySubmitting.value = false;
  }
}

async function openReferences(row: ShellPublish) {
  selectedPublish.value = row;
  previewContent.value = '';
  referenceDialogVisible.value = true;
  referenceLoading.value = true;
  try {
    references.value = await fetchShellPublishReferencesApi({ id: row.id });
  } catch {
    references.value = [];
    ElMessage.warning('该发布版本暂无依赖或依赖加载失败');
  } finally {
    referenceLoading.value = false;
  }
}

async function previewPublish(row: ShellPublish) {
  previewLoading.value = true;
  try {
    previewContent.value = await fetchShellPublishContentApi(row.id);
  } catch {
    previewContent.value = '';
    ElMessage.error('加载预览内容失败');
  } finally {
    previewLoading.value = false;
  }
}

onMounted(loadProjects);
</script>

<template>
  <Page title="脚本部署">
    <div class="deploy-layout">
      <aside class="project-panel" v-loading="projectLoading">
        <div class="panel-title">
          <span>工程</span>
          <ElButton link type="primary" @click="loadProjects">
            <IconifyIcon icon="lucide:refresh-cw" />
          </ElButton>
        </div>
        <ElScrollbar class="min-h-0 flex-1">
          <ElEmpty
            v-if="projects.length === 0"
            :image-size="64"
            description="暂无工程"
          />
          <button
            v-for="project in projects"
            :key="project.id"
            :class="[
              selectedProjectId === project.id
                ? 'border-blue-600 bg-blue-50 text-blue-700'
                : 'border-transparent text-gray-600 hover:bg-gray-50',
            ]"
            class="project-item"
            type="button"
            @click="openProject(project.id!)"
          >
            <span class="truncate text-sm font-medium">{{ project.name }}</span>
            <span class="truncate text-xs text-gray-400">
              {{ project.description || '无描述' }}
            </span>
          </button>
        </ElScrollbar>
      </aside>

      <section class="shell-panel" v-loading="shellLoading">
        <div class="shell-toolbar">
          <ElBreadcrumb separator="/">
            <ElBreadcrumbItem>
              <button
                class="breadcrumb-button"
                type="button"
                @click="handleRootClick"
              >
                {{ currentProjectName }}
              </button>
            </ElBreadcrumbItem>
            <ElBreadcrumbItem
              v-for="(link, index) in breadcrumbs"
              :key="link.id"
            >
              <button
                :class="{ 'text-gray-600': index === breadcrumbs.length - 1 }"
                class="breadcrumb-button"
                type="button"
                @click="handleBreadcrumbClick(index)"
              >
                {{ link.name }}
              </button>
            </ElBreadcrumbItem>
          </ElBreadcrumb>
          <ElButton size="small" @click="refreshCurrent">
            <IconifyIcon class="mr-1" icon="lucide:refresh-cw" />
            刷新
          </ElButton>
        </div>

        <ElScrollbar class="min-h-0 flex-1">
          <div class="shell-list">
            <button
              v-for="shell in shells"
              :key="shell.id"
              :class="[
                selectedShell?.id === shell.id
                  ? 'border-blue-500 bg-blue-50'
                  : 'border-gray-200 bg-white hover:border-blue-300 hover:bg-gray-50',
              ]"
              class="shell-item"
              type="button"
              @click="handleShellClick(shell)"
            >
              <IconifyIcon
                :class="{
                  'text-yellow-500': shell.category === '0',
                  'text-orange-500': shell.category === '1',
                  'text-green-600': shell.category === '2',
                }"
                :icon="getCategoryIcon(shell.category)"
                :size="22"
              />
              <span class="min-w-0 flex-1 text-left">
                <ElTooltip
                  :content="shell.name"
                  :disabled="!isTextOverflow(shell.name, 20)"
                  placement="top"
                >
                  <span class="block h-10 line-clamp-2 text-sm font-medium leading-snug text-gray-800">
                    {{ shell.name }}
                  </span>
                </ElTooltip>
                <ElTooltip
                  :content="shell.description || getCategoryLabel(shell.category)"
                  :disabled="
                    !isTextOverflow(
                      shell.description || getCategoryLabel(shell.category),
                      22,
                    )
                  "
                  placement="top"
                >
                  <span class="mt-0.5 block truncate text-xs text-gray-400">
                    {{ shell.description || getCategoryLabel(shell.category) }}
                  </span>
                </ElTooltip>
              </span>
              <ElTag :type="getCategoryTagType(shell.category)" size="small">
                {{ getCategoryLabel(shell.category) }}
              </ElTag>
            </button>
          </div>
          <ElEmpty
            v-if="shells.length === 0"
            :image-size="72"
            description="当前目录暂无任务脚本"
          />
        </ElScrollbar>
      </section>

      <main class="publish-panel">
        <div class="publish-header">
          <div class="min-w-0">
            <ElTooltip
              :content="selectedShell?.name || ''"
              :disabled="!selectedShell || !isTextOverflow(selectedShell.name, 25)"
              placement="top"
            >
              <h2 class="truncate text-base font-semibold text-gray-900">
                {{ selectedShell?.name || '请选择任务脚本' }}
              </h2>
            </ElTooltip>
            <ElTooltip
              :content="selectedShell ? `${selectedShellType} / ${selectedShell.description || '无描述'}` : ''"
              :disabled="
                !selectedShell ||
                !isTextOverflow(
                  `${selectedShellType} / ${selectedShell.description || '无描述'}`,
                  35,
                )
              "
              placement="top"
            >
              <p class="mt-1 truncate text-xs text-gray-500">
                {{
                selectedShell
                  ? `${selectedShellType} / ${selectedShell.description || '无描述'}`
                  : '选择任务(Job)脚本后查看可部署版本'
              }}
            </p>
            </ElTooltip>
          </div>
          <ElButton :disabled="!selectedShell" @click="loadPublishes">
            <IconifyIcon class="mr-1" icon="lucide:refresh-cw" />
            刷新历史
          </ElButton>
        </div>

        <ElTable
          :data="publishes"
          border
          class="flex-1"
          empty-text="暂无发布记录，请先到「在线设计」菜单发布脚本"
          stripe
          v-loading="publishLoading"
        >
          <ElTableColumn label="发布时间" min-width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            label="描述"
            min-width="220"
            prop="description"
            show-overflow-tooltip
          />
          <ElTableColumn align="center" label="类型" width="90">
            <template #default="{ row }">
              <ElTag
                :type="row.streaming === '1' ? 'success' : 'info'"
                size="small"
              >
                {{ getStreamingLabel(row.streaming) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn align="center" label="部署状态" width="100">
            <template #default="{ row }">
              <ElTag :type="row.prod === '1' ? 'success' : 'info'" size="small">
                {{ row.prod === '1' ? '已部署' : '未部署' }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn
            label="任务ID"
            min-width="180"
            prop="taskId"
            show-overflow-tooltip
          />
          <ElTableColumn fixed="right" label="操作" width="150">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openDeploy(row)"
                >部署</ElButton
              >
              <ElButton link type="primary" @click="openReferences(row)"
                >依赖</ElButton
              >
            </template>
          </ElTableColumn>
        </ElTable>

        <div class="mt-3 flex justify-end">
          <ElPagination
            v-model:current-page="publishPage"
            :page-size="publishPageSize"
            :total="publishTotal"
            layout="total, prev, pager, next"
            size="small"
            @current-change="loadPublishes"
          />
        </div>
      </main>
    </div>

    <ElDialog
      v-model="deployDialogVisible"
      :close-on-click-modal="false"
      title="部署批处理脚本"
      width="520px"
    >
      <ElForm :model="deployForm" label-width="120px">
        <ElFormItem label="CRON 表达式" required>
          <ElInput
            v-model="deployForm.cron"
            placeholder="例如：0 0/5 * * * ?"
          />
        </ElFormItem>
        <ElFormItem label="调度重试策略">
          <ElSelect v-model="deployForm.misfire" class="w-full">
            <ElOption
              v-for="item in misfireOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="deployDialogVisible = false">取消</ElButton>
        <ElButton
          :loading="deploySubmitting"
          type="primary"
          @click="submitBatchDeploy"
        >
          部署
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="referenceDialogVisible"
      :close-on-click-modal="false"
      title="发布依赖"
      width="980px"
    >
      <div class="grid gap-4 lg:grid-cols-[1fr_minmax(420px,0.9fr)]">
        <ElTable
          :data="references"
          border
          empty-text="暂无依赖"
          max-height="460"
          stripe
          v-loading="referenceLoading"
        >
          <ElTableColumn label="脚本名称" min-width="140">
            <template #default="{ row }">
              {{ row.shell?.name || row.name || '-' }}
            </template>
          </ElTableColumn>
          <ElTableColumn align="center" label="类型" width="110">
            <template #default="{ row }">
              <ElTag
                :type="getCategoryTagType(row.shell?.category)"
                size="small"
              >
                {{ getCategoryLabel(row.shell?.category) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn label="发布时间" min-width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            label="描述"
            min-width="180"
            prop="description"
            show-overflow-tooltip
          />
          <ElTableColumn fixed="right" label="操作" width="90">
            <template #default="{ row }">
              <ElButton link type="primary" @click="previewPublish(row)">
                预览
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>

        <div class="preview-panel" v-loading="previewLoading">
          <div class="mb-2 text-sm font-medium text-gray-700">图形预览</div>
          <PublishGraphPreview :content="previewContent" />
        </div>
      </div>
    </ElDialog>
  </Page>
</template>

<style scoped>
.deploy-layout {
  display: grid;
  grid-template-columns: 220px minmax(260px, 360px) minmax(0, 1fr);
  height: calc(100vh - 170px);
  min-height: 560px;
  overflow: hidden;
  border: 1px solid var(--el-border-color-light);
  border-radius: 8px;
  background: #f8fafc;
}

.project-panel,
.shell-panel,
.publish-panel {
  min-height: 0;
  border-right: 1px solid var(--el-border-color-light);
  background: #fff;
}

.project-panel,
.shell-panel {
  display: flex;
  flex-direction: column;
}

.publish-panel {
  display: flex;
  min-width: 0;
  flex-direction: column;
  padding: 14px;
  border-right: 0;
}

.panel-title,
.shell-toolbar,
.publish-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-bottom: 1px solid var(--el-border-color-light);
  padding: 10px 12px;
}

.panel-title {
  font-size: 14px;
  font-weight: 600;
  color: #374151;
}

.project-item {
  display: flex;
  width: 100%;
  flex-direction: column;
  gap: 2px;
  border-left: 3px solid;
  padding: 10px 12px;
  text-align: left;
  transition:
    background-color 0.16s ease,
    color 0.16s ease;
}

.breadcrumb-button {
  color: #2563eb;
  cursor: pointer;
}

.shell-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px;
}

.shell-item {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 62px;
  border-width: 1px;
  border-radius: 8px;
  padding: 10px;
  transition:
    border-color 0.16s ease,
    background-color 0.16s ease;
}

.preview-panel {
  min-width: 0;
}

@media (max-width: 1180px) {
  .deploy-layout {
    grid-template-columns: 200px minmax(240px, 320px) minmax(0, 1fr);
  }
}

@media (max-width: 900px) {
  .deploy-layout {
    grid-template-columns: 1fr;
    height: auto;
  }

  .project-panel,
  .shell-panel,
  .publish-panel {
    min-height: 300px;
    border-right: 0;
    border-bottom: 1px solid var(--el-border-color-light);
  }
}
</style>
