<script lang="ts" setup>
import type { SysConfigItem } from '#/api/config';

import { onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElRadioButton,
  ElRadioGroup,
  ElTable,
  ElTableColumn,
  ElTag,
  ElTooltip,
} from 'element-plus';

import {
  deleteSysConfigApi,
  evictSysConfigCacheApi,
  listSysConfigsApi,
  saveSysConfigApi,
} from '#/api/config';

const loading = ref(false);
const rows = ref<SysConfigItem[]>([]);
const dialogVisible = ref(false);
const isEdit = ref(false);

const form = ref<SysConfigItem>({
  configKey: '',
  configValue: '',
  name: '',
  description: '',
  status: '1',
});

async function loadRows() {
  loading.value = true;
  try {
    rows.value = await listSysConfigsApi();
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  form.value = {
    configKey: '',
    configValue: '',
    name: '',
    description: '',
    status: '1',
  };
  isEdit.value = false;
  dialogVisible.value = true;
}

function openEdit(row: SysConfigItem) {
  form.value = { ...row };
  isEdit.value = true;
  dialogVisible.value = true;
}

async function save() {
  await saveSysConfigApi(form.value);
  ElMessage.success('保存成功');
  dialogVisible.value = false;
  await loadRows();
}

async function remove(row: SysConfigItem) {
  await ElMessageBox.confirm(
    `确认删除配置「${row.name}」(${row.configKey})？`,
    '删除确认',
    { type: 'warning' },
  );
  await deleteSysConfigApi(row.id!);
  ElMessage.success('删除成功');
  await loadRows();
}

async function evictCache() {
  await evictSysConfigCacheApi();
  ElMessage.success('缓存已清除');
}

/** 判断是否是敏感字段（密码框显示） */
function isSensitive(key: string) {
  return (
    key.includes('api-key') ||
    key.includes('secret') ||
    key.includes('password')
  );
}

onMounted(loadRows);
</script>

<template>
  <Page title="配置中心">
    <!-- 顶部工具栏 -->
    <div
      class="bg-card border-border mb-4 flex flex-col gap-3 rounded-lg border p-4 shadow-sm lg:flex-row lg:items-center lg:justify-between"
    >
      <span class="text-muted-foreground text-sm">
        管理系统级配置。修改后实时生效，也可手动刷新缓存。
      </span>
      <div class="flex items-center gap-2">
        <ElTooltip content="刷新配置缓存" placement="top">
          <ElButton @click="evictCache">
            <IconifyIcon class="mr-1" icon="lucide:refresh-cw" />
            刷新缓存
          </ElButton>
        </ElTooltip>
        <ElButton type="primary" @click="openCreate">
          <IconifyIcon class="mr-1" icon="lucide:plus" />
          新建配置
        </ElButton>
      </div>
    </div>

    <!-- 配置表格 -->
    <ElTable v-loading="loading" :data="rows" border stripe>
      <ElTableColumn label="名称" min-width="160">
        <template #default="{ row }">
          <div class="flex flex-col">
            <span class="font-medium text-[var(--el-text-color-primary)]">
              {{ row.name }}
            </span>
            <span class="mt-0.5 text-xs text-[var(--el-text-color-secondary)]">
              {{ row.configKey }}
            </span>
          </div>
        </template>
      </ElTableColumn>
      <ElTableColumn label="配置值" min-width="220">
        <template #default="{ row }">
          <span
            v-if="isSensitive(row.configKey) && row.configValue"
            class="text-muted-foreground tracking-wider"
          >
            {{ '•'.repeat(Math.min(row.configValue.length, 20)) }}
          </span>
          <span v-else-if="row.configValue">
            {{ row.configValue }}
          </span>
          <span v-else class="text-xs text-[var(--el-text-color-placeholder)]">
            未配置
          </span>
        </template>
      </ElTableColumn>
      <ElTableColumn label="说明" min-width="200" prop="description">
        <template #default="{ row }">
          <span class="text-[var(--el-text-color-secondary)]">
            {{ row.description || '—' }}
          </span>
        </template>
      </ElTableColumn>
      <ElTableColumn align="center" label="状态" width="90">
        <template #default="{ row }">
          <ElTag
            :type="row.status === '1' ? 'success' : 'info'"
            effect="light"
            round
            size="small"
          >
            {{ row.status === '1' ? '启用' : '禁用' }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn label="修改时间" min-width="170" prop="modifyTime">
        <template #default="{ row }">
          <span class="text-xs text-[var(--el-text-color-secondary)]">
            {{ row.modifyTime || '—' }}
          </span>
        </template>
      </ElTableColumn>
      <ElTableColumn fixed="right" label="操作" width="140">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          <ElButton link type="danger" @click="remove(row)">删除</ElButton>
        </template>
      </ElTableColumn>
    </ElTable>

    <!-- 编辑弹窗 -->
    <ElDialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑配置' : '新建配置'"
      destroy-on-close
      width="680px"
    >
      <ElForm :model="form" label-position="top">
        <div class="grid grid-cols-1 gap-x-5 md:grid-cols-2">
          <ElFormItem label="配置键" required>
            <ElInput
              v-model="form.configKey"
              :disabled="isEdit"
              placeholder="如 ai.model.api-key"
            />
          </ElFormItem>
          <ElFormItem label="名称" required>
            <ElInput v-model="form.name" placeholder="显示名称" />
          </ElFormItem>
          <ElFormItem class="md:col-span-2" label="配置值">
            <ElInput
              v-model="form.configValue"
              :rows="4"
              :show-password="isSensitive(form.configKey)"
              :type="isSensitive(form.configKey) ? 'password' : 'textarea'"
              placeholder="输入配置值"
            />
          </ElFormItem>
          <ElFormItem label="状态">
            <ElRadioGroup v-model="form.status">
              <ElRadioButton value="1">启用</ElRadioButton>
              <ElRadioButton value="0">禁用</ElRadioButton>
            </ElRadioGroup>
          </ElFormItem>
          <ElFormItem class="md:col-span-2" label="说明">
            <ElInput
              v-model="form.description"
              :rows="2"
              placeholder="描述该配置的用途"
              type="textarea"
            />
          </ElFormItem>
        </div>
      </ElForm>

      <template #footer>
        <div class="flex items-center justify-end gap-3">
          <ElButton @click="dialogVisible = false">取消</ElButton>
          <ElButton type="primary" @click="save">
            <IconifyIcon class="mr-1" icon="lucide:check" />
            保存
          </ElButton>
        </div>
      </template>
    </ElDialog>
  </Page>
</template>
