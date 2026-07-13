<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import { ElFormItem, ElInput, ElMessage } from 'element-plus';

import { useFormHydration } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  { name: '', endName: '', distribute: true },
  toRef(props, 'formData'),
);

function validateForm(): boolean {
  if (!form.name?.trim()) {
    ElMessage.warning('请填写步骤名称');
    return false;
  }
  if (!form.endName?.trim()) {
    ElMessage.warning('请填写结束标识字段');
    return false;
  }
  return true;
}

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm, validateForm });
</script>

<template>
  <div class="grid w-full grid-cols-2 gap-x-4">
    <ElFormItem label="步骤名称" required>
      <ElInput v-model="form.name" placeholder="请输入步骤名称" />
    </ElFormItem>
    <ElFormItem label="结束标识字段" required>
      <ElInput v-model="form.endName" placeholder="请输入结束标识字段名" />
    </ElFormItem>
  </div>
</template>
