<script lang="ts" setup>
import type { MetadataTableSelectionPayload } from './types';

import { ref } from 'vue';

import { ElButton, ElCheckbox, ElCheckboxGroup, ElCollapse, ElCollapseItem, ElTabs, ElTabPane } from 'element-plus';

defineOptions({ name: 'AiMetadataTableCard' });

defineProps<{
  disabled?: boolean;
  payload: MetadataTableSelectionPayload;
}>();

const emit = defineEmits<{
  submit: [tableMetadataIds: number[]];
}>();

const selected = ref<number[]>([]);
</script>

<template>
  <div class="metadata-card">
    <div class="text-foreground text-sm font-medium">选择相关数据表</div>
    <div v-if="payload.reason" class="text-muted-foreground mt-1 text-xs">
      {{ payload.reason }}
    </div>

    <ElTabs class="mt-2" type="card">
      <ElTabPane
        v-for="tab in payload.tabs ?? []"
        :key="tab.label"
        :label="tab.label"
      >
        <ElCheckboxGroup v-model="selected">
          <ElCollapse>
            <ElCollapseItem
              v-for="table in tab.tables"
              :key="table.tableMetadataId ?? table.tableName"
              :name="String(table.tableMetadataId ?? table.tableName)"
            >
              <template #title>
                <div class="table-title">
                  <ElCheckbox
                    v-if="table.tableMetadataId"
                    :disabled="disabled"
                    :label="table.tableMetadataId"
                    @click.stop
                  />
                  <span class="truncate">{{ table.tableName }}</span>
                </div>
              </template>
              <div class="text-muted-foreground mb-2 text-xs">
                {{ table.schemaName || '-' }} · {{ table.tableComment || '无备注' }}
              </div>
              <div class="field-grid">
                <span
                  v-for="field in table.fields ?? []"
                  :key="field.fieldMetadataId ?? field.fieldName"
                  class="field-chip"
                >
                  {{ field.fieldName }}
                </span>
              </div>
            </ElCollapseItem>
          </ElCollapse>
        </ElCheckboxGroup>
      </ElTabPane>
    </ElTabs>

    <ElButton
      :disabled="disabled || selected.length === 0"
      class="mt-3 w-full"
      size="small"
      type="primary"
      @click="emit('submit', selected)"
    >
      确认数据表
    </ElButton>
  </div>
</template>

<style scoped>
.metadata-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.table-title {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 6px;
}

.field-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.field-chip {
  max-width: 150px;
  padding: 2px 6px;
  overflow: hidden;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
  border-radius: 4px;
  background: hsl(var(--muted));
}
</style>
