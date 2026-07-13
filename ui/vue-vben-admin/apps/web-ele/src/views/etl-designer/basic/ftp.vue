<script lang="ts" setup>
import type { DictionaryItem, Ftp, Project } from '#/api/basic';

import { onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElCheckbox,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
} from 'element-plus';

import {
  deleteFtpApi,
  fetchDictionaryItemsApi,
  fetchFtpApi,
  pageFtpsApi,
  saveFtpApi,
  searchProjectsApi,
  testFtpApi,
} from '#/api/basic';

const route = useRoute();
const router = useRouter();
const loading = ref(false);
const testing = ref(false);
const dialogVisible = ref(false);
const activeTab = ref('basic');
const projects = ref<Project[]>([]);
const categories = ref<string[]>([]);
const proxyCategories = ref<string[]>([]);
const selectedProjectId = ref<number | string>();
const rows = ref<Ftp[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });

const form = reactive<Ftp>({
  category: '',
  host: '',
  id: undefined,
  name: '',
  password: '',
  port: undefined,
  privateKey: '',
  privateKeyPassword: '',
  projectId: undefined,
  proxyCategory: '',
  proxyHost: '',
  proxyPassword: '',
  proxyPort: undefined,
  proxyUsername: '',
  usePrivateKey: false,
  username: '',
});

function resetForm() {
  Object.assign(form, {
    category: '',
    host: '',
    id: undefined,
    name: '',
    password: '',
    port: undefined,
    privateKey: '',
    privateKeyPassword: '',
    projectId: selectedProjectId.value,
    proxyCategory: '',
    proxyHost: '',
    proxyPassword: '',
    proxyPort: undefined,
    proxyUsername: '',
    usePrivateKey: false,
    username: '',
  });
  activeTab.value = 'basic';
}

async function loadProjects() {
  projects.value = await searchProjectsApi('');
  const routeProjectId = route.query.projectId as string | undefined;
  if (routeProjectId) {
    selectedProjectId.value = Number(routeProjectId);
  } else if (!selectedProjectId.value && projects.value.length > 0) {
    selectedProjectId.value = projects.value[0]?.id;
  }
  if (selectedProjectId.value) {
    await loadRows();
  }
}

async function loadDictionaries() {
  const [ftpItems, proxyItems]: [DictionaryItem[], DictionaryItem[]] =
    await Promise.all([
      fetchDictionaryItemsApi('FTP'),
      fetchDictionaryItemsApi('FTP-PROXY'),
    ]);
  categories.value = ftpItems.map((item) => item.value || '').filter(Boolean);
  proxyCategories.value = proxyItems
    .map((item) => item.value || '')
    .filter(Boolean);
}

