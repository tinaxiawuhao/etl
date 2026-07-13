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
  asc: 'N' | 'Y';
  field: string;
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
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ field: '', asc: 'Y' });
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

    <div class="mb-2 flex justify-end">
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

      <ElTableColumn label="字段" min-width="180">
        <template #default="{ row }">
          <ElSelect
            v-model="row.field"
            allow-create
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

      <ElTableColumn label="升序" min-width="110">
        <template #default="{ row }">
          <ElSelect v-model="row.asc" class="w-full" size="small">
            <ElOption label="Y" value="Y" />
            <ElOption label="N" value="N" />
          </ElSelect>
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
