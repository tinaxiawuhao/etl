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
  ElRadio,
  ElRadioGroup,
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
  useParallelCheck,
  useSourceFields,
  useTableBrowser,
} from '../../composables';
import {
  createTableFieldMappings,
  extractTableFieldTemplate,
  restoreTableFieldTemplate,
} from '../tableFieldTemplate';

interface FieldMappingRow {
  source: string | null;
  target: string | null;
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
    commitSize: 200,
    truncateTable: false,
    ignoreError: false,
    specifies: true,
    isPartitioningEnabled: false,
    partitionField: '',
    partitionCycle: '' as string,
    useBatchUpdate: false,
    returningGeneratedKeys: false,
    generatedKeyField: '',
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

// --- Computed disable states ---
const truncateDisabled = computed(() => form.isPartitioningEnabled);
const partitionDisabled = computed(() => form.truncateTable);
const partitionItemDisabled = computed(() => !form.isPartitioningEnabled);
const ignoreErrorDisabled = computed(() => form.useBatchUpdate);
const batchDisabled = computed(() => form.ignoreError);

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
  form.fieldMappingData = [];
  targetFields.value = [];

  try {
    const columns = await loadColumns(form.tableName);
    targetFields.value = extractTableFieldTemplate(columns);
    form.fieldMappingData = createTableFieldMappings(targetFields.value);
    treeDialogVisible.value = false;
  } catch {
    ElMessage.error('加载表列信息失败');
  }
}

// --- Field mapping CRUD ---
function addFieldMapping() {
  form.fieldMappingData.push({ target: null, source: null });
}

function appendDiffFieldMapping() {
  const existing = new Set(form.fieldMappingData.map((m) => m.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.fieldMappingData.push({ target: null, source: field });
    }
  }
}

function addAllFieldMapping() {
  for (const field of sourceFields.value) {
    form.fieldMappingData.push({ target: null, source: field });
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
            <ElInputNumber v-model="form.commitSize" :min="0" class="!w-full" />
          </ElFormItem>

          <ElFormItem label="自动生成主键">
            <ElInput v-model="form.generatedKeyField" placeholder="主键字段名" />
          </ElFormItem>

          <ElFormItem label="分区字段">
            <ElInput
              v-model="form.partitionField"
              :disabled="partitionItemDisabled"
              placeholder="分区字段"
            />
          </ElFormItem>

          <ElFormItem label="分区策略">
            <div class="grid grid-cols-2 gap-x-4">
            <ElCheckbox
              v-model="form.isPartitioningEnabled"
              :disabled="partitionDisabled"
            >
              按表分区数据
            </ElCheckbox>

            <ElRadioGroup
              v-model="form.partitionCycle"
              :disabled="partitionItemDisabled"
            >
              <ElRadio value="month">按月</ElRadio>
              <ElRadio value="date">按日</ElRadio>
            </ElRadioGroup>
            </div>
          </ElFormItem>

          <div class="col-span-full flex">
            <ElCheckbox
              v-model="form.truncateTable"
              :disabled="truncateDisabled"
            >
              清空表
            </ElCheckbox>
            <ElCheckbox
              v-model="form.ignoreError"
              :disabled="ignoreErrorDisabled"
            >
              忽略插入错误
            </ElCheckbox>
            <ElCheckbox
              v-model="form.useBatchUpdate"
              :disabled="batchDisabled"
            >
              批量插入
            </ElCheckbox>
            <ElCheckbox v-model="form.returningGeneratedKeys">
              返回自动生成的主键
            </ElCheckbox>
            <ElCheckbox v-model="form.specifies">
              指定输出字段
            </ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- Field mapping tab -->
      <ElTabPane label="输出字段" name="field" :disabled="!form.specifies">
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
        :load="(node: any, resolve: any) => {
          if (node.level === 0) return loadTables().then(resolve).catch(() => resolve([]));
          const raw = node.data.id.replace('t_', '');
          loadColumns(raw).then((children) => resolve(children)).catch(() => resolve([]));
        }"
        lazy
        :props="{ isLeaf: 'isLeaf' }"
        @node-click="handleTreeSelect"
      />
    </ElDialog>
  </div>
</template>
