<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import { useFormHydration, useSourceFields } from '../../composables';

interface ParameterRow {
  field: null | string;
  ignore: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    useCounter: false,
    counterName: null as null | string,
    useRedirect: false,
    error: null as null | string,
    parameters: [] as ParameterRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const ignores = ['Y', 'N'];

function addParameter() {
  form.parameters.push({ field: null, ignore: null });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({ field, ignore: null });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({ field, ignore: null });
  }
}

function clearAndAddParameter() {
  form.parameters = [];
  addAllParameter();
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
    <ElFormItem class="flex-1" label="计数字段">
      <ElInput
        v-model="form.counterName"
        :disabled="!form.useCounter"
        placeholder="计数字段名"
      />
    </ElFormItem>

    <ElFormItem class="flex-1" label="错误描述">
      <ElInput
        v-model="form.error"
        :disabled="!form.useRedirect"
        placeholder="错误描述"
      />
    </ElFormItem>
  </div>

  <div class="mb-2 flex gap-3">
    <ElCheckbox v-model="form.useCounter">添加计数</ElCheckbox>
    <ElCheckbox v-model="form.useRedirect">重定向重复行</ElCheckbox>
  </div>

  <div class="mb-2 flex items-center justify-between">
    <span class="text-sm font-medium">比较字段</span>
    <ElDropdown size="small" split-button type="primary" @click="addParameter">
      添加
      <template #dropdown>
        <ElDropdownMenu>
          <ElDropdownItem @click="appendDiffParameter">
            追加差异
          </ElDropdownItem>
          <ElDropdownItem @click="addAllParameter"> 添加全部 </ElDropdownItem>
          <ElDropdownItem @click="clearAndAddParameter">
            清除并添加
          </ElDropdownItem>
        </ElDropdownMenu>
      </template>
    </ElDropdown>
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
    <ElTableColumn label="字段" min-width="150">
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
    <ElTableColumn label="忽略大小写" min-width="120">
      <template #default="{ row }">
        <ElSelect
          v-model="row.ignore"
          class="w-full"
          clearable
          placeholder="选择"
          size="small"
        >
          <ElOption
            v-for="ign in ignores"
            :key="ign"
            :label="ign"
            :value="ign"
          />
        </ElSelect>
      </template>
    </ElTableColumn>
  </ElTable>
</template>
