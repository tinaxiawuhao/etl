<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, toRef } from 'vue';

import { ElFormItem, ElInput, ElOption, ElSelect } from 'element-plus';

import { useFormHydration, useSourceFields } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    headStep: '',
    tailStep: '',
  },
  toRef(props, 'formData'),
);

const { previousStepOptions } = useSourceFields(toRef(props, 'previousSteps'));

const frontOptions = computed(() =>
  previousStepOptions.value.filter(
    (option) => String(option.value) !== form.tailStep,
  ),
);
const backOptions = computed(() =>
  previousStepOptions.value.filter(
    (option) => String(option.value) !== form.headStep,
  ),
);

function submitForm() {
  if (
    form.headStep &&
    form.tailStep &&
    form.headStep === form.tailStep
  ) {
    return { state: false };
  }
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="grid grid-cols-2 gap-x-4">
    <ElFormItem class="col-span-2" label="名称">
      <ElInput v-model="form.name" placeholder="请输入名称" />
    </ElFormItem>

    <ElFormItem label="前">
      <ElSelect
        v-model="form.headStep"
        class="w-full"
        clearable
        filterable
        placeholder="选择前置步骤"
      >
        <ElOption
          v-for="step in frontOptions"
          :key="step.value"
          :label="step.label"
          :value="String(step.value)"
        />
      </ElSelect>
    </ElFormItem>

    <ElFormItem label="后">
      <ElSelect
        v-model="form.tailStep"
        class="w-full"
        clearable
        filterable
        placeholder="选择后置步骤"
      >
        <ElOption
          v-for="step in backOptions"
          :key="step.value"
          :label="step.label"
          :value="String(step.value)"
        />
      </ElSelect>
    </ElFormItem>
  </div>
</template>
