<script lang="ts" setup>
import type { Shell } from '#/api/shell';

import { ref, watch } from 'vue';

import { ElCard, ElDialog, ElMessage } from 'element-plus';

import {
  fetchShellsByParentApi,
  fetchShellsByProjectApi,
} from '#/api/shell';

type ShellCategory = '1' | '2';

interface SelectableShell {
  category: string;
  description?: string;
  id: number;
  label: string;
  name?: string;
}

const props = defineProps<{
  category: ShellCategory;
  emptyText?: string;
  modelValue: boolean;
  parentId?: null | number;
  projectId?: number;
  title?: string;
}>();

const emit = defineEmits<{
  'select': [shell: SelectableShell];
  'update:modelValue': [value: boolean];
}>();

const loading = ref(false);
const shells = ref<SelectableShell[]>([]);

const dialogVisible = ref(props.modelValue);

watch(
  () => props.modelValue,
  (value) => {
    dialogVisible.value = value;
    if (value) {
      void load();
    }
  },
);

watch(dialogVisible, (value) => {
  emit('update:modelValue', value);
});

function isTargetShell(shell: Shell): shell is Shell & { id: number } {
  return shell.category === props.category && shell.id !== undefined;
}

async function load() {
  shells.value = [];
  if (!props.projectId) {
    ElMessage.warning('项目上下文不存在，无法加载脚本列表');
    return;
  }

  loading.value = true;
  try {
    const data =
      props.parentId === undefined || props.parentId === null
        ? await fetchShellsByProjectApi(props.projectId)
        : await fetchShellsByParentApi(props.projectId, props.parentId);
    shells.value = data.filter(isTargetShell).map((shell) => ({
      category: shell.category,
      description: shell.description,
      id: shell.id,
      label: shell.name ?? '',
      name: shell.name,
    }));
  } catch {
    shells.value = [];
    ElMessage.error('加载脚本列表失败');
  } finally {
    loading.value = false;
  }
}

function selectShell(shell: SelectableShell) {
  emit('select', shell);
  dialogVisible.value = false;
}
</script>

<template>
  <ElDialog
    v-model="dialogVisible"
    destroy-on-close
    :title="title ?? '选择脚本'"
    width="750px"
  >
    <div v-loading="loading" class="min-h-28">
      <div v-if="shells.length > 0" class="flex flex-wrap gap-3">
        <ElCard
          v-for="shell in shells"
          :key="shell.id"
          class="w-[180px] cursor-pointer"
          shadow="hover"
          @click="selectShell(shell)"
        >
          <div class="text-sm font-medium">{{ shell.name }}</div>
          <div class="mt-1 text-xs text-gray-400">
            {{ shell.description }}
          </div>
        </ElCard>
      </div>
      <div v-else class="flex h-28 items-center justify-center text-sm text-gray-400">
        {{ emptyText ?? '暂无可用脚本' }}
      </div>
    </div>
  </ElDialog>
</template>
