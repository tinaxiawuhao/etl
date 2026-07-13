<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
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
    field: '',
    target: '',
    delimiter: '',
    splitByReg: false,
    useLineNo: false,
    resetLineNo: true,
    lineName: '',
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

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

      <div class="flex gap-3">
        <ElFormItem class="flex-1" label="拆分字段">
          <ElSelect
            v-model="form.field"
            class="w-full"
            clearable
            filterable
            placeholder="选择字段"
          >
            <ElOption
              v-for="field in sourceFields"
              :key="field"
              :label="field"
              :value="field"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem class="flex-1" label="分隔符">
          <ElInput v-model="form.delimiter" placeholder="分隔符" />
        </ElFormItem>
      </div>

      <div class="flex gap-3">
        <ElFormItem class="flex-1" label="新字段名">
          <ElInput v-model="form.target" placeholder="新字段名" />
        </ElFormItem>
        <ElFormItem class="flex-1" label="行号字段">
          <ElInput v-model="form.lineName" placeholder="行号字段名" />
        </ElFormItem>
      </div>

      <div class="flex gap-1">
        <div class="flex flex-1 items-center">
          <ElCheckbox v-model="form.splitByReg">分隔符为正则表达式</ElCheckbox>
          <ElCheckbox v-model="form.useLineNo">包含行号</ElCheckbox>
          <ElCheckbox v-model="form.resetLineNo">重置行号</ElCheckbox>
        </div>
      </div>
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
