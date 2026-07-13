<script lang="ts" setup>
import type { AiHistoryItem } from './types';

defineProps<{ items: AiHistoryItem[] }>();
defineEmits<{ open: [item: AiHistoryItem] }>();
</script>

<template>
  <div class="flex max-h-56 flex-col gap-1 overflow-auto p-2">
    <button
      v-for="item in items"
      :key="item.sessionId"
      :data-shell-id="item.shellId"
      :disabled="item.accessStatus !== 'available'"
      class="hover:bg-muted rounded-lg px-3 py-2 text-left disabled:cursor-not-allowed disabled:opacity-50"
      @click="$emit('open', item)"
    >
      <div class="truncate text-sm font-medium">{{ item.shellName }}</div>
      <div class="text-muted-foreground truncate text-xs">
        {{ item.projectName || '未知工程' }} ·
        {{ item.shellCategory === 'job' ? '作业' : '转换' }}
        <span v-if="item.accessStatus === 'deleted'"> · 已删除</span>
        <span v-else-if="item.accessStatus === 'no_permission'"> · 无权限</span>
      </div>
    </button>
  </div>
</template>
