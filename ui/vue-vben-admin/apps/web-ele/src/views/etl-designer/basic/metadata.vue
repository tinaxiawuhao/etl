<script lang="ts" setup>
import type {
  Datasource,
  FieldMetadata,
  Project,
  TableMetadata,
} from '#/api/basic';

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
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import {
  listFieldMetadataApi,
  pageDatasourcesApi,
  pageTableMetadataApi,
  searchProjectsApi,
  updateFieldMetadataApi,
  updateTableMetadataApi,
} from '#/api/basic';

const loading = ref(false);
const projects = ref<Project[]>([]);
const datasources = ref<Datasource[]>([]);
const selectedProjectId = ref<number | string>();
const selectedDatasourceId = ref<number | string>();
const rows = ref<TableMetadata[]>([]);
const total = ref(0);
const query = reactive({ pageNo: 1, pageSize: 18, payload: '' });

// 字段 dialog
const fieldDialogVisible = ref(false);
const fieldLoading = ref(false);
const currentTable = ref<TableMetadata>();
const fields = ref<FieldMetadata[]>([]);
const editingFieldId = ref<number>();

// 编辑表注释 dialog
const tableDialogVisible = ref(false);
const tableForm = reactive<TableMetadata>({});

async function loadProjects() {
  projects.value = await searchProjectsApi('');
}

async function loadDatasources() {
  if (!selectedProjectId.value) {
    datasources.value = [];
    selectedDatasourceId.value = undefined;
    return;
  }
  const result = await pageDatasourcesApi({
    pageNo: 1,
    pageSize: 200,
    projectId: selectedProjectId.value,
  });
  datasources.value = result.items;
  selectedDatasourceId.value = undefined;
}

