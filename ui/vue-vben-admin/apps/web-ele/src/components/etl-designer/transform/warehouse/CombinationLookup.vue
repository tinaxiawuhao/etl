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
  createTableFieldMappingsWithEmptySource,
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
    preloadCache: false,
    cacheSize: 9999,
    key: '',
    keyGenerateType: '',
    sequence: '',
    replace: false,
    useHash: false,
    hashField: '',
    lastUpdateField: '',
    fieldMappingData: [] as Array<{ source: string; target: string }>,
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

  form.fieldMappingData = [];
  targetFields.value = [];

  loadColumns(form.tableName).then((columns) => {
    targetFields.value = extractTableFieldTemplate(columns);
    form.fieldMappingData = createTableFieldMappingsWithEmptySource(
      targetFields.value,
    );
    showTableDialog.value = false;
  });
}

// Field mapping
function addFieldMapping() {
  form.fieldMappingData.push({ target: '', source: '' });
}

function appendDiffFieldMapping() {
  const existing = new Set(form.fieldMappingData.map((m) => m.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.fieldMappingData.push({ target: '', source: field });
    }
  }
}

function addAllFieldMapping() {
  for (const field of sourceFields.value) {
    form.fieldMappingData.push({ target: '', source: field });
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
                :disabled="form.keyGenerateType !== 'sequence'"
                placeholder="序列名称"
              />
            </ElFormItem>
            <ElFormItem label="提交大小">
              <ElInputNumber
                v-model="form.commitSize"
                :min="1"
                class="!w-full"
              />
            </ElFormItem>
            <ElFormItem label="缓存大小">
              <ElInputNumber v-model="form.cacheSize" class="!w-full" />
            </ElFormItem>
            <ElFormItem label="最后更新字段">
              <ElInput
                v-model="form.lastUpdateField"
                placeholder="最后更新字段"
              />
            </ElFormItem>
            <ElFormItem label="Hash字段">
              <ElInput v-model="form.hashField" placeholder="Hash字段" />
            </ElFormItem>
            <ElFormItem label="缓存配置">
              <ElCheckbox v-model="form.preloadCache">预加载缓存</ElCheckbox>
              <ElCheckbox v-model="form.useHash">使用Hash</ElCheckbox>
            </ElFormItem>
          </div>
        </div>
      </ElTabPane>

      <ElTabPane label="查询字段" name="lookup">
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
        </ElTable>
        <div class="mt-2">
          <ElCheckbox v-model="form.replace">替换已有记录</ElCheckbox>
        </div>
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
