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
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  field: null | string;
  keyField: null | string;
  valueField: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    field: null as null | string,
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({
    field: null,
    keyField: null,
    valueField: null,
  });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({
        field,
        keyField: null,
        valueField: null,
      });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({
      field,
      keyField: null,
      valueField: null,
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
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- 基础信息 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="类型字段（反规范化）">
            <ElInput v-model="form.field" placeholder="请输入类型字段名" />
          </ElFormItem>
        </div>

        <div class="mt-2">
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-medium">字段映射</span>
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
            <ElTableColumn label="字段" min-width="140">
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
                    v-for="f in sourceFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </template>
            </ElTableColumn>
            <ElTableColumn label="键字段" min-width="140">
              <template #default="{ row }">
                <ElInput
                  v-model="row.keyField"
                  placeholder="键字段"
                  size="small"
                />
              </template>
            </ElTableColumn>
            <ElTableColumn label="值字段" min-width="140">
              <template #default="{ row }">
                <ElInput
                  v-model="row.valueField"
                  placeholder="值字段"
                  size="small"
                />
              </template>
            </ElTableColumn>
          </ElTable>
        </div>
      </ElTabPane>

      <!-- 运行参数 -->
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
  </div>
</template>
