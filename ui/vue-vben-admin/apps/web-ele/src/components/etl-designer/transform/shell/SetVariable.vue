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
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  defaultValue: null | string;
  field: null | string;
  scope: null | string;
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
    distribute: true,
    parameters: [] as ParameterRow[],
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { options: scopes } = useKettleOptions('set-variable.scopes');

function addParameter() {
  form.parameters.push({
    field: null,
    variable: null,
    scope: null,
    defaultValue: null,
  });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({
        field,
        variable: null,
        scope: null,
        defaultValue: null,
      });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({
      field,
      variable: null,
      scope: null,
      defaultValue: null,
    });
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

      <div class="mb-2 flex items-center justify-between">
        <span class="text-sm font-medium">变量参数</span>
        <ElDropdown
          size="small"
          split-button
          type="primary"
          @click="addParameter"
        >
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
        <ElTableColumn label="字段" min-width="120">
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
        <ElTableColumn label="变量名" min-width="120">
          <template #default="{ row }">
            <ElInput v-model="row.variable" placeholder="变量名" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="作用域" min-width="140">
          <template #default="{ row }">
            <ElSelect
              v-model="row.scope"
              class="w-full"
              placeholder="选择作用域"
              size="small"
            >
              <ElOption
                v-for="s in scopes"
                :key="s.value"
                :label="s.label"
                :value="s.value"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="默认值" min-width="120">
          <template #default="{ row }">
            <ElInput
              v-model="row.defaultValue"
              placeholder="默认值"
              size="small"
            />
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
