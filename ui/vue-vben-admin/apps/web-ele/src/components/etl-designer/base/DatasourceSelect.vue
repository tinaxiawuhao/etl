<script lang="ts" setup>
import type { DatasourceOption } from '../types';

import { ElOption, ElSelect } from 'element-plus';

defineProps<{
  modelValue?: number;
  options: DatasourceOption[];
  placeholder?: string;
}>();

defineEmits<{
  'update:modelValue': [value: number | undefined];
}>();
</script>

<template>
  <ElSelect
    :model-value="modelValue"
    :placeholder="placeholder || '选择数据源'"
    class="w-full"
    clearable
    @update:model-value="(v) => $emit('update:modelValue', v as number | undefined)"
  >
    <ElOption
      v-for="ds in options"
      :key="ds.id"
      :label="ds.name"
      :value="ds.id"
    />
  </ElSelect>
</template>
