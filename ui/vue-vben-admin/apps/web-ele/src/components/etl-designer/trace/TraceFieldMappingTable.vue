<script lang="ts" setup>
import type { TraceAsset, TraceRunFieldMapping } from '#/api/trace';

import { ElTable, ElTableColumn, ElTag } from 'element-plus';

defineProps<{
  loading?: boolean;
  rows: TraceRunFieldMapping[];
}>();

function assetName(asset?: TraceAsset) {
  if (!asset) return '-';
  return (
    asset.assetName ||
    asset.tableName ||
    asset.location ||
    asset.assetKey ||
    String(asset.id || '-')
  );
}

function confidenceType(confidence?: string) {
  if (confidence === 'HIGH') return 'success';
  if (confidence === 'MEDIUM') return 'warning';
  if (confidence === 'LOW') return 'info';
  return 'info';
}
</script>

<template>
  <ElTable :data="rows" border height="360" v-loading="loading">
    <ElTableColumn label="源资产" min-width="170" show-overflow-tooltip>
      <template #default="{ row }">
        {{ assetName(row.sourceAsset) }}
      </template>
    </ElTableColumn>
    <ElTableColumn
      label="源字段"
      min-width="140"
      prop="sourceField"
      show-overflow-tooltip
    />
    <ElTableColumn label="目标资产" min-width="170" show-overflow-tooltip>
      <template #default="{ row }">
        {{ assetName(row.targetAsset) }}
      </template>
    </ElTableColumn>
    <ElTableColumn
      label="目标字段"
      min-width="140"
      prop="targetField"
      show-overflow-tooltip
    />
    <ElTableColumn label="映射类型" width="110">
      <template #default="{ row }">
        <ElTag effect="plain" size="small">
          {{ row.mappingTypeLabel || '-' }}
        </ElTag>
      </template>
    </ElTableColumn>
    <ElTableColumn label="置信度" width="100">
      <template #default="{ row }">
        <ElTag :type="confidenceType(row.confidence)" effect="plain" size="small">
          {{ row.confidence || '-' }}
        </ElTag>
      </template>
    </ElTableColumn>
    <ElTableColumn
      label="步骤"
      min-width="150"
      prop="stepName"
      show-overflow-tooltip
    />
    <ElTableColumn
      label="步骤类型"
      min-width="120"
      prop="stepType"
      show-overflow-tooltip
    />
    <ElTableColumn
      label="表达式/配置"
      min-width="180"
      prop="expression"
      show-overflow-tooltip
    />
  </ElTable>
</template>
