<script lang="ts" setup>
import type { Datasource, DictionaryItem, Project } from '#/api/basic';

import type { FormInstance } from 'element-plus';

import { computed, onMounted, reactive, ref } from 'vue';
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
  ElSwitch,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
} from 'element-plus';

import {
  deleteDatasourceApi,
  extractDatasourceMetadataApi,
  fetchDatasourceApi,
  fetchDictionaryItemsApi,
  pageDatasourcesApi,
  saveDatasourceApi,
  searchProjectsApi,
  testDatasourceApi,
} from '#/api/basic';

interface ParameterItem {
  name: string;
  value: string;
}

const route = useRoute();
const router = useRouter();
const loading = ref(false);
const testing = ref(false);
const metadataExtractingId = ref<number | undefined>();
const dialogVisible = ref(false);
const activeTab = ref('basic');
const projects = ref<Project[]>([]);
const categories = ref<string[]>([]);
const selectedProjectId = ref<number | string>();
const rows = ref<Datasource[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });

const form = reactive<Datasource & { parameterList: ParameterItem[] }>({
  category: '',
  dataSpace: '',
  driver: '',
  generic: false,
  host: '',
  id: undefined,
  indexSpace: '',
  name: '',
  parameter: '',
  parameterList: [],
  password: '',
  poolInitial: '',
  poolInitialSize: '',
  poolMaxActive: '',
  poolMaxIdle: '',
  poolMaxSize: '',
  poolMaxWait: '',
  poolMinIdle: '',
  port: '',
  projectId: undefined,
  schemaName: '',
  url: '',
  useCursor: false,
  usePool: false,
  username: '',
});

const formRef = ref<FormInstance>();

const formRules = {
  name: [{ required: true, message: '请输入数据源名称', trigger: 'blur' }],
};

const normalizedCategory = computed(() => (form.category || '').toLowerCase());
const isOracle = computed(
  () => normalizedCategory.value === 'oracle' && !form.generic,
);
const isMysql = computed(
  () =>
    ['mariadb', 'mysql'].includes(normalizedCategory.value) && !form.generic,
);

