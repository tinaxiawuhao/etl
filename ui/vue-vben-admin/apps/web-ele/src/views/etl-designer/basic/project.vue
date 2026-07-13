<script lang="ts" setup>
import type { Project, User } from '#/api/basic';

import { onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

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
  ElOption,
  ElRadioButton,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import {
  deleteProjectApi,
  deleteProjectMemberApi,
  fetchProjectApi,
  fetchProjectMembersApi,
  grantProjectMembersApi,
  pageUsersApi,
  quitProjectApi,
  saveProjectApi,
  searchProjectsApi,
  transferProjectApi,
} from '#/api/basic';

interface GrantUser extends User {
  rw: string;
}

const router = useRouter();
const loading = ref(false);
const projects = ref<Project[]>([]);
const keyword = ref('');
const editVisible = ref(false);
const memberVisible = ref(false);
const grantVisible = ref(false);
const currentProject = ref<Project>();
const members = ref<GrantUser[]>([]);
const userOptions = ref<User[]>([]);
const grantUsers = ref<GrantUser[]>([]);

const form = reactive<Project>({
  description: '',
  id: undefined,
  name: '',
});

async function loadProjects() {
  loading.value = true;
  try {
    projects.value = await searchProjectsApi(keyword.value);
  } finally {
    loading.value = false;
  }
}

function resetQuery() {
  keyword.value = '';
  loadProjects();
}

function resetForm() {
  Object.assign(form, {
    description: '',
    id: undefined,
    name: '',
  });
}

function openCreate() {
  resetForm();
  editVisible.value = true;
}

async function openEdit(row: Project) {
  const detail = await fetchProjectApi(row.id!);
  Object.assign(form, detail);
  editVisible.value = true;
}

async function saveProject() {
  const saved = await saveProjectApi(form);
  ElMessage.success('保存成功');
  editVisible.value = false;
  await loadProjects();
  if (!form.id && saved?.id) {
    await router.push(`/basic-datasource?projectId=${saved.id}`);
  }
}

async function removeProject(row: Project) {
  await ElMessageBox.confirm('确认删除该项目？', '删除确认', {
    type: 'warning',
  });
  await deleteProjectApi(row.id!);
  ElMessage.success('删除成功');
  await loadProjects();
}

async function quitProject(row: Project) {
  await ElMessageBox.confirm('确认退出该项目？', '退出确认', {
    type: 'warning',
  });
  await quitProjectApi(row.id!);
  ElMessage.success('已退出项目');
  await loadProjects();
}

async function loadMembers(projectId: number | string) {
  members.value = (await fetchProjectMembersApi(projectId)).map((item) => ({
    ...item,
    rw: item.rw || 'R',
  }));
}

async function openMembers(row: Project) {
  currentProject.value = row;
  await loadMembers(row.id!);
  memberVisible.value = true;
}

async function openGrant(row: Project) {
  currentProject.value = row;
  grantUsers.value = [];
  userOptions.value = [];
  grantVisible.value = true;
}

async function searchUsers(value: string) {
  if (!value) {
    userOptions.value = [];
    return;
  }
  const result = await pageUsersApi({
    pageNo: 1,
    pageSize: 10,
    payload: value,
  });
  userOptions.value = result.items;
}

function addGrantUser(userId: number) {
  const user = userOptions.value.find((item) => item.id === userId);
  if (!user || grantUsers.value.some((item) => item.id === userId)) {
    return;
  }
  grantUsers.value.push({ ...user, rw: 'R' });
}

async function submitGrant() {
  if (!currentProject.value?.id || grantUsers.value.length === 0) {
    return;
  }
  await grantProjectMembersApi([
    {
      resourceCategory: 'PROJECT',
      resourceCode: `${currentProject.value.id}`,
      resourceLevel: '2',
      userPrivileges: grantUsers.value.map((item) => ({
        rw: item.rw,
        userId: item.id,
      })),
    },
  ]);
  ElMessage.success('授权成功');
  grantVisible.value = false;
}

async function removeMember(row: GrantUser) {
  await ElMessageBox.confirm('确认移除该成员权限？', '移除确认', {
    type: 'warning',
  });
  await deleteProjectMemberApi(currentProject.value!.id!, row.id, row.rw);
  ElMessage.success('移除成功');
  await loadMembers(currentProject.value!.id!);
}

async function assignManager(row: GrantUser) {
  await ElMessageBox.confirm('确认将项目负责人移交给该成员？', '移交确认', {
    type: 'warning',
  });
  await transferProjectApi(currentProject.value!.id!, row.id);
  ElMessage.success('移交成功');
  memberVisible.value = false;
  await loadProjects();
}

onMounted(loadProjects);
</script>

<template>
  <Page title="项目管理">
    <div
      class="bg-card border-border mb-4 flex flex-col gap-3 rounded-lg border p-4 shadow-sm lg:flex-row lg:items-end lg:justify-between"
    >
      <ElForm
        class="flex flex-1 flex-wrap gap-x-4 gap-y-2"
        inline
        @submit.prevent
      >
        <ElFormItem class="!mb-0" label="项目名称">
          <ElInput
            v-model="keyword"
            class="w-full sm:!w-80"
            clearable
            placeholder="请输入项目名称"
            @clear="loadProjects"
            @keyup.enter="loadProjects"
          >
            <template #prefix>
              <IconifyIcon icon="lucide:search" />
            </template>
          </ElInput>
        </ElFormItem>
      </ElForm>
      <div class="flex flex-wrap gap-2">
        <ElButton type="primary" @click="loadProjects">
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

    <ElTable :data="projects" border stripe v-loading="loading">
      <ElTableColumn label="项目名称" min-width="180" prop="name" />
      <ElTableColumn label="负责人" min-width="140" prop="manager" />
      <ElTableColumn label="描述" min-width="260" prop="description" />
      <ElTableColumn fixed="right" label="操作" min-width="360">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          <ElButton link type="primary" @click="openMembers(row)">
            成员
          </ElButton>
          <ElButton link type="primary" @click="openGrant(row)">授权</ElButton>
          <ElButton link type="warning" @click="quitProject(row)">
            退出
          </ElButton>
          <ElButton link type="danger" @click="removeProject(row)">
            删除
          </ElButton>
        </template>
      </ElTableColumn>
    </ElTable>

    <ElDialog v-model="editVisible" title="项目信息" width="560px">
      <ElForm :model="form" label-width="90px">
        <ElFormItem label="项目名称" required>
          <ElInput v-model="form.name" maxlength="80" />
        </ElFormItem>
        <ElFormItem label="项目描述">
          <ElInput v-model="form.description" :rows="4" type="textarea" />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="editVisible = false">取消</ElButton>
        <ElButton type="primary" @click="saveProject">保存</ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="memberVisible"
      :title="`${currentProject?.name || ''} 成员`"
      width="760px"
    >
      <ElTable :data="members" border>
        <ElTableColumn label="姓名" min-width="140" prop="name" />
        <ElTableColumn label="邮箱" min-width="220" prop="email" />
        <ElTableColumn label="权限" prop="rw" width="100" />
        <ElTableColumn fixed="right" label="操作" width="180">
          <template #default="{ row }">
            <ElButton link type="primary" @click="assignManager(row)">
              设为负责人
            </ElButton>
            <ElButton link type="danger" @click="removeMember(row)">
              移除
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElDialog>

    <ElDialog
      v-model="grantVisible"
      :title="`${currentProject?.name || ''} 授权`"
      width="760px"
    >
      <ElSelect
        :remote-method="searchUsers"
        class="mb-4 w-full"
        clearable
        filterable
        placeholder="搜索用户并添加"
        remote
        @change="addGrantUser"
      >
        <ElOption
          v-for="item in userOptions"
          :key="item.id"
          :label="`${item.name || item.email} (${item.email || ''})`"
          :value="item.id"
        />
      </ElSelect>
      <ElTable :data="grantUsers" border>
        <ElTableColumn label="姓名" min-width="140" prop="name" />
        <ElTableColumn label="邮箱" min-width="220" prop="email" />
        <ElTableColumn label="权限" width="180">
          <template #default="{ row }">
            <ElRadioGroup v-model="row.rw" size="small">
              <ElRadioButton label="R">读</ElRadioButton>
              <ElRadioButton label="W">写</ElRadioButton>
            </ElRadioGroup>
          </template>
        </ElTableColumn>
      </ElTable>
      <template #footer>
        <ElButton @click="grantVisible = false">取消</ElButton>
        <ElButton type="primary" @click="submitGrant">保存授权</ElButton>
      </template>
    </ElDialog>
  </Page>
</template>
