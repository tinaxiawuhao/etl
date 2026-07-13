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

import { useFormHydration, useKettleOptions } from '../../composables';

interface ParameterRow {
  category: number;
  field: null | string;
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

const { options: categories } = useKettleOptions('random-value.types');

function addParameter() {
  form.parameters.push({
    field: null,
    category: 2,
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
  <div>
    <ElFormItem label="名称">
      <ElInput v-model="form.name" placeholder="请输入名称" />
    </ElFormItem>

    <div class="mb-2 flex items-center justify-between">
      <span class="text-sm font-medium">随机值字段</span>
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
      <ElTableColumn label="源字段" min-width="120">
        <template #default="{ row }">
          <ElInput v-model="row.field" placeholder="字段名" size="small" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="类型" min-width="140">
        <template #default="{ row }">
          <ElSelect v-model="row.category" class="w-full" size="small">
            <ElOption
              v-for="cat in categories"
              :key="cat.value"
              :label="cat.label"
              :value="cat.value"
            />
          </ElSelect>
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
