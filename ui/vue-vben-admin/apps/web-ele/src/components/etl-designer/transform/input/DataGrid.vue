<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, toRef } from 'vue';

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
}

interface DynamicRow {
  [key: string]: any;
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
    dynamicValues: [] as DynamicRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const emptyValues = [...EMPTY_VALUE_OPTIONS];

/** 动态列标题（根据 parameters 的 field 生成） */
const dynamicColumns = computed(() => {
  return form.parameters.map((p) => p.field).filter((f): f is string => !!f);
});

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
    emptyValue: null,
  });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

function addDynamicValue() {
  const row: DynamicRow = {};
  for (const col of dynamicColumns.value) {
    row[col] = null;
  }
  form.dynamicValues.push(row);
}

function deleteDynamicValue(index: number) {
  form.dynamicValues.splice(index, 1);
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
  <div>
    <ElFormItem label="名称">
      <ElInput v-model="form.name" placeholder="请输入名称" />
    </ElFormItem>
    <div class="mb-2 flex items-center justify-between">
      <span>字段定义</span>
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
      <ElTableColumn label="字段名" min-width="100">
        <template #default="{ row }">
          <ElInput v-model="row.field" placeholder="字段名" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="类型" min-width="110">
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
          <ElInput v-model="row.currency" placeholder="货币格式" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="十进制" min-width="100">
        <template #default="{ row }">
          <ElInput v-model="row.decimal" placeholder="十进制" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="分组" min-width="100">
        <template #default="{ row }">
          <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="空值" width="100">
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
    <div class="mb-2 mt-2 flex items-center justify-between">
      <span>动态字段值定义</span>
      <ElButton size="small" type="primary" @click="addDynamicValue">
        添加
      </ElButton>
    </div>
    <ElTable :data="form.dynamicValues" border max-height="400" stripe>
      <ElTableColumn label="操作" width="70">
        <template #default="{ $index }">
          <ElButton
            link
            size="small"
            type="danger"
            @click="deleteDynamicValue($index)"
          >
            删除
          </ElButton>
        </template>
      </ElTableColumn>
      <ElTableColumn
        v-for="col in dynamicColumns"
        :key="col"
        :label="col"
        min-width="120"
      >
        <template #default="{ row }">
          <ElInput v-model="row[col]" :placeholder="col" size="small" />
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
