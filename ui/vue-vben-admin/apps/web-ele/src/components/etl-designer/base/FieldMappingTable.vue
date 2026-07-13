<script lang="ts" setup>
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
} from 'element-plus';

interface ColumnDef {
  field: string;
  title: string;
  /** 编辑类型：input(默认) | number | select */
  editType?: 'input' | 'number' | 'select';
  /** select 类型的选项 */
  options?: Array<{ label: string; value: string }>;
  width?: number | string;
}

interface Props {
  columns: ColumnDef[];
  rows: Array<Record<string, any>>;
  title?: string;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  addRow: [];
  removeRow: [index: number];
  updateRow: [index: number, field: string, value: any];
}>();
</script>

<template>
  <div class="field-mapping-table">
    <div v-if="props.title" class="mb-2 flex items-center justify-between">
      <span class="text-sm font-medium">{{ props.title }}</span>
      <ElButton size="small" type="primary" @click="emit('addRow')">
        <IconifyIcon class="mr-1" icon="lucide:plus" />
        添加
      </ElButton>
    </div>
    <div v-else class="mb-2 flex justify-end">
      <ElButton size="small" type="primary" @click="emit('addRow')">
        <IconifyIcon class="mr-1" icon="lucide:plus" />
        添加
      </ElButton>
    </div>

    <ElTable
      :data="props.rows"
      border
      class="w-full"
      max-height="400"
      stripe
    >
      <ElTableColumn
        v-for="col in props.columns"
        :key="col.field"
        :label="col.title"
        :prop="col.field"
        :width="col.width"
      >
        <template #default="{ row, $index }">
          <template v-if="col.editType === 'select'">
            <ElSelect
              :model-value="row[col.field]"
              class="w-full"
              size="small"
              @update:model-value="
                (v: string) => emit('updateRow', $index, col.field, v)
              "
            >
              <ElOption
                v-for="opt in col.options"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </template>
          <template v-else-if="col.editType === 'number'">
            <ElInputNumber
              :model-value="row[col.field]"
              controls-position="right"
              size="small"
              @update:model-value="
                (v: number | undefined) =>
                  emit('updateRow', $index, col.field, v ?? 0)
              "
            />
          </template>
          <template v-else>
            <ElInput
              :model-value="row[col.field]"
              size="small"
              @update:model-value="
                (v: string) => emit('updateRow', $index, col.field, v)
              "
            />
          </template>
        </template>
      </ElTableColumn>
      <ElTableColumn label="操作" width="70">
        <template #default="{ $index }">
          <ElButton
            link
            size="small"
            type="danger"
            @click="emit('removeRow', $index)"
          >
            删除
          </ElButton>
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
