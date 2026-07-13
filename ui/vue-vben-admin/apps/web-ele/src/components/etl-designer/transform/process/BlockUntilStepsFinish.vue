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

import {
  useFormHydration,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    steps: [] as Array<{ copyNr: number; step: null | string }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { previousStepOptions } = useSourceFields(toRef(props, 'previousSteps'));

function addStep() {
  form.steps.push({ step: null, copyNr: 0 });
}

function deleteStep(index: number) {
  form.steps.splice(index, 1);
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
        <span class="text-sm font-medium">监控步骤</span>
        <ElButton size="small" type="primary" @click="addStep">添加</ElButton>
      </div>

      <ElTable :data="form.steps" border max-height="400" stripe>
        <ElTableColumn label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteStep($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="步骤名称" min-width="150">
          <template #default="{ row }">
            <ElSelect
              v-model="row.step"
              class="w-full"
              placeholder="选择步骤"
              size="small"
            >
              <ElOption
                v-for="opt in previousStepOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="复制号" min-width="120">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.copyNr"
              :min="0"
              controls-position="right"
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
