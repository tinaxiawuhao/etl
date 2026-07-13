<script lang="ts" setup>
import type { PromptTemplate } from '#/api/ai';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElMessageBox,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import {
  activatePromptTemplateApi,
  deletePromptTemplateApi,
  evictPromptCacheApi,
  listPromptTemplatesApi,
  savePromptTemplateApi,
} from '#/api/ai';

const loading = ref(false);
const dialogVisible = ref(false);
const rows = ref<PromptTemplate[]>([]);
const isEdit = ref(false);

const form = reactive<PromptTemplate>({
  code: '',
  name: '',
  content: '',
  sortOrder: 0,
  status: '1',
  changeNote: '',
});

function resetForm() {
  Object.assign(form, {
    id: undefined,
    code: '',
    name: '',
    content: '',
    sortOrder: 0,
    status: '1',
    changeNote: '',
    version: undefined,
  });
}

async function loadRows() {
  loading.value = true;
  try {
    rows.value = await listPromptTemplatesApi();
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  resetForm();
  isEdit.value = false;
  dialogVisible.value = true;
}

function openEdit(row: PromptTemplate) {
  Object.assign(form, { ...row });
  isEdit.value = true;
  dialogVisible.value = true;
}

async function save() {
  await savePromptTemplateApi(form);
  ElMessage.success('保存成功');
  dialogVisible.value = false;
  await loadRows();
}

async function remove(row: PromptTemplate) {
  await ElMessageBox.confirm(
    `确认删除模板「${row.name}」(v${row.version})？`,
    '删除确认',
    { type: 'warning' },
  );
  await deletePromptTemplateApi(row.id!);
  ElMessage.success('删除成功');
  await loadRows();
}

async function activate(row: PromptTemplate) {
  await ElMessageBox.confirm(
    `确认激活「${row.name}」v${row.version}？同编码的其他版本将被置为历史。`,
    '激活确认',
    { type: 'warning' },
  );
  await activatePromptTemplateApi(row.id!);
  ElMessage.success('激活成功');
  await loadRows();
}

async function evictCache() {
  await evictPromptCacheApi();
  ElMessage.success('缓存已清除');
}

onMounted(loadRows);
</script>

<template>
  <Page title="提示词管理">
    <div
      class="bg-card border-border mb-4 flex flex-col gap-3 rounded-lg border p-4 shadow-sm lg:flex-row lg:items-end lg:justify-between"
    >
      <div class="flex-1">
        <span class="text-muted-foreground text-sm">
          管理 AI 系统提示词的静态部分。修改后需清除缓存或等待自动过期（5 分钟）生效。
        </span>
      </div>
      <div class="flex flex-wrap gap-2">
        <ElButton @click="evictCache">
          <IconifyIcon class="mr-1" icon="lucide:refresh-cw" />
          刷新缓存
        </ElButton>
        <ElButton type="primary" @click="openCreate">
          <IconifyIcon class="mr-1" icon="lucide:plus" />
          新建模板
        </ElButton>
      </div>
    </div>

    <ElTable v-loading="loading" :data="rows" border stripe>
      <ElTableColumn label="编码" min-width="150" prop="code" />
      <ElTableColumn label="名称" min-width="140" prop="name" />
      <ElTableColumn align="center" label="版本" width="80" prop="version" />
      <ElTableColumn align="center" label="排序" width="80" prop="sortOrder" />
      <ElTableColumn align="center" label="状态" width="90">
        <template #default="{ row }">
          <ElTag :type="row.status === '1' ? 'success' : 'info'" size="small">
            {{ row.status === '1' ? '生效' : '历史' }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn label="变更说明" min-width="200" prop="changeNote" />
      <ElTableColumn label="修改时间" min-width="170" prop="modifyTime" />
      <ElTableColumn fixed="right" label="操作" width="220">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          <ElButton
            v-if="row.status !== '1'"
            link
            type="success"
            @click="activate(row)"
          >
            激活
          </ElButton>
          <ElButton link type="danger" @click="remove(row)">删除</ElButton>
        </template>
      </ElTableColumn>
    </ElTable>

    <ElDialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑模板' : '新建模板'"
      width="800px"
    >
      <ElForm :model="form" label-width="100px">
        <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
          <ElFormItem label="编码" required>
            <ElInput v-model="form.code" :disabled="isEdit" />
          </ElFormItem>
          <ElFormItem label="名称" required>
            <ElInput v-model="form.name" />
          </ElFormItem>
          <ElFormItem v-if="isEdit" label="版本">
            <ElInput :model-value="`v${form.version}`" disabled />
          </ElFormItem>
          <ElFormItem label="排序权重">
            <ElInputNumber v-model="form.sortOrder" :min="0" :max="999" />
          </ElFormItem>
          <ElFormItem class="md:col-span-2" label="变更说明">
            <ElInput v-model="form.changeNote" />
          </ElFormItem>
          <ElFormItem class="md:col-span-2" label="模板内容" required>
            <ElInput
              v-model="form.content"
              :rows="18"
              type="textarea"
              placeholder="支持 Markdown 格式"
            />
          </ElFormItem>
        </div>
      </ElForm>

      <template #footer>
        <ElButton @click="dialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="save">保存</ElButton>
      </template>
    </ElDialog>
  </Page>
</template>
