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
  emptyValue: null | string;
  ignore: null | string;
  match: null | string;
  replace: null | string;
  replaceWithField: null | string;
  search: null | string;
  source: null | string;
  target: null | string;
  unicode: null | string;
  useReg: null | string;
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
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const yesOrNo = ['Y', 'N'];

function createEmptyRow(source: null | string = null): ParameterRow {
  return {
    source,
    target: null,
    useReg: null,
    search: null,
    replace: null,
    emptyValue: null,
    replaceWithField: null,
    match: null,
    ignore: null,
    unicode: null,
  };
}

function addParameter() {
  form.parameters.push(createEmptyRow());
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push(createEmptyRow(field));
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push(createEmptyRow(field));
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
        <span class="text-sm font-medium">替换配置</span>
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
        <ElTableColumn label="目标字段" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.target" placeholder="目标字段" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="正则" width="80">
          <template #default="{ row }">
            <ElSelect
              v-model="row.useReg"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="搜索" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.search" placeholder="搜索" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="替换" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.replace" placeholder="替换" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="空值" width="80">
          <template #default="{ row }">
            <ElSelect
              v-model="row.emptyValue"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="替换为字段" min-width="110">
          <template #default="{ row }">
            <ElSelect
              v-model="row.replaceWithField"
              class="w-full"
              clearable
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
        <ElTableColumn label="全匹配" width="80">
          <template #default="{ row }">
            <ElSelect v-model="row.match" class="w-full" clearable size="small">
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="大小写" width="80">
          <template #default="{ row }">
            <ElSelect
              v-model="row.ignore"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="Unicode" width="90">
          <template #default="{ row }">
            <ElSelect
              v-model="row.unicode"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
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
