<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import { ElFormItem, ElInput } from 'element-plus';

import { useFormHydration } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  { name: '', distribute: true },
  toRef(props, 'formData'),
);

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
    <ElFormItem label="步骤名称" required>
      <ElInput v-model="form.name" placeholder="请输入步骤名称" />
    </ElFormItem>
  </div>
</template>
