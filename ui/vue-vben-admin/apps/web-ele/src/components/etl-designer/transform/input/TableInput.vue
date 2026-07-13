<script lang="ts" setup>
import type { TableTreeNode } from '../../composables';
import type { ShellContext, StepNode } from '../../types';

import { computed, ref, toRef } from 'vue';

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
  ElTree,
} from 'element-plus';

import CodeEditor from '../../base/CodeEditor.vue';
import DatasourceSelect from '../../base/DatasourceSelect.vue';
import {
  useDatasource,
  useFormHydration,
  useSourceFields,
  useTableBrowser,
} from '../../composables';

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
    sql: '',
    lazyConversionActive: false,
    variableReplacementActive: false,
    executeEachInputRow: false,
    lookupFromStepValue: undefined as number | string | undefined,
    lookupFromStepName: '',
    rowLimit: 0,
    distribute: true,
  },
  toRef(props, 'formData'),
);

// ── Data source list ─────────────────────────────────────────────────────────
const { datasourceOptions } = useDatasource(toRef(props, 'shellContext'));

// ── Previous step options ────────────────────────────────────────────────────
const { previousStepOptions } = useSourceFields(toRef(props, 'previousSteps'));

// ── Table browser ────────────────────────────────────────────────────────────
const datasourceIdRef = computed(() => form.datasource);
const {
  generateSelectSql,
  loadColumns,
  loadTables,
  previewSql,
  tableLoading,
  tableTreeKey,
} = useTableBrowser(datasourceIdRef);

// ── Table browser dialog ─────────────────────────────────────────────────────
const tableBrowserVisible = ref(false);

async function openTableBrowser() {
  if (!form.datasource) {
    ElMessage.warning('请先选择数据源');
    return;
  }
  tableBrowserVisible.value = true;
}

/** ElTree lazy-load callback — 根节点加载表列表，子节点加载列信息 */
async function handleTreeLoad(
  node: any,
  resolve: (children: TableTreeNode[]) => void,
) {
  if (node.level === 0) {
    try {
      const roots = await loadTables();
      resolve(roots);
    } catch {
      ElMessage.error('加载表列表失败');
      resolve([]);
    }
    return;
  }
  const tableName = node.data.id.replace('t_', '');
  try {
    const children = await loadColumns(tableName);
    resolve(children);
  } catch {
    ElMessage.error('加载列信息失败');
    resolve([]);
  }
}

/** When a table node is selected, generate SQL */
async function handleTreeNodeClick(data: TableTreeNode) {
  if (!data.id.startsWith('t_')) return;
  const tableName = data.id.replace('t_', '');
  try {
    form.sql = await generateSelectSql(tableName);
    tableBrowserVisible.value = false;
  } catch {
    ElMessage.error('生成SQL失败');
  }
}

// ── SQL preview dialog ───────────────────────────────────────────────────────
const previewDialogVisible = ref(false);
const previewColumns = ref<string[]>([]);
const previewRows = ref<Array<Record<string, any>>>([]);
const previewLoading = ref(false);

const previewBtnDisabled = computed(() => {
  const value = form.lookupFromStepValue ||
    !form.sql ||
    !form.datasource;
  return value;
});

async function handlePreview() {
  if (!form.sql) return;
  previewDialogVisible.value = true;
  previewLoading.value = true;
  previewColumns.value = [];
  previewRows.value = [];
  try {
    const result = await previewSql(form.sql);
    previewColumns.value = result.columns;
    previewRows.value = result.rows.map((row, idx) => ({
      ...row,
      _index: idx + 1,
    }));
  } catch {
    ElMessage.error('预览失败');
  } finally {
    previewLoading.value = false;
  }
}

// ── Previous step name sync ──────────────────────────────────────────────────
function setLookupFromStepName() {
  const found = previousStepOptions.value.find(
    (item) => item.value === form.lookupFromStepValue,
  );
  form.lookupFromStepName = found ? String(found.label) : '';
  if (!form.lookupFromStepValue) {
    form.executeEachInputRow = false;
  }
}

// ── Submit ───────────────────────────────────────────────────────────────────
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
      <ElFormItem label="从步骤获取数据">
        <ElSelect
          v-model="form.lookupFromStepValue"
          class="w-full"
          clearable
          placeholder="选择上游步骤"
          @change="setLookupFromStepName"
          @clear="form.executeEachInputRow = false"
        >
          <ElOption
            v-for="opt in previousStepOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem controls-position="right" label="记录数限制">
        <ElInputNumber v-model="form.rowLimit" :min="0" class="!w-full" />
      </ElFormItem>
    </div>
    <!-- SQL textarea -->
    <ElFormItem label="SQL">
      <div class="flex w-full flex-col">
        <CodeEditor
          v-model="form.sql"
          class="h-[200px] min-h-[100px] w-full"
          language="sql"
          max-height="200px"
          min-height="100px"
          placeholder="SELECT <values> FROM <table name> WHERE <conditions>"
        />
        <div class="flex gap-2">
          <ElButton
            :loading="tableLoading"
            size="small"
            @click="openTableBrowser"
          >
            浏览
          </ElButton>
          <ElButton
            :disabled="previewBtnDisabled"
            :loading="previewLoading"
            size="small"
            @click="handlePreview"
          >
            预览
          </ElButton>
        </div>
      </div>
    </ElFormItem>
    <!-- Checkboxes -->
    <div class="my-3 flex flex-wrap gap-4">
      <ElCheckbox v-model="form.lazyConversionActive">
        启用延迟转换
      </ElCheckbox>
      <ElCheckbox v-model="form.variableReplacementActive">
        替换变量
      </ElCheckbox>
      <ElCheckbox
        v-model="form.executeEachInputRow"
        :disabled="form.lookupFromStepValue == null"
      >
        对每行输入执行
      </ElCheckbox>
    </div>

    <!-- Table browser dialog -->
    <ElDialog v-model="tableBrowserVisible" title="数据源表浏览" width="600px">
      <div class="min-h-[200px]" v-loading="tableLoading">
        <ElTree
          :key="tableTreeKey"
          :load="handleTreeLoad"
          lazy
          node-key="id"
          @node-click="handleTreeNodeClick"
        />
      </div>
    </ElDialog>

    <!-- SQL preview dialog -->
    <ElDialog
      v-model="previewDialogVisible"
      title="SQL预览（前20条）"
      width="80%"
    >
      <div class="min-h-[200px]" v-loading="previewLoading">
        <ElTable :data="previewRows" border max-height="400" stripe>
          <ElTableColumn label="#" type="index" width="60" />
          <ElTableColumn
            v-for="col in previewColumns"
            :key="col"
            :label="col.toUpperCase()"
            :prop="col"
            min-width="120"
            show-overflow-tooltip
          />
        </ElTable>
      </div>
    </ElDialog>
  </div>
</template>
