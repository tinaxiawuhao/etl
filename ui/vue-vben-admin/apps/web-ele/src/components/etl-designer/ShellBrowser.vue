<script lang="ts" setup>
/**
 * ETL Designer — Shell 文件浏览器
 *
 * 对应旧框架 Design.vue 的主体功能：
 * - 左侧项目列表，右侧目录/文件网格
 * - 面包屑目录导航
 * - 新增/编辑/删除/移动 目录和文件（ktr/kjb）
 * - 点击目录进入子目录，点击文件打开画布
 */
import { computed, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import {
  ElBreadcrumb,
  ElBreadcrumbItem,
  ElButton,
  ElCheckbox,
  ElDialog,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElScrollbar,
  ElTag,
  ElTooltip,
} from 'element-plus';

import { type Project, searchProjectsApi } from '#/api/basic';
import {
  deleteShellApi,
  fetchShellApi,
  fetchShellsByParentApi,
  fetchShellsByProjectApi,
  moveShellsApi,
  saveShellApi,
  type Shell,
} from '#/api/shell';

// ─── 类型 ────────────────────────────────────────────────────────────────────

interface BreadcrumbLink {
  id: number;
  mode: number; // 0 = project root, 1 = directory
  name: string;
}

// ─── 状态 ────────────────────────────────────────────────────────────────────

const router = useRouter();

const projects = ref<Project[]>([]);
const selectedProjectId = ref<null | number>(null);

const shells = ref<Shell[]>([]);
const selectedIds = ref<number[]>([]);

/** 当前打开的目录 ID（null 表示项目根） */
const currentDirId = ref<null | number>(null);
/** 面包屑导航链 */
const breadcrumbs = ref<BreadcrumbLink[]>([]);

/** 剪切板：待移动的 shell ID 列表 */
const moveShellIds = ref<number[]>([]);

// ─── 新增/编辑对话框 ─────────────────────────────────────────────────────────

/** 选择类型对话框 */
const typeDialogVisible = ref(false);

/** 编辑对话框 */
const editDialogVisible = ref(false);
const editForm = ref({
  id: undefined as number | undefined,
  name: '',
  description: '',
  category: '0',
});

// ─── 项目列表 ────────────────────────────────────────────────────────────────

async function loadProjects() {
  try {
    const data = await searchProjectsApi();
    projects.value = data ?? [];
    if (projects.value.length > 0 && !selectedProjectId.value) {
      selectedProjectId.value = projects.value[0]!.id!;
      await openProject(selectedProjectId.value);
    }
  } catch {
    ElMessage.error('加载项目列表失败');
  }
}

// ─── 打开项目根目录 ──────────────────────────────────────────────────────────

async function openProject(projectId: number) {
  selectedProjectId.value = projectId;
  currentDirId.value = null;
  breadcrumbs.value = [];
  selectedIds.value = [];
  await loadShells(0, projectId);
}

// ─── 加载 Shell 列表 ─────────────────────────────────────────────────────────

/**
 * @param mode  0 = 项目根级别, 1 = 子目录
 * @param id    projectId 或 parentId
 */
async function loadShells(mode: number, id: number | string) {
  try {
    if (mode === 0) {
      const data = await fetchShellsByProjectApi(id);
      shells.value = data ?? [];
    } else {
      const data = await fetchShellsByParentApi(selectedProjectId.value!, id);
      shells.value = data ?? [];
    }
  } catch {
    ElMessage.error('加载文件列表失败');
    shells.value = [];
  }
}

// ─── 点击 Shell ──────────────────────────────────────────────────────────────

function handleShellClick(shell: Shell) {
  if (shell.category === '0') {
    // 目录：进入子目录
    currentDirId.value = shell.id!;
    breadcrumbs.value.push({
      id: shell.id!,
      mode: 1,
      name: shell.name || '未命名目录',
    });
    loadShells(1, shell.id!);
    selectedIds.value = [];
  } else {
    // 文件：打开画布
    openCanvas(shell);
  }
}

/** 打开画布编辑器 */
function openCanvas(shell: Shell) {
  router.push({
    path: '/etl-design/canvas',
    query: {
      id: String(shell.id),
      name: shell.name || '未命名',
      category: shell.category,
      projectId: String(selectedProjectId.value || ''),
      parentId: String(currentDirId.value || ''),
    },
  });
}

// ─── 面包屑导航 ──────────────────────────────────────────────────────────────

function handleBreadcrumbClick(index: number) {
  if (index >= breadcrumbs.value.length - 1) return; // 点击最后一级不操作

  // 截断到点击位置
  breadcrumbs.value = breadcrumbs.value.slice(0, index + 1);
  const target = breadcrumbs.value[index]!;

  if (target.mode === 0) {
    currentDirId.value = null;
    loadShells(0, selectedProjectId.value!);
  } else {
    currentDirId.value = target.id;
    loadShells(1, target.id);
  }
  selectedIds.value = [];
}

function handleRootClick() {
  breadcrumbs.value = [];
  currentDirId.value = null;
  loadShells(0, selectedProjectId.value!);
  selectedIds.value = [];
}

// ─── 新增 ────────────────────────────────────────────────────────────────────

function handleNewClick() {
  if (currentDirId.value) {
    // 在目录内新建，弹出类型选择
    typeDialogVisible.value = true;
  } else {
    // 在项目根级别新建，也弹出类型选择
    typeDialogVisible.value = true;
  }
}

function handleTypeSelect(category: string) {
  typeDialogVisible.value = false;
  editForm.value = {
    id: undefined,
    name: '',
    description: '',
    category,
  };
  editDialogVisible.value = true;
}

// ─── 编辑 ────────────────────────────────────────────────────────────────────

async function handleEdit(shell: Shell) {
  try {
    const data = await fetchShellApi(shell.id!);
    editForm.value = {
      id: data?.id,
      name: data?.name || '',
      description: data?.description || '',
      category: data?.category || '0',
    };
    editDialogVisible.value = true;
  } catch {
    ElMessage.error('加载详情失败');
  }
}

async function handleEditSubmit() {
  if (!editForm.value.name.trim()) {
    ElMessage.warning('请输入名称');
    return;
  }

  try {
    const result = await saveShellApi({
      id: editForm.value.id,
      name: editForm.value.name,
      description: editForm.value.description,
      category: editForm.value.category,
      projectId: selectedProjectId.value!,
      parentId: currentDirId.value,
    });

    editDialogVisible.value = false;
    ElMessage.success('保存成功');

    // 刷新列表
    await (currentDirId.value
      ? loadShells(1, currentDirId.value)
      : loadShells(0, selectedProjectId.value!));

    // 新建的文件自动打开画布
    if (
      !editForm.value.id &&
      result &&
      result.id &&
      editForm.value.category !== '0'
    ) {
      openCanvas({
        id: result.id,
        name: editForm.value.name,
        category: editForm.value.category,
        projectId: selectedProjectId.value!,
        parentId: currentDirId.value,
      });
    }
  } catch {
    ElMessage.error('保存失败');
  }
}

// ─── 删除 ────────────────────────────────────────────────────────────────────

async function handleDelete(shell: Shell) {
  try {
    await ElMessageBox.confirm(`确定要删除「${shell.name}」吗？`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    });

    await deleteShellApi(shell.id!);
    ElMessage.success('删除成功');

    await (currentDirId.value
      ? loadShells(1, currentDirId.value)
      : loadShells(0, selectedProjectId.value!));
  } catch {
    // 用户取消
  }
}

