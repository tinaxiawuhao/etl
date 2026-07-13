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
} from 'element-plus';

import { useFormHydration, useKettleOptions } from '../../composables';

interface ParameterRow {
  accuracy: number;
  category: string;
  currency: null | string;
  decimal: null | string;
  field: null | string;
  formatValue: null | string;
  groupBy: null | string;
  lengthValue: number;
  trimValue: string;
  variable: null | string;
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
  },
  toRef(props, 'formData'),
);

const { values: categories } = useKettleOptions('value-meta.types');
const { values: trimValues } = useKettleOptions('value-meta.trim-types');

function addParameter() {
  form.parameters.push({
    field: null,
    variable: null,
    category: 'String',
    formatValue: null,
    lengthValue: -1,
    accuracy: -1,
    currency: null,
    decimal: null,
    groupBy: null,
    trimValue: 'none',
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
  <div class="w-full">
    <ElFormItem label="名称">
      <ElInput v-model="form.name" placeholder="请输入名称" />
    </ElFormItem>

    <div class="mb-2 flex items-center justify-between">
      <span class="text-sm font-medium">变量参数</span>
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
      <ElTableColumn label="字段名" min-width="110">
        <template #default="{ row }">
          <ElInput v-model="row.field" placeholder="字段名" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="变量" min-width="110">
        <template #default="{ row }">
          <ElInput v-model="row.variable" placeholder="变量" size="small" />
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
      <ElTableColumn label="格式" min-width="100">
        <template #default="{ row }">
          <ElInput v-model="row.formatValue" placeholder="格式" size="small" />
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
      <ElTableColumn label="小数符号" min-width="100">
        <template #default="{ row }">
          <ElInput v-model="row.decimal" placeholder="小数" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="分组符号" min-width="100">
        <template #default="{ row }">
          <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="去除空格" min-width="110">
        <template #default="{ row }">
          <ElSelect v-model="row.trimValue" class="w-full" size="small">
            <ElOption
              v-for="tv in trimValues"
              :key="tv"
              :label="tv"
              :value="tv"
            />
          </ElSelect>
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
