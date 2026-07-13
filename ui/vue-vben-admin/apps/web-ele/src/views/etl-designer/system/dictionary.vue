<script lang="ts" setup>
import type { Dictionary } from '#/api/basic';

import { onMounted, reactive, ref } from 'vue';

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
  ElPagination,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import {
  deleteDictionaryApi,
  fetchDictionaryApi,
  pageDictionariesApi,
  saveDictionaryApi,
} from '#/api/basic';

const loading = ref(false);
const dialogVisible = ref(false);
const rows = ref<Dictionary[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });

const form = reactive<Dictionary>({
  code: '',
  description: '',
  dictionaryItemList: [],
  id: undefined,
  name: '',
});

function resetForm() {
  Object.assign(form, {
    code: '',
    description: '',
    dictionaryItemList: [],
    id: undefined,
    name: '',
  });
}

async function loadRows() {
  loading.value = true;
  try {
    const result = await pageDictionariesApi({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      payload: query.payload,
    });
    rows.value = result.items;
    total.value = result.total;
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  query.pageNo = 1;
  loadRows();
}

function resetQuery() {
  query.pageNo = 1;
  query.payload = '';
  loadRows();
}

function openCreate() {
  resetForm();
  dialogVisible.value = true;
}

async function openEdit(row: Dictionary) {
  const detail = await fetchDictionaryApi(row.id!);
  Object.assign(form, {
    ...detail,
    dictionaryItemList: detail.dictionaryItemList || [],
  });
  dialogVisible.value = true;
}

function addItem(count = 1) {
  for (let index = 0; index < count; index += 1) {
    form.dictionaryItemList.push({
      description: '',
      name: '',
      value: '',
    });
  }
}

function removeItem(index: number) {
  form.dictionaryItemList.splice(index, 1);
}

async function save() {
  await saveDictionaryApi(form);
  ElMessage.success('保存成功');
  dialogVisible.value = false;
  await loadRows();
}

async function remove(row: Dictionary) {
  await ElMessageBox.confirm('确认删除该字典？', '删除确认', {
    type: 'warning',
  });
  await deleteDictionaryApi(row.id!);
  ElMessage.success('删除成功');
  await loadRows();
}

onMounted(loadRows);
</script>

<template>
  <Page title="字典管理">
    <div
      class="bg-card border-border mb-4 flex flex-col gap-3 rounded-lg border p-4 shadow-sm lg:flex-row lg:items-end lg:justify-between"
    >
      <ElForm
        class="flex flex-1 flex-wrap gap-x-4 gap-y-2"
        inline
        @submit.prevent
      >
        <ElFormItem class="!mb-0" label="字典关键词">
          <ElInput
            v-model="query.payload"
            clearable
            class="w-full sm:!w-80"
            placeholder="请输入编码、名称或描述"
            @clear="handleSearch"
            @keyup.enter="handleSearch"
          >
            <template #prefix>
              <IconifyIcon icon="lucide:search" />
            </template>
          </ElInput>
        </ElFormItem>
      </ElForm>
      <div class="flex flex-wrap gap-2">
        <ElButton type="primary" @click="handleSearch">
          <IconifyIcon class="mr-1" icon="lucide:search" />
          查询
        </ElButton>
        <ElButton @click="resetQuery">
          <IconifyIcon class="mr-1" icon="lucide:rotate-ccw" />
          重置
        </ElButton>
        <ElButton type="primary" @click="openCreate">
          <IconifyIcon class="mr-1" icon="lucide:plus" />
          新建
        </ElButton>
      </div>
    </div>

    <ElTable v-loading="loading" :data="rows" border stripe>
      <ElTableColumn label="编码" min-width="160" prop="code" />
      <ElTableColumn label="名称" min-width="160" prop="name" />
      <ElTableColumn label="描述" min-width="260" prop="description" />
      <ElTableColumn fixed="right" label="操作" width="150">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          <ElButton link type="danger" @click="remove(row)">删除</ElButton>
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

    <ElDialog v-model="dialogVisible" title="字典信息" width="900px">
      <ElForm :model="form" label-width="90px">
        <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
          <ElFormItem label="编码" required>
            <ElInput v-model="form.code" />
          </ElFormItem>
          <ElFormItem label="名称" required>
            <ElInput v-model="form.name" />
          </ElFormItem>
          <ElFormItem class="md:col-span-2" label="描述">
            <ElInput v-model="form.description" :rows="3" type="textarea" />
          </ElFormItem>
        </div>
      </ElForm>

      <div class="mb-3 flex justify-between">
        <span class="text-base font-medium">字典项</span>
        <div class="flex gap-2">
          <ElButton @click="addItem(10)">追加 10 行</ElButton>
          <ElButton type="primary" @click="addItem(1)">
            <IconifyIcon class="mr-1" icon="lucide:plus" />
            添加
          </ElButton>
        </div>
      </div>
      <ElTable :data="form.dictionaryItemList" border>
        <ElTableColumn label="名称" min-width="180">
          <template #default="{ row }">
            <ElInput v-model="row.name" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="值" min-width="180">
          <template #default="{ row }">
            <ElInput v-model="row.value" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="描述" min-width="240">
          <template #default="{ row }">
            <ElInput v-model="row.description" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="90">
          <template #default="{ $index }">
            <ElButton link type="danger" @click="removeItem($index)">
              删除
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <template #footer>
        <ElButton @click="dialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="save">保存</ElButton>
      </template>
    </ElDialog>
  </Page>
</template>