// ─── 移动（剪切） ────────────────────────────────────────────────────────────

function handleMove(shell: Shell) {
  moveShellIds.value =
    selectedIds.value.length > 0 ? [...selectedIds.value] : [shell.id!];
  ElMessage.info(
    `已选中 ${moveShellIds.value.length} 个项目，请在目标目录点击"粘贴"`,
  );
}

async function handlePaste() {
  if (moveShellIds.value.length === 0) return;

  try {
    const target = currentDirId.value || 0;
    await moveShellsApi(
      target,
      moveShellIds.value.map((id) => ({ id })),
    );
    ElMessage.success('移动成功');
    moveShellIds.value = [];

    await (currentDirId.value
      ? loadShells(1, currentDirId.value)
      : loadShells(0, selectedProjectId.value!));
  } catch {
    ElMessage.error('移动失败');
  }
}

// ─── 辅助函数 ────────────────────────────────────────────────────────────────

/** 根据类别返回图标名 */
function getCategoryIcon(category: string) {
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

/** 根据类别返回标签颜色 */
function getCategoryColor(category: string) {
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

/** 根据类别返回类型名称 */
function getCategoryLabel(category: string) {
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

/** 判断文本是否超出阈值，用于控制 tooltip 显示 */
function isTextOverflow(text: string | undefined, threshold: number): boolean {
  return (text?.length ?? 0) > threshold;
}

/** 是否显示粘贴按钮 */
const showPaste = computed(() => {
  if (moveShellIds.value.length === 0) return false;
  // 如果剪切的项目已在当前目录中显示，则不显示粘贴
  const currentIds = new Set(shells.value.map((s) => s.id));
  return !moveShellIds.value.some((id) => currentIds.has(id));
});

/** 当前项目名称 */
const currentProjectName = computed(() => {
  const p = projects.value.find((p) => p.id === selectedProjectId.value);
  return p?.name || '项目';
});

// ─── 生命周期 ────────────────────────────────────────────────────────────────

onMounted(() => {
  loadProjects();
});

// 切换项目时重新加载
watch(selectedProjectId, (newId) => {
  if (newId) {
    openProject(newId);
  }
});
</script>

<template>
  <div class="flex h-full overflow-hidden">
    <!-- 左侧项目列表 -->
    <div
      class="flex w-52 flex-shrink-0 flex-col border-r border-gray-200 bg-white"
    >
      <div
        class="border-b border-gray-200 px-3 py-2 text-sm font-semibold text-gray-700"
      >
        项目列表
      </div>
      <ElScrollbar class="flex-1">
        <div
          v-if="projects.length === 0"
          class="p-4 text-center text-xs text-gray-400"
        >
          暂无项目，请先在工程管理中创建
        </div>
        <div
          v-for="project in projects"
          :key="project.id"
          :class="[
            selectedProjectId === project.id
              ? 'border-blue-600 bg-blue-50 font-medium text-blue-700'
              : 'border-transparent text-gray-600 hover:bg-gray-50',
          ]"
          class="border-l-3 cursor-pointer px-3 py-2.5 text-sm transition-colors"
          @click="selectedProjectId = project.id!"
        >
          <div class="truncate" :title="project.name">{{ project.name }}</div>
          <div
            class="mt-0.5 truncate text-xs text-gray-400"
            :title="project.description || '无描述'"
          >
            {{ project.description || '无描述' }}
          </div>
        </div>
      </ElScrollbar>
    </div>

    <!-- 右侧内容区域 -->
    <div class="flex flex-1 flex-col overflow-hidden bg-gray-50">
      <!-- 顶部：面包屑 + 操作 -->
      <div
        class="flex items-center gap-2 border-b border-gray-200 bg-white px-4 py-2"
      >
        <ElBreadcrumb separator="/">
          <ElBreadcrumbItem>
            <span
              class="inline-block max-w-[160px] cursor-pointer truncate align-bottom text-blue-600 hover:underline"
              :title="currentProjectName"
              @click="handleRootClick"
            >
              {{ currentProjectName }}
            </span>
          </ElBreadcrumbItem>
          <ElBreadcrumbItem v-for="(link, index) in breadcrumbs" :key="link.id">
            <span
              :class="[
                index < breadcrumbs.length - 1
                  ? 'cursor-pointer text-blue-600 hover:underline'
                  : 'text-gray-600',
                'inline-block max-w-[160px] truncate align-bottom',
              ]"
              :title="link.name"
              @click="handleBreadcrumbClick(index)"
            >
              {{ link.name }}
            </span>
          </ElBreadcrumbItem>
        </ElBreadcrumb>

        <div class="ml-auto flex items-center gap-2">
          <ElButton size="small" type="primary" @click="handleNewClick">
            <IconifyIcon class="mr-1" icon="lucide:plus" />
            新建
          </ElButton>
          <ElButton v-if="showPaste" size="small" @click="handlePaste">
            <IconifyIcon class="mr-1" icon="lucide:clipboard" />
            粘贴 ({{ moveShellIds.length }})
          </ElButton>
        </div>
      </div>

      <!-- Shell 网格 -->
      <ElScrollbar class="flex-1">
        <div class="grid grid-cols-[repeat(auto-fill,minmax(200px,1fr))] gap-4 p-4">
          <!-- 新建卡片 -->
          <div
            class="flex h-[120px] cursor-pointer items-center justify-center rounded-lg border-2 border-dashed border-gray-300 transition-colors hover:border-blue-400 hover:bg-blue-50"
            @click="handleNewClick"
          >
            <div class="flex flex-col items-center text-gray-400">
              <IconifyIcon :size="28" icon="lucide:plus" />
              <span class="mt-1 text-xs">新建</span>
            </div>
          </div>

          <!-- 粘贴卡片 -->
          <div
            v-if="showPaste"
            class="flex h-[120px] cursor-pointer items-center justify-center rounded-lg border-2 border-dashed border-green-300 transition-colors hover:border-green-400 hover:bg-green-50"
            @click="handlePaste"
          >
            <div class="flex flex-col items-center text-green-500">
              <IconifyIcon :size="28" icon="lucide:clipboard" />
              <span class="mt-1 text-xs">粘贴 ({{ moveShellIds.length }})</span>
            </div>
          </div>

          <!-- Shell 卡片列表 -->
          <div
            v-for="shell in shells"
            :key="shell.id"
            :class="[
              selectedIds.includes(shell.id!)
                ? 'border-blue-400 ring-1 ring-blue-200'
                : 'border-gray-200',
            ]"
            class="group relative flex h-[120px] flex-col rounded-lg border bg-white shadow-sm transition-all hover:shadow-md"
          >
            <!-- 主体：点击进入 -->
            <div
              class="flex flex-1 cursor-pointer items-start gap-2.5 p-3"
              @click="handleShellClick(shell)"
            >
              <IconifyIcon
                :class="{
                  'text-yellow-500': shell.category === '0',
                  'text-orange-500': shell.category === '1',
                  'text-green-600': shell.category === '2',
                }"
                :icon="getCategoryIcon(shell.category)"
                :size="24"
              />
              <div class="min-w-0 flex-1">
                <ElTooltip
                  :content="shell.name"
                  :disabled="!isTextOverflow(shell.name, 18)"
                  placement="top"
                >
                  <div class="line-clamp-2 h-10 text-sm font-medium leading-snug text-gray-800">
                    {{ shell.name }}
                  </div>
                </ElTooltip>
                <ElTooltip
                  :content="shell.description || getCategoryLabel(shell.category)"
                  :disabled="
                    !isTextOverflow(
                      shell.description || getCategoryLabel(shell.category),
                      20,
                    )
                  "
                  placement="top"
                >
                  <div class="mt-0.5 truncate text-xs text-gray-400">
                    {{ shell.description || getCategoryLabel(shell.category) }}
                  </div>
                </ElTooltip>
              </div>
            </div>

            <!-- 底部：选择 + 操作 -->
            <div
              class="flex items-center justify-between border-t border-gray-100 px-3 py-1.5"
            >
              <ElCheckbox
                :model-value="selectedIds.includes(shell.id!)"
                @click.stop
                @update:model-value="
                  (val: string | number | boolean) => {
                    if (val) {
                      selectedIds.push(shell.id!);
                    } else {
                      selectedIds = selectedIds.filter((id) => id !== shell.id);
                    }
                  }
                "
              />
              <ElDropdown trigger="click" @click.stop>
                <ElButton size="small" text type="primary">操作</ElButton>
                <template #dropdown>
                  <ElDropdownMenu>
                    <ElDropdownItem @click="handleEdit(shell)">
                      <IconifyIcon
                        :size="14"
                        class="mr-1"
                        icon="lucide:pencil"
                      />
                      修改
                    </ElDropdownItem>
                    <ElDropdownItem @click="handleDelete(shell)">
                      <IconifyIcon
                        :size="14"
                        class="mr-1"
                        icon="lucide:trash-2"
                      />
                      删除
                    </ElDropdownItem>
                    <ElDropdownItem @click="handleMove(shell)">
                      <IconifyIcon :size="14" class="mr-1" icon="lucide:move" />
                      移动
                    </ElDropdownItem>
                  </ElDropdownMenu>
                </template>
              </ElDropdown>
            </div>
          </div>
        </div>

        <!-- 空状态 -->
        <ElEmpty
          v-if="shells.length === 0"
          :image-size="80"
          description="当前目录为空，点击「新建」创建目录或脚本"
        />
      </ElScrollbar>
    </div>

    <!-- 新建类型选择对话框 -->
    <ElDialog
      v-model="typeDialogVisible"
      :close-on-click-modal="false"
      title="新建"
      width="400px"
    >
      <div class="flex justify-center gap-4 py-4">
        <div
          class="flex w-24 cursor-pointer flex-col items-center rounded-lg border-2 border-gray-200 p-4 transition-colors hover:border-yellow-400 hover:bg-yellow-50"
          @click="handleTypeSelect('0')"
        >
          <IconifyIcon
            :size="32"
            class="text-yellow-500"
            icon="lucide:folder"
          />
          <span class="mt-2 text-sm">目录</span>
        </div>
        <div
          class="flex w-24 cursor-pointer flex-col items-center rounded-lg border-2 border-gray-200 p-4 transition-colors hover:border-green-400 hover:bg-green-50"
          @click="handleTypeSelect('2')"
        >
          <IconifyIcon
            :size="32"
            class="text-green-600"
            icon="lucide:file-text"
          />
          <span class="mt-2 text-sm">转换(KTR)</span>
        </div>
        <div
          class="flex w-24 cursor-pointer flex-col items-center rounded-lg border-2 border-gray-200 p-4 transition-colors hover:border-orange-400 hover:bg-orange-50"
          @click="handleTypeSelect('1')"
        >
          <IconifyIcon
            :size="32"
            class="text-orange-500"
            icon="lucide:workflow"
          />
          <span class="mt-2 text-sm">任务(KJB)</span>
        </div>
      </div>
    </ElDialog>

    <!-- 编辑对话框 -->
    <ElDialog
      v-model="editDialogVisible"
      :close-on-click-modal="false"
      :title="editForm.id ? '修改' : '新建'"
      width="420px"
    >
      <ElForm
        label-position="right"
        label-width="70px"
        @submit.prevent="handleEditSubmit"
      >
        <ElFormItem label="类型">
          <ElTag :type="getCategoryColor(editForm.category)">
            {{ getCategoryLabel(editForm.category) }}
          </ElTag>
        </ElFormItem>
        <ElFormItem label="名称" required>
          <ElInput
            v-model="editForm.name"
            maxlength="100"
            placeholder="请输入名称"
          />
        </ElFormItem>
        <ElFormItem label="描述">
          <ElInput
            v-model="editForm.description"
            :rows="3"
            maxlength="500"
            placeholder="可选描述"
            type="textarea"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="editDialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="handleEditSubmit">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
:deep(.el-form-item__label) {
  font-weight: 500;
}

:deep(.el-form-item + .el-form-item) {
  margin-top: 4px;
}
</style>
