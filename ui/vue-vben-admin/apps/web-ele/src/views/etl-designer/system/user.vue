<script lang="ts" setup>
import type { Resource, User } from '#/api/basic';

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
  ElRadio,
  ElRadioGroup,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import {
  deleteUserApi,
  deleteUserGrantApi,
  fetchUserApi,
  fetchUserResourcesApi,
  pageUsersApi,
  saveUserApi,
} from '#/api/basic';

const loading = ref(false);
const dialogVisible = ref(false);
const resourceDialogVisible = ref(false);
const rows = ref<User[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });
const resources = ref<Resource[]>([]);
const selectedUserId = ref<number>();

const form = reactive<User>({
  email: '',
  gender: '',
  id: undefined as unknown as number,
  mobile: '',
  name: '',
  wechat: '',
});

function resetForm() {
  Object.assign(form, {
    email: '',
    gender: '',
    id: undefined,
    mobile: '',
    name: '',
    wechat: '',
  });
}

async function loadRows() {
  loading.value = true;
  try {
    const result = await pageUsersApi({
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

function openCreate() {
  resetForm();
  dialogVisible.value = true;
}

async function openEdit(row: User) {
  const detail = await fetchUserApi(row.id);
  Object.assign(form, {
    email: detail.email || '',
    gender: detail.gender || '',
    id: detail.id,
    mobile: detail.mobile || '',
    name: detail.name || '',
    wechat: detail.wechat || '',
  });
  dialogVisible.value = true;
}

async function save() {
  await saveUserApi({ ...form });
  ElMessage.success('保存成功');
  dialogVisible.value = false;
  await loadRows();
}

async function remove(row: User) {
  await ElMessageBox.confirm('确认删除该用户？', '删除确认', {
    type: 'warning',
  });
  await deleteUserApi(row.id);
  ElMessage.success('删除成功');
  await loadRows();
}

async function openResourceDialog(row: User) {
  selectedUserId.value = row.id;
  resourceDialogVisible.value = true;
  await loadResources(row.id);
}

async function loadResources(userId: number) {
  resources.value = await fetchUserResourcesApi(userId);
}

async function removeGrant(row: Resource) {
  await ElMessageBox.confirm('确认删除该授权？', '删除确认', {
    type: 'warning',
  });
  await deleteUserGrantApi(
    row.category!,
    row.level!,
    row.code!,
    selectedUserId.value!,
  );
  ElMessage.success('删除成功');
  await loadResources(selectedUserId.value!);
}

onMounted(async () => {
  await loadRows();
});
</script>

<template>
  <Page title="用户管理">
    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap gap-3">
        <ElInput
          v-model="query.payload"
          class="w-72"
          clearable
          placeholder="搜索用户"
          @clear="loadRows"
          @keyup.enter="loadRows"
        >
          <template #prefix>
            <IconifyIcon icon="lucide:search" />
          </template>
        </ElInput>
      </div>
      <div class="flex gap-2">
        <ElButton @click="loadRows">
          <IconifyIcon class="mr-1" icon="lucide:refresh-cw" />
          刷新
        </ElButton>
        <ElButton type="primary" @click="openCreate">
          <IconifyIcon class="mr-1" icon="lucide:plus" />
          新建
        </ElButton>
      </div>
    </div>

    <ElTable :data="rows" border stripe v-loading="loading">
      <ElTableColumn label="姓名" min-width="160" prop="name" />
      <ElTableColumn label="邮箱" min-width="200" prop="email" />
      <ElTableColumn label="性别" prop="gender" width="80">
        <template #default="{ row }">
          {{ row.gender === 'F' ? '女' : row.gender === 'M' ? '男' : '' }}
        </template>
      </ElTableColumn>
      <ElTableColumn label="手机号" min-width="140" prop="mobile" />
      <ElTableColumn label="微信" min-width="140" prop="wechat" />
      <ElTableColumn fixed="right" label="操作" width="240">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          <ElButton link type="warning" @click="openResourceDialog(row)">
            查看授权
          </ElButton>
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

    <!-- 新建/编辑用户对话框 -->
    <ElDialog v-model="dialogVisible" title="用户信息" width="480px">
      <ElTag class="mb-2" type="danger">初始密码123456</ElTag>
      <ElForm :model="form" label-width="80px">
        <ElFormItem label="姓名" required>
          <ElInput v-model="form.name" />
        </ElFormItem>
        <ElFormItem label="邮箱" required>
          <ElInput v-model="form.email" placeholder="邮箱即登录账号" />
        </ElFormItem>
        <ElFormItem label="性别">
          <ElRadioGroup v-model="form.gender">
            <ElRadio value="F">女</ElRadio>
            <ElRadio value="M">男</ElRadio>
          </ElRadioGroup>
        </ElFormItem>
        <ElFormItem label="手机号">
          <ElInput v-model="form.mobile" />
        </ElFormItem>
        <ElFormItem label="微信">
          <ElInput v-model="form.wechat" />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="dialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="save">保存</ElButton>
      </template>
    </ElDialog>

    <!-- 查看授权资源对话框 -->
    <ElDialog
      v-model="resourceDialogVisible"
      class="resource-dialog"
      title="授权资源"
      width="600px"
    >
      <ElTable :data="resources" border stripe>
        <ElTableColumn label="编码" min-width="120" prop="code" />
        <ElTableColumn label="名称" min-width="140" prop="name" />
        <ElTableColumn label="分类" min-width="120" prop="category" />
        <ElTableColumn label="操作" width="100">
          <template #default="{ row }">
            <ElButton link type="danger" @click="removeGrant(row)">
              删除
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElDialog>
  </Page>
</template>

<style scoped>
:deep(.resource-dialog) {
  display: flex;
  flex-direction: column;
  height: 60vh;
}

:deep(.resource-dialog .el-dialog__body) {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}
</style>
