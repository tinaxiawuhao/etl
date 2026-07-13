<script lang="ts" setup>
import type { ClarificationOption, ClarificationPayload } from './types';

import { ElButton, ElTag } from 'element-plus';

defineOptions({ name: 'AiClarificationCard' });

defineProps<{
  disabled?: boolean;
  payload: ClarificationPayload;
}>();

const emit = defineEmits<{
  select: [option: ClarificationOption];
}>();

function optionLabel(option: ClarificationOption) {
  return String(option.label ?? option.field ?? option.value ?? '待确认选项');
}
</script>

<template>
  <div class="clarification-card">
    <div class="flex items-start justify-between gap-2">
      <div class="min-w-0">
        <div class="text-foreground text-sm font-medium">
          {{ payload.question }}
        </div>
        <div
          v-if="payload.reason"
          class="text-muted-foreground mt-1 text-xs leading-5"
        >
          {{ payload.reason }}
        </div>
      </div>
      <ElTag v-if="payload.memoryType" effect="plain" size="small">
        {{ payload.memoryType }}
      </ElTag>
    </div>

    <div class="mt-2 flex flex-col gap-1.5">
      <ElButton
        v-for="(option, index) in payload.options"
        :key="`${String(option.id ?? option.value ?? option.label)}-${index}`"
        :disabled="disabled"
        class="clarification-option"
        size="small"
        @click="emit('select', option)"
      >
        <span class="min-w-0 flex-1 text-left">
          <span class="block truncate">{{ optionLabel(option) }}</span>
          <span
            v-if="option.description"
            class="text-muted-foreground block truncate text-xs"
          >
            {{ option.description }}
          </span>
        </span>
      </ElButton>
    </div>
  </div>
</template>

<style scoped>
.clarification-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

:deep(.clarification-option) {
  justify-content: flex-start;
  width: 100%;
  height: auto;
  min-height: 32px;
  padding-block: 6px;
  white-space: normal;
}
</style>
