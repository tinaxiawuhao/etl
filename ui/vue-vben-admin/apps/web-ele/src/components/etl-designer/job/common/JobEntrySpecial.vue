<script lang="ts" setup>
import { toRef } from 'vue';

import { ElCheckbox, ElFormItem, ElInput } from 'element-plus';

import { useFormHydration } from '../../composables';

interface Props {
  formData?: Record<string, any>;
}

const props = defineProps<Props>();

const form = useFormHydration(
  { name: '', parallel: false },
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
  <div class="grid w-full grid-cols-2 gap-x-4">
    <ElFormItem label="步骤名称" required>
      <ElInput v-model="form.name" placeholder="请输入步骤名称" />
    </ElFormItem>
    <ElFormItem label="执行方式">
      <ElCheckbox v-model="form.parallel">并行执行</ElCheckbox>
    </ElFormItem>
  </div>
</template>
