<script lang="ts" setup>
import type { StepNode } from '../../types';
import { toRef } from 'vue';
import { ElFormItem, ElInput, ElInputNumber, ElTabPane, ElTabs } from 'element-plus';
import { useFormHydration, useParallelCheck } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration({
  name: '',
  distribute: true,
  parallel: 1,
}, toRef(props, 'formData'));

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));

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
