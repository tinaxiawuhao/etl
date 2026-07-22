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

import { useFormHydration, useSourceFields } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    fields: [] as Array<{ fieldName: string; fieldValue: string }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addField() {
  form.fields.push({ fieldName: '', fieldValue: '' });
}

function deleteField(index: number) {
  form.fields.splice(index, 1);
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

      <ElTabPane label="字段映射" name="fields">
        <div class="mb-2 text-sm text-gray-500">
          当字段值等于指定值时，将其替换为 NULL
        </div>
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addField">添加字段</ElButton>
        </div>
        <ElTable :data="form.fields" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteField($index)">删除</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段名" min-width="180">
            <template #default="{ row }">
              <ElSelect v-model="row.fieldName" filterable size="small" placeholder="选择字段">
                <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="匹配值" min-width="180">
            <template #default="{ row }">
              <ElInput v-model="row.fieldValue" size="small" placeholder="当值等于此值时替换为NULL" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
