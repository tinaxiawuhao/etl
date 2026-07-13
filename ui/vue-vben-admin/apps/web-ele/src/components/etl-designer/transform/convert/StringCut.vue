<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
} from 'element-plus';

import { useFormHydration, useParallelCheck, useSourceFields } from '../../composables';

interface ParameterRow {
  end: string | null;
  from: string | null;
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
    parameters: [] as ParameterRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ source: null, target: null, from: null, end: null });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({ source: field, target: null, from: null, end: null });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({ source: field, target: null, from: null, end: null });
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
  <ElTabs model-value="basic">
    <ElTabPane label="基础配置" name="basic">
    <ElFormItem label="名称">
      <ElInput v-model="form.name" placeholder="请输入名称" />
    </ElFormItem>
  
    <div class="mb-2 flex justify-end">
      <ElDropdown split-button type="primary" @click="addParameter" size="small">
        添加
        <template #dropdown>
          <ElDropdownMenu>
            <ElDropdownItem @click="appendDiffParameter">
              追加差异
            </ElDropdownItem>
            <ElDropdownItem @click="addAllParameter">
              添加全部
            </ElDropdownItem>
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
    <ElTableColumn label="源字段" min-width="120">
      <template #default="{ row }">
        <ElSelect
          v-model="row.source"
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
    <ElTableColumn label="目标字段" min-width="120">
      <template #default="{ row }">
        <ElInput v-model="row.target" placeholder="目标字段" size="small" />
      </template>
    </ElTableColumn>
    <ElTableColumn label="起始位置" min-width="100">
      <template #default="{ row }">
        <ElInput v-model="row.from" placeholder="起始" size="small" />
      </template>
    </ElTableColumn>
    <ElTableColumn label="结束位置" min-width="100">
      <template #default="{ row }">
        <ElInput v-model="row.end" placeholder="结束" size="small" />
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
