<script lang="ts" setup>
/**
 * RecordsFromStream — 从流中获取记录
 *
 * 定义流中字段的名称、类型、长度和精度。
 */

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

interface FieldRow {
  accuracy: number;
  category: string;
  field: string | null;
  lengthValue: number;
}

const { values: categories } = useKettleOptions('value-meta.types');

interface Props {
  formData?: Record<string, any>;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    distribute: true,
    limit: 1,
    name: '',
    parameters: [] as FieldRow[],
  },
  toRef(props, 'formData'),
);

function addParameter() {
  form.parameters.push({
    accuracy: -1,
    category: 'String',
    field: null,
    lengthValue: -1,
  });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

function submitForm() {
  return {
    mxCellProperties: { ...form },
    state: true,
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElFormItem label="步骤名称" required>
      <ElInput v-model="form.name" placeholder="请输入步骤名称" />
    </ElFormItem>

    <div class="mb-2 flex items-center justify-between">
      <span class="text-sm font-medium">字段定义</span>
      <ElButton type="primary" size="small" @click="addParameter">
        添加
      </ElButton>
    </div>

    <ElTable :data="form.parameters" border size="small" class="w-full">
      <ElTableColumn label="操作" width="60" align="center">
        <template #default="{ $index }">
          <ElButton
            type="danger"
            size="small"
            circle
            @click="deleteParameter($index)"
          >
            <span class="text-xs">-</span>
          </ElButton>
        </template>
      </ElTableColumn>
      <ElTableColumn label="字段名称" min-width="120">
        <template #default="{ row }">
          <ElInput v-model="row.field" size="small" placeholder="字段名" />
        </template>
      </ElTableColumn>
      <ElTableColumn label="类型" width="140">
        <template #default="{ row }">
          <ElSelect v-model="row.category" size="small">
            <ElOption v-for="t in categories" :key="t" :label="t" :value="t" />
          </ElSelect>
        </template>
      </ElTableColumn>
      <ElTableColumn label="长度" width="100">
        <template #default="{ row }">
          <ElInputNumber
            v-model="row.lengthValue"
            size="small"
            :min="-1"
            controls-position="right"
            class="w-full"
          />
        </template>
      </ElTableColumn>
      <ElTableColumn label="精度" width="100">
        <template #default="{ row }">
          <ElInputNumber
            v-model="row.accuracy"
            size="small"
            :min="-1"
            controls-position="right"
            class="w-full"
          />
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
