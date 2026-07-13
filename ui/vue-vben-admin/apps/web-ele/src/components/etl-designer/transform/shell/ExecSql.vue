<script lang="ts" setup>
/**
 * ExecSql — 执行 SQL 步骤
 *
 * 从 Vue 2 + Quasar 迁移至 Vue 3 + Composition API + TypeScript + Element Plus。
 * 功能：数据源选择、SQL 编辑、参数绑定、执行选项配置。
 */

import type { ShellContext, StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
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
} from 'element-plus';

import CodeEditor from '../../base/CodeEditor.vue';
import DatasourceSelect from '../../base/DatasourceSelect.vue';
import {
  useDatasource,
  useFormHydration,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  parameter: null | string;
}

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
    sql: '',
    executeEachInputRow: false,
    executeInOneStatement: false,
    variableReplace: false,
    bindParameters: false,
    quoteString: false,
    parameters: [] as ParameterRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const { datasourceOptions } = useDatasource(toRef(props, 'shellContext'));

// ─── 参数表操作 ──────────────────────────────────────────────────────────────

function addParameter() {
  form.parameters.push({ parameter: null });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

// ─── 表单提交 ────────────────────────────────────────────────────────────────

function validateForm(): boolean {
  if (!form.name?.trim()) {
    ElMessage.warning('请填写步骤名称');
    return false;
  }
  if (!form.datasource) {
    ElMessage.warning('请选择数据源');
    return false;
  }
  if (!form.sql?.trim()) {
    ElMessage.warning('请填写 SQL 语句');
    return false;
  }
  return true;
}

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm, validateForm });
</script>

<template>
  <ElTabs model-value="basic">
    <ElTabPane label="基础配置" name="basic">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="步骤名称" required>
          <ElInput v-model="form.name" placeholder="请输入步骤名称" />
        </ElFormItem>
        <ElFormItem label="数据源">
          <DatasourceSelect
            v-model="form.datasource"
            :options="datasourceOptions"
          />
        </ElFormItem>
      </div>

      <ElFormItem label="SQL">
        <div class="flex w-full flex-col">
          <CodeEditor
            v-model="form.sql"
            class="!w-full"
            language="sql"
            max-height="200px"
            min-height="100px"
            placeholder="请输入 SQL 语句"
          />
        </div>
      </ElFormItem>

      <!-- 参数表 -->
      <div class="mb-2 flex items-center justify-between">
        <span class="text-sm font-medium">参数</span>
        <ElButton size="small" type="primary" @click="addParameter">
          添加
        </ElButton>
      </div>
      <ElTable :data="form.parameters" border max-height="300" stripe>
        <ElTableColumn label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteParameter($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="字段" min-width="150">
          <template #default="{ row }">
            <ElSelect
              v-model="row.parameter"
              class="w-full"
              filterable
              placeholder="选择字段"
              size="small"
            >
              <ElOption
                v-for="field in sourceFields"
                :key="field"
                :label="field"
                :value="field"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
      </ElTable>

      <!-- 执行选项 -->
      <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
        <ElCheckbox v-model="form.executeEachInputRow">
          执行每一行输入
        </ElCheckbox>
        <ElCheckbox v-model="form.variableReplace"> 变量替换 </ElCheckbox>
        <ElCheckbox
          v-model="form.bindParameters"
          :disabled="!form.executeEachInputRow"
        >
          绑定参数
        </ElCheckbox>
        <ElCheckbox v-model="form.executeInOneStatement">
          单条语句执行
        </ElCheckbox>
        <ElCheckbox
          v-model="form.quoteString"
          :disabled="!form.executeEachInputRow"
        >
          字符串加引号
        </ElCheckbox>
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
</template>