async function loadRows() {
  if (!selectedProjectId.value) {
    rows.value = [];
    total.value = 0;
    return;
  }
  loading.value = true;
  try {
    const result = await pageFtpsApi({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      payload: query.payload,
      projectId: selectedProjectId.value,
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
  selectedProjectId.value = projects.value[0]?.id;
  loadRows();
}

function openCreate() {
  resetForm();
  dialogVisible.value = true;
}

async function openEdit(row: Ftp) {
  const detail = await fetchFtpApi(row.id!);
  Object.assign(form, detail);
  activeTab.value = 'basic';
  dialogVisible.value = true;
}

async function save() {
  await saveFtpApi({
    ...form,
    projectId: selectedProjectId.value,
  });
  ElMessage.success('保存成功');
  dialogVisible.value = false;
  await loadRows();
}

async function test() {
  testing.value = true;
  try {
    await testFtpApi({
      category: form.category,
      host: form.host,
      password: form.password,
      port: form.port,
      privateKey: form.privateKey,
      privateKeyPassword: form.privateKeyPassword,
      projectId: selectedProjectId.value,
      proxyCategory: form.proxyCategory,
      proxyHost: form.proxyHost,
      proxyPassword: form.proxyPassword,
      proxyPort: form.proxyPort,
      proxyUsername: form.proxyUsername,
      usePrivateKey: form.usePrivateKey,
      username: form.username,
    });
    ElMessage.success('连接测试成功');
  } finally {
    testing.value = false;
  }
}

async function remove(row?: Ftp) {
  const targetId = row?.id || form.id;
  if (!targetId) return;
  await ElMessageBox.confirm('确认删除该 FTP 配置？', '删除确认', {
    type: 'warning',
  });
  await deleteFtpApi(targetId);
  ElMessage.success('删除成功');
  dialogVisible.value = false;
  await loadRows();
}

function goProject() {
  router.push('/basic-project');
}

onMounted(async () => {
  await Promise.all([loadDictionaries(), loadProjects()]);
});
</script>

<template>
  <Page title="FTP 管理">
    <div
      class="bg-card border-border mb-4 flex flex-col gap-3 rounded-lg border p-4 shadow-sm xl:flex-row xl:items-end xl:justify-between"
    >
      <ElForm
        class="flex flex-1 flex-wrap gap-x-4 gap-y-2"
        inline
        @submit.prevent
      >
        <ElFormItem class="!mb-0" label="所属项目">
          <ElSelect
            v-model="selectedProjectId"
            class="w-full sm:!w-64"
            clearable
            filterable
            placeholder="请选择项目"
            @change="handleSearch"
          >
            <ElOption
              v-for="item in projects"
              :key="item.id"
              :label="item.name"
              :value="item.id!"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem class="!mb-0" label="FTP 关键词">
          <ElInput
            v-model="query.payload"
            clearable
            class="w-full sm:!w-80"
            placeholder="请输入名称、主机或用户名"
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
        <ElButton
          :disabled="!selectedProjectId"
          type="primary"
          @click="openCreate"
        >
          <IconifyIcon class="mr-1" icon="lucide:plus" />
          新建
        </ElButton>
      </div>
    </div>

    <div
      v-if="projects.length === 0"
      class="mb-4 flex items-center gap-2 rounded border border-dashed p-4"
    >
      <span>暂无可用项目。</span>
      <ElButton link type="primary" @click="goProject">去创建项目</ElButton>
    </div>

    <ElTable v-loading="loading" :data="rows" border stripe>
      <ElTableColumn label="名称" min-width="160" prop="name" />
      <ElTableColumn label="类型" min-width="120" prop="category" />
      <ElTableColumn label="主机" min-width="180" prop="host" />
      <ElTableColumn label="端口" prop="port" width="100" />
      <ElTableColumn label="用户名" min-width="150" prop="username" />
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

    <ElDialog v-model="dialogVisible" title="FTP 信息" width="820px">
      <ElTabs v-model="activeTab">
        <ElTabPane label="基础配置" name="basic">
          <ElForm :model="form" label-width="110px">
            <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
              <ElFormItem label="名称" required>
                <ElInput v-model="form.name" />
              </ElFormItem>
              <ElFormItem label="类型">
                <ElSelect v-model="form.category" class="w-full" filterable>
                  <ElOption
                    v-for="item in categories"
                    :key="item"
                    :label="item"
                    :value="item"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="主机">
                <ElInput v-model="form.host" />
              </ElFormItem>
              <ElFormItem label="端口">
                <ElInput v-model.number="form.port" type="number" />
              </ElFormItem>
              <ElFormItem label="用户名">
                <ElInput v-model="form.username" />
              </ElFormItem>
              <ElFormItem label="密码">
                <ElInput v-model="form.password" show-password />
              </ElFormItem>
              <ElFormItem v-if="form.category === 'SFTP'" label="私钥登录">
                <ElCheckbox v-model="form.usePrivateKey">启用</ElCheckbox>
              </ElFormItem>
              <ElFormItem
                v-if="form.category === 'SFTP'"
                class="md:col-span-2"
                label="私钥"
              >
                <ElInput v-model="form.privateKey" :rows="5" type="textarea" />
              </ElFormItem>
              <ElFormItem v-if="form.category === 'SFTP'" label="私钥密码">
                <ElInput v-model="form.privateKeyPassword" show-password />
              </ElFormItem>
            </div>
          </ElForm>
        </ElTabPane>
        <ElTabPane label="代理配置" name="proxy">
          <ElForm :model="form" label-width="110px">
            <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
              <ElFormItem label="代理类型">
                <ElSelect v-model="form.proxyCategory" class="w-full" clearable>
                  <ElOption
                    v-for="item in proxyCategories"
                    :key="item"
                    :label="item"
                    :value="item"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="代理主机">
                <ElInput v-model="form.proxyHost" />
              </ElFormItem>
              <ElFormItem label="代理端口">
                <ElInput v-model.number="form.proxyPort" type="number" />
              </ElFormItem>
              <ElFormItem label="代理用户">
                <ElInput v-model="form.proxyUsername" />
              </ElFormItem>
              <ElFormItem label="代理密码">
                <ElInput v-model="form.proxyPassword" show-password />
              </ElFormItem>
            </div>
          </ElForm>
        </ElTabPane>
      </ElTabs>
      <template #footer>
        <ElButton :loading="testing" type="warning" @click="test">
          <IconifyIcon class="mr-1" icon="lucide:plug-zap" />
          测试
        </ElButton>
        <ElButton type="primary" @click="save">保存</ElButton>
        <ElButton v-if="form.id" type="danger" @click="remove()">删除</ElButton>
      </template>
    </ElDialog>
  </Page>
</template>
