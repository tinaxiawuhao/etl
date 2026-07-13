<script lang="ts" setup>
import type { MetadataFieldSelectionPayload } from './types';

import { computed, ref } from 'vue';

import { ElButton, ElCheckbox, ElCheckboxGroup, ElTag } from 'element-plus';

defineOptions({ name: 'AiMetadataFieldCard' });

const props = defineProps<{
  disabled?: boolean;
  payload: MetadataFieldSelectionPayload;
}>();

const emit = defineEmits<{
  submit: [fieldMetadataIds: number[]];
}>();

const selected = ref<number[]>([]);
const groups = computed(() => props.payload.fieldGroups ?? []);
</script>

<template>
  <div class="field-card">
    <div class="text-foreground text-sm font-medium">确认字段用途</div>
    <div v-if="payload.reason" class="text-muted-foreground mt-1 text-xs">
      {{ payload.reason }}
    </div>

    <div class="mt-3 space-y-3">
      <div v-for="group in groups" :key="group.usage">
        <ElTag effect="plain" size="small">{{ group.usage }}</ElTag>
        <ElCheckboxGroup v-model="selected" class="mt-2 grid gap-1.5">
          <ElCheckbox
            v-for="field in group.fields"
            :key="field.fieldMetadataId ?? field.fieldName"
            :disabled="disabled || !field.fieldMetadataId"
            :label="field.fieldMetadataId"
          >
            <span class="field-label">
              {{ field.fieldName }}
              <span v-if="field.fieldComment" class="text-muted-foreground">
                {{ field.fieldComment }}
              </span>
            </span>
          </ElCheckbox>
        </ElCheckboxGroup>
      </div>
    </div>

    <ElButton
      :disabled="disabled || selected.length === 0"
      class="mt-3 w-full"
      size="small"
      type="primary"
      @click="emit('submit', selected)"
    >
      确认字段并更新画布
    </ElButton>
  </div>
</template>

<style scoped>
.field-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.field-label {
  display: inline-flex;
  max-width: 340px;
  gap: 6px;
  overflow: hidden;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
