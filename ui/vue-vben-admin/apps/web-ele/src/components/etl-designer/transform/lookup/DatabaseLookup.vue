<script lang="ts" setup>
import type { ShellContext, StepNode } from '../../types';

import { computed, onMounted, ref, toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDialog,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
  ElTree,
} from 'element-plus';

import DatasourceSelect from '../../base/DatasourceSelect.vue';
import {
  useDatasource,
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
  useTableBrowser,
} from '../../composables';
import {
  createDatabaseLookupFieldMappings,
  createTableSearchMappings,
  extractTableFieldTemplate,
  restoreTableFieldTemplate,
} from '../tableFieldTemplate';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const targetFields = ref<string[]>([]);

const form = useFormHydration(
  {
    name: '',
    datasource: undefined as number | undefined,
    schemaName: '',
    tableName: '',
    useCache: false,
    loadAll: false,
    ignoreLookupFailure: false,
    multiReturnRecord: false,
    sortBy: '',
    cacheSize: 0,
    searchMappingData: [] as Array<{
      condition: null | string;
      source: null | string;
      source2: null | string;
      target: null | string;
    }>,
    fieldMappingData: [] as Array<{
      category: null | string;
      defaultValue: null | string;
      fieldName: null | string;
      target: null | string;
    }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const { datasourceOptions } = useDatasource(toRef(props, 'shellContext'));
const { loadTables, loadColumns, tableLoading, tableTreeKey } = useTableBrowser(
  computed(() => form.datasource),
);

function loadTargetFieldsFromMappings() {
  targetFields.value = restoreTableFieldTemplate(form.fieldMappingData);
}

async function refreshTargetFieldTemplate() {
  if (!form.datasource || !form.tableName) {
    loadTargetFieldsFromMappings();
    return;
  }

  try {
    const columns = await loadColumns(form.tableName);
    targetFields.value = extractTableFieldTemplate(columns);
  } catch {
    loadTargetFieldsFromMappings();
  }
}

onMounted(() => {
  refreshTargetFieldTemplate();
});

const { values: conditions } = useKettleOptions('database.lookup-conditions');
const { values: categories } = useKettleOptions('value-meta.types');

const showTableDialog = ref(false);

function handleDatasourceChange(val: number | undefined) {
  if (!val) {
    form.schemaName = '';
    form.tableName = '';
    form.searchMappingData = [];
    form.fieldMappingData = [];
    targetFields.value = [];
  }
}

function openTableBrowser() {
  if (!form.datasource) {
    return;
  }
  showTableDialog.value = true;
}

async function handleTreeNodeLoad(node: any, resolve: (nodes: any[]) => void) {
  if (node.level === 0) {
    try {
      resolve(await loadTables());
    } catch {
      ElMessage.error('加载表列表失败');
      resolve([]);
    }
    return;
  }
  const tableName = node.data.id.replace('t_', '');
  try {
    const columns = await loadColumns(tableName);
    resolve(columns);
  } catch {
    resolve([]);
  }
}

function handleTableSelect(data: any) {
  if (!data.id || data.id.startsWith('c_')) return;

  const tableInfo = data.id.replace('t_', '').split('.');
  if (tableInfo.length === 2) {
    form.schemaName = tableInfo[0] || '';
    form.tableName = tableInfo[1] || '';
  } else {
    form.tableName = tableInfo[0] || '';
  }

  form.searchMappingData = [];
  form.fieldMappingData = [];
  targetFields.value = [];

  loadColumns(form.tableName).then((columns) => {
    targetFields.value = extractTableFieldTemplate(columns);
    form.fieldMappingData = createDatabaseLookupFieldMappings(
      targetFields.value,
    );
    form.searchMappingData = createTableSearchMappings(targetFields.value);
    showTableDialog.value = false;
  });
}

function addSearchMapping() {
  form.searchMappingData.push({
    target: null,
    condition: null,
    source: null,
    source2: null,
  });
}

function deleteSearchMapping(index: number) {
  form.searchMappingData.splice(index, 1);
}

function addFieldMapping() {
  form.fieldMappingData.push({
    target: null,
    fieldName: null,
    defaultValue: null,
    category: null,
  });
}

function deleteFieldMapping(index: number) {
  form.fieldMappingData.splice(index, 1);
}

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs class="step-tabs" model-value="basic">
      <ElTabPane label="基础配置" name="basic">
        <div>
          <div class="grid grid-cols-2 gap-x-4">
            <ElFormItem label="名称">
              <ElInput v-model="form.name" placeholder="请输入名称" />
            </ElFormItem>
            <ElFormItem label="数据源">
              <DatasourceSelect
                v-model="form.datasource"
                :options="datasourceOptions"
                @update:model-value="handleDatasourceChange"
              />
            </ElFormItem>
            <ElFormItem label="Schema">
              <ElInput v-model="form.schemaName" placeholder="请输入Schema" />
            </ElFormItem>
            <ElFormItem label="表名">
              <div class="flex w-full gap-2">
                <ElInput
                  v-model="form.tableName"
                  class="flex-1"
                  placeholder="请输入表名"
                />
                <ElButton :loading="tableLoading" @click="openTableBrowser">
                  浏览
                </ElButton>
              </div>
            </ElFormItem>
            <ElFormItem label="排序字段">
              <ElInput
                v-model="form.sortBy"
                :disabled="form.multiReturnRecord"
                placeholder="排序字段"
              />
            </ElFormItem>
            <ElFormItem label="缓存大小">
              <div class="flex w-full items-center gap-x-3">
                <ElInputNumber
                  v-model="form.cacheSize"
                  :disabled="!form.useCache"
                  :min="0"
                  class="flex-1"
                />
                <ElCheckbox v-model="form.useCache">使用缓存</ElCheckbox>
              </div>
            </ElFormItem>
          </div>
          <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
            <ElCheckbox v-model="form.loadAll">加载全部数据</ElCheckbox>
            <ElCheckbox v-model="form.ignoreLookupFailure">
              忽略查询错误
            </ElCheckbox>
            <ElCheckbox v-model="form.multiReturnRecord">
              多条结果时报错
            </ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <ElTabPane label="查询字段" name="search">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addSearchMapping">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.searchMappingData" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteSearchMapping($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="目标字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.target"
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="f in targetFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="条件" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.condition"
                class="w-full"
                filterable
                placeholder="选择条件"
                size="small"
              >
                <ElOption
                  v-for="c in conditions"
                  :key="c"
                  :label="c"
                  :value="c"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="源字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="f in sourceFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="源字段2" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source2"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="f in sourceFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="返回字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addFieldMapping">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.fieldMappingData" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteFieldMapping($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="目标字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.target"
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="f in targetFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="新名称" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.fieldName"
                placeholder="新名称"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="默认值" min-width="120">
            <template #default="{ row }">
              <ElInput
                v-model="row.defaultValue"
                placeholder="默认值"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="类型" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.category"
                class="w-full"
                filterable
                placeholder="选择类型"
                size="small"
              >
                <ElOption
                  v-for="c in categories"
                  :key="c"
                  :label="c"
                  :value="c"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber
            v-model="form.parallel"
            :disabled="forbiddenParallel"
            :max="100"
            :min="1"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>

    <ElDialog v-model="showTableDialog" title="选择表" width="600px">
      <ElTree
        :key="tableTreeKey"
        :load="handleTreeNodeLoad"
        lazy
        node-key="id"
        @node-click="handleTableSelect"
      />
    </ElDialog>
  </div>
</template>
