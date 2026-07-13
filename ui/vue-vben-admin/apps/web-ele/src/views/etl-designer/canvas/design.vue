<script lang="ts" setup>
/**
 * ETL Designer — 画布设计页面
 *
 * 包装 EtlCanvas 组件，传入 shell 上下文。
 * 支持从路由 query 中读取 shell 信息，并加载画布内容。
 */
import { onMounted, ref, watch } from 'vue';
import { useRoute } from 'vue-router';

import { fetchShellApi, fetchShellContentApi } from '#/api/shell';
import EtlCanvas from '#/components/etl-designer/EtlCanvas.vue';
import { useKettleOptionStore } from '#/store';

const route = useRoute();
const kettleOptionStore = useKettleOptionStore();

const shell = ref({
  id: Number(route.query.id) || 0,
  name: (route.query.name as string) || '新建脚本',
  category: (route.query.category as string) || '2',
  parentId: Number(route.query.parentId) || 0,
  projectId: Number(route.query.projectId) || 0,
  version: 0,
});

/** 画布初始内容（从后端加载压缩 XML） */
const initialContent = ref<string>('');

onMounted(() => {
  if (!kettleOptionStore.initialized) {
    void kettleOptionStore.initialize().catch(() => undefined);
  }
});

let loadSequence = 0;
watch(
  () => Number(route.query.id) || 0,
  async (id) => {
    const sequence = ++loadSequence;
    initialContent.value = '';
    shell.value = {
      category: String(route.query.category || '2'),
      id,
      name: String(route.query.name || '新建脚本'),
      parentId: Number(route.query.parentId) || 0,
      projectId: Number(route.query.projectId) || 0,
      version: 0,
    };
    if (!id) return;
    try {
      const [detail, content] = await Promise.all([
        fetchShellApi(id),
        fetchShellContentApi(id),
      ]);
      if (sequence !== loadSequence) return;
      shell.value = {
        category: detail.category,
        id,
        name: detail.name || shell.value.name,
        parentId: detail.parentId ?? 0,
        projectId: detail.projectId ?? 0,
        version: detail.version ?? 0,
      };
      initialContent.value = content || '';
    } catch {
      if (sequence === loadSequence) initialContent.value = '';
    }
  },
  { immediate: true },
);
</script>

<template>
  <div class="flex h-[calc(100vh-80px)] flex-col overflow-hidden">
    <!-- 画布区域 -->
    <EtlCanvas :key="shell.id" :initial-content="initialContent" :shell="shell" />
  </div>
</template>
