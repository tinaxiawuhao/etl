<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
} from '../../composables';
import { EMPTY_VALUE_OPTIONS } from '../../constants';

interface ParameterRow {
  accuracy: number;
  category: string;
  currency: null | string;
  decimal: null | string;
  emptyValue: null | string;
  field: null | string;
  formatValue: null | string;
  groupBy: null | string;
  lengthValue: number;
  value: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const emptyValues = [...EMPTY_VALUE_OPTIONS];

function addParameter() {
  form.parameters.push({
    field: null,
    category: 'String',
    formatValue: null,
    lengthValue: -1,
    accuracy: -1,
    currency: null,
    decimal: null,
    groupBy: null,
    value: null,
    emptyValue: null,
  });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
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
  <ElTabs model-value="basic">
    <ElTabPane label="基础配置" name="basic">
      <ElFormItem label="名称">
        <ElInput v-model="form.name" placeholder="请输入名称" />
      </ElFormItem>

      <div class="mb-2 flex items-center justify-between">
        <span class="text-sm font-medium">常量字段</span>
        <ElButton size="small" type="primary" @click="addParameter">
          添加
        </ElButton>
      </div>

      <ElTable :data="form.parameters" border max-height="400" stripe>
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
        <ElTableColumn label="名称" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.field" placeholder="字段名" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="类型" min-width="120">
          <template #default="{ row }">
            <ElSelect v-model="row.category" class="w-full" size="small">
              <ElOption
                v-for="cat in categories"
                :key="cat"
                :label="cat"
                :value="cat"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="格式" min-width="160">
          <template #default="{ row }">
            <ElSelect
              v-model="row.formatValue"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="fmt in formats"
                :key="fmt"
                :label="fmt"
                :value="fmt"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="长度" width="90">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.lengthValue"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="精度" width="90">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.accuracy"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="货币格式" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.currency" placeholder="货币" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="小数位" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.decimal" placeholder="小数位" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="分组" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="值" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.value" placeholder="值" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="设为空值" width="100">
          <template #default="{ row }">
            <ElSelect
              v-model="row.emptyValue"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="ev in emptyValues"
                :key="ev"
                :label="ev"
                :value="ev"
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
</template>
