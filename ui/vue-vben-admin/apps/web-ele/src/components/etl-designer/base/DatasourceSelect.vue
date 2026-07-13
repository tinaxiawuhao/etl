<script lang="ts" setup>
import type { DatasourceOption } from '../types';

import { ElOption, ElSelect } from 'element-plus';

interface Props {
  modelValue?: number;
  options: DatasourceOption[];
  placeholder?: string;
}

defineProps<Props>();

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
    filterable
    @update:model-value="(v) => $emit('update:modelValue', v as number | undefined)"
  >
    <ElOption
      v-for="ds in options"
      :key="ds.id"
      :label="ds.name"
      :value="ds.id"
    >
      <div class="flex items-center justify-between">
        <span>{{ ds.name }}</span>
        <span class="text-muted-foreground ml-2 text-xs">{{ ds.category }}</span>
      </div>
      <div v-if="!ds.generic" class="text-muted-foreground text-xs">
        host: {{ ds.host }} / port: {{ ds.port }}
      </div>
      <div v-else class="text-muted-foreground text-xs">
        url: {{ ds.url }}
      </div>
    </ElOption>
  </ElSelect>
</template>
