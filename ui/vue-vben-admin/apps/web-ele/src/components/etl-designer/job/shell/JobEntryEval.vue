<script lang="ts" setup>
import { toRef } from 'vue';

import CodeEditor from '../../base/CodeEditor.vue';

import { ElCheckbox, ElFormItem, ElInput, ElMessage } from 'element-plus';

import { useFormHydration } from '../../composables';

interface Props {
  formData?: Record<string, any>;
}

const props = defineProps<Props>();

const form = useFormHydration(
  { name: '', script: '', parallel: false },
  toRef(props, 'formData'),
);

function validateForm(): boolean {
  if (!form.name?.trim()) {
    ElMessage.warning('请填写步骤名称');
    return false;
  }
  if (!form.script?.trim()) {
    ElMessage.warning('请填写 JavaScript 脚本');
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
  <div class="w-full">
    <div class="grid grid-cols-2 gap-x-4">
      <ElFormItem label="步骤名称" required>
        <ElInput v-model="form.name" placeholder="请输入步骤名称" />
      </ElFormItem>
      <ElFormItem label="执行方式">
        <ElCheckbox v-model="form.parallel">并行执行</ElCheckbox>
      </ElFormItem>
    </div>
    <ElFormItem label="JavaScript" required>
      <CodeEditor v-model="form.script" class="w-full" language="javascript" />
    </ElFormItem>
  </div>
</template>
