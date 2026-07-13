<script lang="ts" setup>
import type { ShellContext, StepNode } from '../../types';

import { computed, onMounted, ref, toRef, watch } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDialog,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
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
  isFormHydrating,
  useDatasource,
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
  useTableBrowser,
} from '../../composables';
import {
  createTableFieldMappingsWithUpdate,
  createTableSearchMappings,
  extractTableFieldTemplate,
  restoreTableFieldTemplate,
} from '../tableFieldTemplate';

interface SearchMappingRow {
  condition: string | null;
  source: string | null;
  source2: string | null;
  target: string | null;
}

interface FieldMappingRow {
  source: string | null;
  target: string | null;
  update: string | null;
}

interface Props {
  formData?: Record<string, any>;
  nextSteps?: StepNode[];
  previousSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    datasource: undefined as number | undefined,
    schemaName: '',
    tableName: '',
    commit: 100,
    batch: false,
    tableNameInField: false,
    tableField: '' as string,
    operationField: '' as string,
    orderInsert: '',
    orderUpdate: '',
    orderDelete: '',
    performLookup: false,
    searchMappingData: [] as SearchMappingRow[],
    fieldMappingData: [] as FieldMappingRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { datasourceOptions } = useDatasource(toRef(props, 'shellContext'));
const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const datasourceId = computed(() => form.datasource);
const { loadColumns, loadTables, tableLoading, tableTreeKey } =
  useTableBrowser(datasourceId);

const targetFields = ref<string[]>([]);
const treeDialogVisible = ref(false);

function loadTargetFieldsFromMappings() {
  targetFields.value = restoreTableFieldTemplate([
    ...form.fieldMappingData,
    ...form.searchMappingData,
  ]);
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

const updates = ['Y', 'N'];

const placeholderConfig = {
  orderInsert: 'new',
  orderUpdate: 'changed',
  orderDelete: 'deleted',
};

// --- Datasource change handler ---
watch(
  () => form.datasource,
  (val) => {
    if (isFormHydrating()) return;
    if (val) {
      const ds = datasourceOptions.value.find((d) => d.id === val);
      if (ds) {
        form.schemaName = (ds as any).schema || '';
      }
    } else {
      form.schemaName = '';
    }
    form.tableName = '';
    form.searchMappingData = [];
    form.fieldMappingData = [];
    targetFields.value = [];
  },
);

// --- Table browser ---
function handleBrowseTables() {
  if (!form.datasource) {
    ElMessage.warning('请先选择数据源');
    return;
  }
  treeDialogVisible.value = true;
}

async function handleTreeSelect(data: any) {
  const nodeId = data.id as string;
  if (!nodeId.startsWith('t_')) return;
  const raw = nodeId.replace('t_', '');
  const parts = raw.split('.');
  if (parts.length === 2) {
    form.schemaName = parts[0]!;
    form.tableName = parts[1]!;
  } else {
    form.tableName = parts[0]!;
  }
  form.searchMappingData = [];
  form.fieldMappingData = [];
  targetFields.value = [];

  try {
    const columns = await loadColumns(form.tableName);
    targetFields.value = extractTableFieldTemplate(columns);
    form.fieldMappingData = createTableFieldMappingsWithUpdate(
      targetFields.value,
    );
    form.searchMappingData = createTableSearchMappings(targetFields.value);
    treeDialogVisible.value = false;
  } catch {
    ElMessage.error('加载表列信息失败');
  }
}

// --- Search mapping CRUD ---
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

// --- Field mapping CRUD ---
function addFieldMapping() {
  form.fieldMappingData.push({
    target: null,
    source: null,
    update: null,
  });
}

function appendDiffFieldMapping() {
  const existing = new Set(form.fieldMappingData.map((m) => m.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.fieldMappingData.push({
        target: null,
        source: field,
        update: null,
      });
    }
  }
}

function addAllFieldMapping() {
  for (const field of sourceFields.value) {
    form.fieldMappingData.push({
      target: null,
      source: field,
      update: null,
    });
  }
}

function clearAndAddFieldMapping() {
  form.fieldMappingData = [];
  addAllFieldMapping();
}

function deleteFieldMapping(index: number) {
  form.fieldMappingData.splice(index, 1);
}

// --- Submit ---
function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div>
    <ElTabs model-value="basic">
      <!-- Basic tab -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>

          <ElFormItem label="数据源">
            <DatasourceSelect
              v-model="form.datasource"
              :options="datasourceOptions"
            />
          </ElFormItem>

          <ElFormItem label="模式">
            <ElInput v-model="form.schemaName" placeholder="模式名称" />
          </ElFormItem>

          <ElFormItem label="目标表">
            <div class="flex w-full items-center gap-2">
              <ElInput
                v-model="form.tableName"
                :disabled="form.tableNameInField"
                class="flex-1"
                placeholder="表名称"
              />
              <ElButton
                :loading="tableLoading"
                circle
                size="small"
                @click="handleBrowseTables"
              >
                <template #default>
                  <span class="text-xs">...</span>
                </template>
              </ElButton>
            </div>
          </ElFormItem>

          <ElFormItem label="提交记录数">
            <div class="grid grid-cols-5 gap-x-4">
              <ElInputNumber
                v-model="form.commit"
                :min="1"
                class="col-span-3 !w-full"
              />
              <ElCheckbox v-model="form.batch" class="col-span-2"
                >使用批量操作</ElCheckbox
              >
            </div>
          </ElFormItem>

          <ElFormItem label="表名来源字段">
            <div class="grid grid-cols-5 gap-x-6">
              <ElSelect
                v-model="form.tableField"
                :disabled="!form.tableNameInField"
                class="col-span-3 w-full"
                filterable
                placeholder="选择字段"
              >
                <ElOption
                  v-for="f in sourceFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
              <ElCheckbox v-model="form.tableNameInField" class="col-span-2">
                表名来自字段
              </ElCheckbox>
            </div>
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- Lookup condition tab -->
      <ElTabPane label="查询条件" name="lookup">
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

          <ElTableColumn label="目标字段" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.target"
                class="w-full"
                placeholder="选择目标字段"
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

          <ElTableColumn label="源字段" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
                allow-create
                class="w-full"
                filterable
                placeholder="选择源字段"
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

          <ElTableColumn label="源字段2" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source2"
                allow-create
                class="w-full"
                filterable
                placeholder="选择源字段"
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

      <!-- Field mapping tab -->
      <ElTabPane label="输出字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElDropdown
            split-button
            type="primary"
            size="small"
            @click="addFieldMapping"
          >
            添加
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem @click="appendDiffFieldMapping">
                  追加差异
                </ElDropdownItem>
                <ElDropdownItem @click="addAllFieldMapping">
                  添加全部
                </ElDropdownItem>
                <ElDropdownItem @click="clearAndAddFieldMapping">
                  清除并添加
                </ElDropdownItem>
              </ElDropdownMenu>
            </template>
          </ElDropdown>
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

          <ElTableColumn label="目标字段" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.target"
                class="w-full"
                placeholder="选择目标字段"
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

          <ElTableColumn label="源字段" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
                class="w-full"
                placeholder="选择源字段"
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

          <ElTableColumn label="更新" min-width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.update"
                class="w-full"
                placeholder="Y/N"
                size="small"
              >
                <ElOption v-for="u in updates" :key="u" :label="u" :value="u" />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- Senior (advanced) tab -->
      <ElTabPane label="高级" name="senior">
        <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
          <ElFormItem label="操作类型字段">
            <ElSelect
              v-model="form.operationField"
              class="w-full"
              filterable
              placeholder="选择操作类型字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>

          <ElFormItem label="插入标识">
            <ElInput
              v-model="form.orderInsert"
              :placeholder="placeholderConfig.orderInsert"
            />
          </ElFormItem>

          <ElFormItem label="更新标识">
            <ElInput
              v-model="form.orderUpdate"
              :placeholder="placeholderConfig.orderUpdate"
            />
          </ElFormItem>

          <ElFormItem label="删除标识">
            <ElInput
              v-model="form.orderDelete"
              :placeholder="placeholderConfig.orderDelete"
            />
          </ElFormItem>

          <ElFormItem label="">
            <ElCheckbox v-model="form.performLookup">执行查询</ElCheckbox>
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- Running config tab -->
      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber
            v-model="form.parallel"
            :disabled="forbiddenParallel"
            :min="1"
            :max="100"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>

    <!-- Table browser dialog -->
    <ElDialog v-model="treeDialogVisible" title="数据源表浏览器" width="600px">
      <ElTree
        :key="tableTreeKey"
        node-key="id"
        :load="
          (node: any, resolve: any) => {
            if (node.level === 0)
              return loadTables()
                .then(resolve)
                .catch(() => resolve([]));
            const raw = node.data.id.replace('t_', '');
            loadColumns(raw)
              .then((children) => resolve(children))
              .catch(() => resolve([]));
          }
        "
        lazy
        :props="{ isLeaf: 'isLeaf' }"
        @node-click="handleTreeSelect"
      />
    </ElDialog>
  </div>
</template>
