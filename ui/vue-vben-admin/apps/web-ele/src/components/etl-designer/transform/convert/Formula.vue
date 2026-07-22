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

import { useFormHydration, useSourceFields, useKettleOptions } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    formulas: [] as Array<{ fieldName: string; formula: string; valueType: string; valueLength: number; valuePrecision: number }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const { values: valueTypes } = useKettleOptions('value-meta.types');

function addFormula() {
  form.formulas.push({ fieldName: '', formula: '', valueType: 'Number', valueLength: -1, valuePrecision: -1 });
}

function deleteFormula(index: number) {
  form.formulas.splice(index, 1);
}

function submitForm() {
  return { state: true, mxCellProperties: { ...form } };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="basic" class="step-tabs">
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>
          <ElFormItem label="并行数">
            <ElInputNumber v-model="form.parallel" :max="100" :min="1" />
          </ElFormItem>
        </div>
      </ElTabPane>

      <ElTabPane label="公式定义" name="formulas">
        <div class="mb-2 text-sm text-gray-500">
          使用 LibreOffice 公式语法，如 <code>[field1] * [field2]</code>、<code>NOW()</code>、<code>ROUND([price];2)</code>
        </div>
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addFormula">添加公式</ElButton>
        </div>
        <ElTable :data="form.formulas" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteFormula($index)">删除</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="输出字段名" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.fieldName" size="small" placeholder="新字段名" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="公式" min-width="200">
            <template #default="{ row }">
              <ElInput v-model="row.formula" size="small" placeholder="[field1] * [field2]" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="值类型" min-width="100">
            <template #default="{ row }">
              <ElSelect v-model="row.valueType" size="small" filterable>
                <ElOption v-for="t in valueTypes" :key="t" :label="t" :value="t" />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="长度" width="70">
            <template #default="{ row }">
              <ElInput v-model="row.valueLength" size="small" type="number" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="精度" width="70">
            <template #default="{ row }">
              <ElInput v-model="row.valuePrecision" size="small" type="number" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