async function loadRows() {
  loading.value = true;
  try {
    const result = await pageTableMetadataApi({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      payload: query.payload,
      datasourceId: selectedDatasourceId.value
        ? Number(selectedDatasourceId.value)
        : undefined,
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

// 查看字段
async function openFields(row: TableMetadata) {
  currentTable.value = row;
  fieldDialogVisible.value = true;
  editingFieldId.value = undefined;
  fieldLoading.value = true;
  try {
    fields.value = await listFieldMetadataApi(row.id!);
  } finally {
    fieldLoading.value = false;
  }
}

// 编辑表注释
function openEditTable(row: TableMetadata) {
  Object.assign(tableForm, row);
  tableDialogVisible.value = true;
}

async function saveTable() {
  await updateTableMetadataApi({
    id: tableForm.id,
    tableComment: tableForm.tableComment,
  });
  ElMessage.success('保存成功');
  tableDialogVisible.value = false;
  await loadRows();
}

// 编辑字段注释
function startEditField(field: FieldMetadata) {
  editingFieldId.value = field.id;
}

async function saveField(field: FieldMetadata) {
  await updateFieldMetadataApi({
    id: field.id,
    fieldComment: field.fieldComment,
  });
  ElMessage.success('保存成功');
  editingFieldId.value = undefined;
}

onMounted(async () => {
  await loadProjects();
  await loadRows();
});
</script>

<template>
  <Page title="元数据管理">
    <div
      class="bg-card border-border mb-4 flex items-end gap-3 rounded-lg border p-4 shadow-sm"
    >
      <ElFormItem class="!mb-0 flex-1" label="所属项目">
        <ElSelect
          v-model="selectedProjectId"
          class="w-full"
          clearable
          filterable
          placeholder="请选择项目"
          @change="loadDatasources"
        >
          <ElOption
            v-for="item in projects"
            :key="item.id"
            :label="item.name"
            :value="item.id!"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem class="!mb-0 flex-1" label="数据源">
        <ElSelect
          v-model="selectedDatasourceId"
          class="w-full"
          clearable
          filterable
          placeholder="请选择数据源"
          @change="handleSearch"
        >
          <ElOption
            v-for="item in datasources"
            :key="item.id"
            :label="item.name"
            :value="item.id!"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem class="!mb-0 flex-1" label="关键词">
        <ElInput
          v-model="query.payload"
          clearable
          class="w-full"
          placeholder="表名、注释或Schema"
          @clear="handleSearch"
          @keyup.enter="handleSearch"
        >
          <template #prefix>
            <IconifyIcon icon="lucide:search" />
          </template>
        </ElInput>
      </ElFormItem>
      <div class="flex shrink-0 gap-2">
        <ElButton type="primary" @click="handleSearch">
          <IconifyIcon class="mr-1" icon="lucide:search" />
          查询
        </ElButton>
        <ElButton @click="resetQuery">
          <IconifyIcon class="mr-1" icon="lucide:rotate-ccw" />
          重置
        </ElButton>
      </div>
    </div>

    <ElTable v-loading="loading" :data="rows" border stripe>
      <ElTableColumn label="数据源" min-width="130" prop="datasourceName" />
      <ElTableColumn label="Schema" min-width="130" prop="schemaName" />
      <ElTableColumn label="表名" min-width="180" prop="tableName" />
      <ElTableColumn label="类型" width="120" prop="tableType">
        <template #default="{ row }">
          <ElTag
            :type="row.tableType === 'VIEW' ? 'warning' : 'primary'"
            size="small"
          >
            {{ row.tableType === 'VIEW' ? '视图' : row.tableType === 'SYSTEM TABLE' ? '系统表' : '表' }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn
        label="注释"
        min-width="200"
        prop="tableComment"
        show-overflow-tooltip
      />
      <ElTableColumn fixed="right" label="操作" width="180">
        <template #default="{ row }">
          <ElButton link type="primary" @click="openFields(row)">
            字段
          </ElButton>
          <ElButton link type="primary" @click="openEditTable(row)">
            编辑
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

    <!-- 编辑表注释 -->
    <ElDialog v-model="tableDialogVisible" title="编辑表元数据" width="500px">
      <ElForm :model="tableForm" label-width="80px">
        <ElFormItem label="表名">
          <ElInput :model-value="tableForm.tableName" disabled />
        </ElFormItem>
        <ElFormItem label="Schema">
          <ElInput :model-value="tableForm.schemaName" disabled />
        </ElFormItem>
        <ElFormItem label="注释">
          <ElInput v-model="tableForm.tableComment" type="textarea" />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="tableDialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="saveTable">保存</ElButton>
      </template>
    </ElDialog>

    <!-- 字段列表 dialog -->
    <ElDialog
      v-model="fieldDialogVisible"
      :title="`字段列表 - ${currentTable?.schemaName ?? ''}.${currentTable?.tableName ?? ''}`"
      width="960px"
    >
      <ElTable v-loading="fieldLoading" :data="fields" border stripe>
        <ElTableColumn label="#" width="50" prop="ordinalPosition" />
        <ElTableColumn label="字段名" min-width="140" prop="fieldName" />
        <ElTableColumn label="类型" min-width="100" prop="fieldType" />
        <ElTableColumn label="长度" width="70" prop="columnSize" />
        <ElTableColumn label="可空" width="60">
          <template #default="{ row }">
            {{ row.nullable ? '是' : '否' }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="主键" width="60">
          <template #default="{ row }">
            <ElTag v-if="row.primaryKey" size="small" type="danger">PK</ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="外键" width="60">
          <template #default="{ row }">
            <ElTag v-if="row.foreignKey" size="small" type="warning">FK</ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="索引" min-width="120">
          <template #default="{ row }">
            <template v-if="row.indexName">
              {{ row.indexName }}
              <ElTag
                v-if="row.uniqueIndex"
                size="small"
                type="success"
                class="ml-1"
              >
                U
              </ElTag>
            </template>
          </template>
        </ElTableColumn>
        <ElTableColumn label="注释" min-width="180">
          <template #default="{ row }">
            <div v-if="editingFieldId === row.id" class="flex items-center gap-1">
              <ElInput
                v-model="row.fieldComment"
                size="small"
                @keyup.enter="saveField(row)"
              />
              <ElButton link size="small" type="primary" @click="saveField(row)">
                保存
              </ElButton>
            </div>
            <span v-else class="cursor-pointer" @click="startEditField(row)">
              {{ row.fieldComment || '-' }}
            </span>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElDialog>
  </Page>
</template>
