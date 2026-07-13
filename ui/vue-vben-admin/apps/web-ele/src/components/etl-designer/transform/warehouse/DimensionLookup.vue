<script lang="ts" setup>
import type { ShellContext, StepNode } from '../../types';

import { computed, onMounted, ref, toRef } from 'vue';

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
  useDatasource,
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
  useTableBrowser,
} from '../../composables';
import {
  createTableFieldMappingsWithUpdateType,
  extractTableFieldTemplate,
  restoreTableFieldTemplate,
} from '../tableFieldTemplate';

interface Props {
  formData?: Record<string, any>;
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
    update: true,
    preloadingCache: false,
    cacheSize: -1,
    key: '',
    keyRename: '',
    keyGenerateType: '',
    sequence: '',
    versionField: '',
    dateField: '',
    dateFrom: '',
    minYear: 1900,
    maxYear: 2199,
    useAltStartDate: false,
    altStartDate: '',
    altStartDateField: '',
    dateTo: '',
    searchMappingData: [] as Array<{ source: string; target: string }>,
    fieldMappingData: [] as Array<{
      source: string;
      target: string;
      updateType: number;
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

const targetFields = ref<string[]>([]);
const showTableDialog = ref(false);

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

const { options: keyGenerateTypeOptions } = useKettleOptions(
  'technical-key.creation-methods',
);
const { options: altStartDateOptions } = useKettleOptions(
  'dimension-lookup.start-date-alternatives',
);
const { options: updateTypeOptions } = useKettleOptions(
  'dimension-lookup.update-types',
);

function openTableBrowser() {
  if (!form.datasource) return;
  showTableDialog.value = true;
}

function handleTreeNodeLoad(node: any, resolve: (nodes: any[]) => void) {
  if (node.level === 0) {
    loadTables()
      .then(resolve)
      .catch(() => {
        ElMessage.error('加载表列表失败');
        resolve([]);
      });
    return;
  }
  const tableName = node.data.id.replace('t_', '');
  loadColumns(tableName)
    .then(resolve)
    .catch(() => resolve([]));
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
    form.fieldMappingData = createTableFieldMappingsWithUpdateType(
      targetFields.value,
    );
    showTableDialog.value = false;
  });
}

// Search mapping
function addSearchMapping() {
  form.searchMappingData.push({ target: '', source: '' });
}

function deleteSearchMapping(index: number) {
  form.searchMappingData.splice(index, 1);
}

// Field mapping
function addFieldMapping() {
  form.fieldMappingData.push({ target: '', source: '', updateType: 0 });
}

function appendDiffFieldMapping() {
  const existing = new Set(form.fieldMappingData.map((m) => m.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.fieldMappingData.push({ target: '', source: field, updateType: 0 });
    }
  }
}

function addAllFieldMapping() {
  for (const field of sourceFields.value) {
    form.fieldMappingData.push({ target: '', source: field, updateType: 0 });
  }
}

function clearAndAddFieldMapping() {
  form.fieldMappingData = [];
  addAllFieldMapping();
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
          </div>

          <div class="grid grid-cols-2 gap-x-4">
            <ElFormItem label="缓存大小">
              <ElInputNumber
                v-model="form.cacheSize"
                :disabled="form.preloadingCache"
                class="!w-full"
              />
            </ElFormItem>
            <ElFormItem label="提交大小">
              <ElInputNumber
                v-model="form.commitSize"
                :disabled="!form.update"
                :min="1"
                class="!w-full"
              />
            </ElFormItem>
          </div>

          <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
            <ElCheckbox v-model="form.update">更新维度</ElCheckbox>
            <ElCheckbox v-model="form.preloadingCache" :disabled="form.update">
              预加载缓存
            </ElCheckbox>
          </div>

          <div class="mt-2 border-t border-gray-200 pt-3">
            <div class="mb-2 text-sm font-medium">技术键配置</div>
            <div class="grid grid-cols-2 gap-x-4">
              <ElFormItem label="技术键字段">
                <ElSelect
                  v-model="form.key"
                  class="w-full"
                  filterable
                  placeholder="选择字段"
                >
                  <ElOption
                    v-for="f in targetFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="技术键重命名">
                <ElInput
                  v-model="form.keyRename"
                  :disabled="form.update"
                  placeholder="重命名"
                />
              </ElFormItem>
              <ElFormItem label="键生成方式">
                <ElSelect
                  v-model="form.keyGenerateType"
                  class="w-full"
                  placeholder="选择方式"
                >
                  <ElOption
                    v-for="opt in keyGenerateTypeOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="序列名称">
                <ElInput
                  v-model="form.sequence"
                  :disabled="
                    form.keyGenerateType !== 'sequence'
                  "
                  placeholder="序列名称"
                />
              </ElFormItem>
            </div>
          </div>

          <div class="mt-2 border-t border-gray-200 pt-3">
            <div class="mb-2 text-sm font-medium">版本字段</div>
            <div class="grid grid-cols-2 gap-x-4">
              <ElFormItem label="版本字段">
                <ElSelect
                  v-model="form.versionField"
                  :disabled="!form.update"
                  class="w-full"
                  filterable
                  placeholder="选择字段"
                >
                  <ElOption
                    v-for="f in targetFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="日期字段（流）">
                <ElSelect
                  v-model="form.dateField"
                  class="w-full"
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
              </ElFormItem>
              <ElFormItem label="起始日期字段">
                <ElSelect
                  v-model="form.dateFrom"
                  class="w-full"
                  filterable
                  placeholder="选择字段"
                >
                  <ElOption
                    v-for="f in targetFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="最小年份">
                <ElInputNumber
                  v-model="form.minYear"
                  :disabled="!form.update"
                  class="!w-full"
                />
              </ElFormItem>
              <ElFormItem label="结束日期字段">
                <ElSelect
                  v-model="form.dateTo"
                  class="w-full"
                  filterable
                  placeholder="选择字段"
                >
                  <ElOption
                    v-for="f in targetFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="最大年份">
                <ElInputNumber
                  v-model="form.maxYear"
                  :disabled="!form.update"
                  class="!w-full"
                />
              </ElFormItem>
            </div>

            <ElCheckbox v-model="form.useAltStartDate" class="mb-2">
              使用替代起始日期
            </ElCheckbox>
            <div class="grid grid-cols-2 gap-x-4">
              <ElFormItem label="替代起始日期">
                <ElSelect
                  v-model="form.altStartDate"
                  :disabled="!form.useAltStartDate"
                  class="w-full"
                  placeholder="选择"
                >
                  <ElOption
                    v-for="opt in altStartDateOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="替代日期字段">
                <ElSelect
                  v-model="form.altStartDateField"
                  :disabled="!form.useAltStartDate || form.altStartDate !== '4'"
                  class="w-full"
                  filterable
                  placeholder="选择字段"
                >
                  <ElOption
                    v-for="f in targetFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </ElFormItem>
            </div>
          </div>
        </div>
      </ElTabPane>

      <ElTabPane label="维度查询字段" name="lookup">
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
        </ElTable>
      </ElTabPane>

      <ElTabPane label="维度字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElDropdown
            size="small"
            split-button
            type="primary"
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
          <ElTableColumn label="源字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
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
          <ElTableColumn label="更新类型" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.updateType"
                :disabled="!form.update"
                class="w-full"
                placeholder="选择类型"
                size="small"
              >
                <ElOption
                  v-for="opt in updateTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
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
