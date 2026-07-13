<script lang="ts" setup>
import type { Privilege, User } from '#/api/basic';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElDialog,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import {
  deletePrivilegeGrantApi,
  fetchGrantUsersApi,
  grantPrivilegesApi,
  pagePrivilegesApi,
  pageUsersApi,
} from '#/api/basic';

const loading = ref(false);
const grantDialogVisible = ref(false);
const rows = ref<Privilege[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });

// 多选相关
const selectedRows = ref<Privilege[]>([]);

// 授权对话框相关
const grantRows = ref<Privilege[]>([]);
const grantedUsers = ref<(User & { temp?: boolean })[]>([]);
const userSearchKey = ref('');
const userOptions = ref<User[]>([]);
const userSearchLoading = ref(false);

function handleSelectionChange(selection: Privilege[]) {
  selectedRows.value = selection;
}

async function loadRows() {
  loading.value = true;
  try {
    const result = await pagePrivilegesApi({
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

/**
 * 打开授权对话框
 * @param singleRow 如果指定，则针对该单条权限加载已授权用户；否则为批量授权模式
 */
async function openGrantDialog(singleRow?: Privilege) {
  grantedUsers.value = [];
  grantRows.value = singleRow ? [singleRow] : [...selectedRows.value];
  userSearchKey.value = '';
  userOptions.value = [];

  if (singleRow) {
    // 单条权限模式：加载已授权用户
    const users = await fetchGrantUsersApi(singleRow.id);
    grantedUsers.value = users.map((u) => ({ ...u, temp: false }));
  } else {
    // 批量模式：不加载已有授权，selectedRows 保持当前多选
    grantedUsers.value = [];
  }
  grantDialogVisible.value = true;
}

async function searchUsers(val: string) {
  if (!val || val.length < 1) {
    userOptions.value = [];
    return;
  }
  userSearchLoading.value = true;
  try {
    const result = await pageUsersApi({
      pageNo: 1,
      pageSize: 1000,
      payload: val,
    });
    userOptions.value = result.items;
  } finally {
    userSearchLoading.value = false;
  }
}

function addUser(user: User) {
  if (!user) return;
  const exists = grantedUsers.value.some((u) => u.id === user.id);
  if (!exists) {
    grantedUsers.value.push({ ...user, temp: true });
  }
  userSearchKey.value = '';
}

async function removeUser(row: User & { temp?: boolean }, index: number) {
  if (row.temp) {
    // 临时添加的用户，直接移除
    grantedUsers.value.splice(index, 1);
  } else {
    // 已存在的授权，需要调用接口删除
    await ElMessageBox.confirm('确认删除该授权？', '删除确认', {
      type: 'warning',
    });
    // 仅对单选模式下的第一条权限执行删除
    const privilegeId = grantRows.value[0]!.id;
    await deletePrivilegeGrantApi(privilegeId, row.id);
    ElMessage.success('删除成功');
    // 重新加载
    const users = await fetchGrantUsersApi(privilegeId);
    grantedUsers.value = users.map((u) => ({ ...u, temp: false }));
  }
}

async function submitGrant() {
  if (grantRows.value.length === 0) return;
  const grants: Array<{ privilegeId: number; userId: number }> = [];
  for (const privilege of grantRows.value) {
    for (const user of grantedUsers.value) {
      grants.push({ privilegeId: privilege.id, userId: user.id });
    }
  }
  if (grants.length > 0) {
    await grantPrivilegesApi(grants);
    ElMessage.success('授权成功');
  }
  grantDialogVisible.value = false;
}

onMounted(async () => {
  await loadRows();
});
</script>

<template>
  <Page title="权限管理">
    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap gap-3">
        <ElInput
          v-model="query.payload"
          clearable
          class="w-72"
          placeholder="搜索权限"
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
        <ElButton
          v-if="selectedRows.length > 0"
          type="warning"
          @click="openGrantDialog()"
        >
          <IconifyIcon class="mr-1" icon="lucide:shield-check" />
          批量授权 ({{ selectedRows.length }})
        </ElButton>
      </div>
    </div>

    <ElTable
      v-loading="loading"
      :data="rows"
      border
      stripe
      @selection-change="handleSelectionChange"
    >
      <ElTableColumn type="selection" width="50" />
      <ElTableColumn label="名称" min-width="180" prop="name" />
      <ElTableColumn label="权限分类" min-width="150" prop="category" />
      <ElTableColumn
        label="描述"
        min-width="240"
        prop="description"
        show-overflow-tooltip
      />
      <ElTableColumn fixed="right" label="操作" width="120">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openGrantDialog(row)">
            授权
          </ElButton>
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

    <!-- 授权对话框 -->
    <ElDialog v-model="grantDialogVisible" title="权限授权" width="600px">
      <div class="mb-4">
        <div class="mb-2 text-sm font-medium">
          已选权限：
          <ElTag
            v-for="priv in grantRows"
            :key="priv.id"
            class="mr-1"
            size="small"
          >
            {{ priv.name }}
          </ElTag>
        </div>
      </div>

      <div class="mb-4">
        <ElSelect
          v-model="userSearchKey"
          :loading="userSearchLoading"
          :remote-method="searchUsers"
          clearable
          class="w-full"
          filterable
          placeholder="搜索并选择用户"
          remote
          @change="addUser"
        >
          <ElOption
            v-for="user in userOptions"
            :key="user.id"
            :label="`${user.name} (${user.email || ''})`"
            :value="user"
          />
        </ElSelect>
      </div>

      <ElTable :data="grantedUsers" border stripe>
        <ElTableColumn label="姓名" min-width="120" prop="name" />
        <ElTableColumn label="邮箱" min-width="160" prop="email" />
        <ElTableColumn label="状态" width="80">
          <template #default="{ row }">
            <ElTag v-if="row.temp" size="small" type="info">待授权</ElTag>
            <ElTag v-else size="small" type="success">已授权</ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="80">
          <template #default="{ row, $index }">
            <ElButton
              link
              type="danger"
              @click="removeUser(row, $index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <template #footer>
        <ElButton @click="grantDialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="submitGrant">授权</ElButton>
      </template>
    </ElDialog>
  </Page>
</template>
