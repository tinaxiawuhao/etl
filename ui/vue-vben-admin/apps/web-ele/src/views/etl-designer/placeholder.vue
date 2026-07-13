<script lang="ts" setup>
import { computed } from 'vue';
import { useRoute } from 'vue-router';

const route = useRoute();

const title = computed(() => String(route.meta.title || 'ETL Designer'));
</script>

<template>
  <div class="p-6">
    <div
      class="border-border bg-card text-card-foreground rounded-lg border p-6 shadow-sm"
    >
      <div class="text-lg font-semibold">{{ title }}</div>
      <div class="text-muted-foreground mt-2 text-sm">
        当前菜单路由已迁入 Vue Vben Admin，页面功能将在后续步骤逐个迁移。
      </div>
    </div>
  </div>
</template>
