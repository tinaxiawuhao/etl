<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import { useFormHydration, useSourceFields } from '../../composables';

interface ParameterRow {
  source: string | null;
  target: string | null;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    field: '',
    target: '',
    defaultValue: '',
    distribute: true,
    parameters: [] as ParameterRow[],
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ source: null, target: null });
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
  <ElFormItem label="名称">
    <ElInput v-model="form.name" placeholder="请输入名称" />
  </ElFormItem>

  <div class="flex gap-3">
    <ElFormItem class="flex-1" label="使用字段">
      <ElSelect
        v-model="form.field"
        class="w-full"
        clearable
        filterable
        placeholder="选择字段"
      >
        <ElOption
          v-for="field in sourceFields"
          :key="field"
          :label="field"
          :value="field"
        />
      </ElSelect>
    </ElFormItem>

    <ElFormItem class="flex-1" label="目标字段">
      <ElInput v-model="form.target" placeholder="目标字段" />
    </ElFormItem>
  </div>

  <ElFormItem label="默认值">
    <ElInput v-model="form.defaultValue" placeholder="未匹配时的默认值" />
  </ElFormItem>

  <div class="mb-2 flex items-center justify-between">
    <span class="text-sm font-medium">映射关系</span>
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
    <ElTableColumn label="源值" min-width="150">
      <template #default="{ row }">
        <ElInput v-model="row.source" placeholder="源值" size="small" />
      </template>
    </ElTableColumn>
    <ElTableColumn label="目标值" min-width="150">
      <template #default="{ row }">
        <ElInput v-model="row.target" placeholder="目标值" size="small" />
      </template>
    </ElTableColumn>
  </ElTable>
</template>