function resetForm() {
  Object.assign(form, {
    category: '',
    dataSpace: '',
    driver: '',
    generic: false,
    host: '',
    id: undefined,
    indexSpace: '',
    name: '',
    parameter: '',
    parameterList: Array.from({ length: 5 }, () => ({ name: '', value: '' })),
    password: '',
    poolInitial: '',
    poolInitialSize: '',
    poolMaxActive: '',
    poolMaxIdle: '',
    poolMaxSize: '',
    poolMaxWait: '',
    poolMinIdle: '',
    port: '',
    projectId: selectedProjectId.value,
    schemaName: '',
    url: '',
    useCursor: false,
    usePool: false,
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

async function loadCategories() {
  const items: DictionaryItem[] = await fetchDictionaryItemsApi('DATASOURCE');
  categories.value = items.map((item) => item.value || '').filter(Boolean);
}

async function loadRows() {
  if (!selectedProjectId.value) {
    rows.value = [];
    total.value = 0;
    return;
  }
  loading.value = true;
  try {
    const result = await pageDatasourcesApi({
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

async function openEdit(row: Datasource) {
  const detail = await fetchDatasourceApi(row.id!);
  let parameterList: ParameterItem[] = [];
  try {
    parameterList = detail.parameter ? JSON.parse(detail.parameter) : [];
  } catch {
    parameterList = [];
  }
  Object.assign(form, {
    ...detail,
    parameterList,
  });
  activeTab.value = 'basic';
  dialogVisible.value = true;
}

function addParameter() {
  form.parameterList.push({ name: '', value: '' });
}

function removeParameter(index: number) {
  form.parameterList.splice(index, 1);
}

function serializedParameters() {
  return JSON.stringify(
    form.parameterList.filter((item) => item.name?.trim()),
  );
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false);
  if (!valid) return;
  await saveDatasourceApi({
    ...form,
    parameter: serializedParameters(),
    projectId: selectedProjectId.value,
  });
  ElMessage.success('保存成功');
  dialogVisible.value = false;
  await loadRows();
}

async function test() {
  testing.value = true;
  try {
    await testDatasourceApi({
      category: form.category,
      driver: form.driver,
      generic: form.generic || false,
      host: form.host,
      id: form.id,
      name: form.name,
      parameter: serializedParameters(),
      password: form.password,
      port: form.port,
      schemaName: form.schemaName,
      url: form.url,
      username: form.username,
    });
    ElMessage.success('连接测试成功');
  } finally {
    testing.value = false;
  }
}

async function remove(row?: Datasource) {
  const targetId = row?.id || form.id;
  if (!targetId) return;
  await ElMessageBox.confirm('确认删除该数据源？', '删除确认', {
    type: 'warning',
  });
  await deleteDatasourceApi(targetId);
  ElMessage.success('删除成功');
  dialogVisible.value = false;
  await loadRows();
}

async function handleExtractMetadata(row: Datasource) {
  if (!row.id) return;
  await ElMessageBox.confirm('确认提取该数据源的元数据？提取过程可能需要几秒到几分钟。', '提取元数据', {
    type: 'info',
  });
  metadataExtractingId.value = row.id;
  try {
    const result = await extractDatasourceMetadataApi(row.id);
    if (result.accepted) {
      ElMessage.info('元数据提取任务已提交后台执行，请稍后查看右上角通知');
    } else {
      ElMessage.info('该数据源已有元数据提取任务正在后台执行，完成后会在右上角通知您');
    }
  } finally {
    metadataExtractingId.value = undefined;
  }
}

function goProject() {
  router.push('/basic-project');
}

onMounted(async () => {
  await Promise.all([loadCategories(), loadProjects()]);
});
</script>

<template>
  <Page title="数据源管理">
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
        <ElFormItem class="!mb-0" label="数据源关键词">
          <ElInput
            v-model="query.payload"
            clearable
            class="w-full sm:!w-80"
            placeholder="请输入名称、主机或 Schema"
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
      <ElTableColumn label="通用连接" prop="generic" width="100">
        <template #default="{ row }">{{ row.generic ? '是' : '否' }}</template>
      </ElTableColumn>
      <ElTableColumn label="主机" min-width="160" prop="host" />
      <ElTableColumn label="端口" prop="port" width="90" />
      <ElTableColumn label="库/Schema" min-width="150" prop="schemaName" />
      <ElTableColumn
        label="URL"
        min-width="240"
        prop="url"
        show-overflow-tooltip
      />
      <ElTableColumn fixed="right" label="操作" width="230">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          <ElButton
            :loading="metadataExtractingId === row.id"
            link
            type="success"
            @click="handleExtractMetadata(row)"
          >
            提取元数据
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

    <ElDialog v-model="dialogVisible" title="数据源信息" width="860px">
      <ElTabs v-model="activeTab">
        <ElTabPane label="基础配置" name="basic">
          <ElForm ref="formRef" :model="form" :rules="formRules" label-width="110px">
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
              <ElFormItem label="通用连接">
                <ElSwitch v-model="form.generic" />
              </ElFormItem>
              <ElFormItem v-if="!form.generic" label="主机">
                <ElInput v-model="form.host" />
              </ElFormItem>
              <ElFormItem v-if="!form.generic" label="端口">
                <ElInput v-model="form.port" />
              </ElFormItem>
              <ElFormItem v-if="!form.generic" label="库/Schema">
                <ElInput v-model="form.schemaName" />
              </ElFormItem>
              <ElFormItem v-if="isOracle" label="表空间">
                <ElInput v-model="form.dataSpace" />
              </ElFormItem>
              <ElFormItem v-if="isOracle" label="索引空间">
                <ElInput v-model="form.indexSpace" />
              </ElFormItem>
              <ElFormItem v-if="form.generic" label="URL">
                <ElInput v-model="form.url" />
              </ElFormItem>
              <ElFormItem v-if="form.generic" label="驱动">
                <ElInput v-model="form.driver" />
              </ElFormItem>
              <ElFormItem label="用户名">
                <ElInput v-model="form.username" />
              </ElFormItem>
              <ElFormItem label="密码">
                <ElInput v-model="form.password" show-password />
              </ElFormItem>
              <ElFormItem v-if="isMysql" label="流式游标">
                <ElCheckbox v-model="form.useCursor">启用</ElCheckbox>
              </ElFormItem>
            </div>
          </ElForm>
        </ElTabPane>
        <ElTabPane label="连接参数" name="option">
          <div class="mb-3 flex flex-wrap justify-end gap-2">
            <ElButton type="primary" @click="addParameter">
              <IconifyIcon class="mr-1" icon="lucide:plus" />
              添加参数
            </ElButton>
          </div>
          <ElTable :data="form.parameterList" border>
            <ElTableColumn label="参数名">
              <template #default="{ row }">
                <ElInput v-model="row.name" />
              </template>
            </ElTableColumn>
            <ElTableColumn label="参数值">
              <template #default="{ row }">
                <ElInput v-model="row.value" />
              </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="90">
              <template #default="{ $index }">
                <ElButton link type="danger" @click="removeParameter($index)">
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </ElTabPane>
        <ElTabPane label="连接池" name="pool">
          <ElForm :model="form" label-width="130px">
            <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
              <ElFormItem label="启用连接池">
                <ElSwitch v-model="form.usePool" />
              </ElFormItem>
              <ElFormItem label="初始化大小">
                <ElInput v-model="form.poolInitialSize" />
              </ElFormItem>
              <ElFormItem label="最大大小">
                <ElInput v-model="form.poolMaxSize" />
              </ElFormItem>
              <ElFormItem label="Initial">
                <ElInput v-model="form.poolInitial" />
              </ElFormItem>
              <ElFormItem label="Max Active">
                <ElInput v-model="form.poolMaxActive" />
              </ElFormItem>
              <ElFormItem label="Max Idle">
                <ElInput v-model="form.poolMaxIdle" />
              </ElFormItem>
              <ElFormItem label="Min Idle">
                <ElInput v-model="form.poolMinIdle" />
              </ElFormItem>
              <ElFormItem label="Max Wait">
                <ElInput v-model="form.poolMaxWait" />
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
