<script lang="ts" setup>
import { onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { Bot } from '@vben/icons';

import { ElButton, ElPopover } from 'element-plus';

import { fetchAiStatusApi } from '#/api/config';

import AiChatPanel from './AiChatPanel.vue';
import { useAiChat } from './useAiChat';

defineOptions({ name: 'AiChatButton' });

const route = useRoute();
const router = useRouter();
const isOpen = ref(false);
const aiConfigured = ref(true);

const {
  activateShell,
  activeShellId,
  deactivateCanvas,
  focusCurrentCanvasConversation,
  isLoading,
} = useAiChat();

onMounted(async () => {
  try {
    const res = await fetchAiStatusApi();
    aiConfigured.value = res.configured;
  } catch {
    aiConfigured.value = false;
  }
});

function goToConfigCenter() {
  isOpen.value = false;
  router.push({ name: 'SystemConfigCenter' });
}

function currentShellId() {
  return Number(route.query.id) || 0;
}

function isCurrentCanvasRoute() {
  return route.name === 'EtlCanvas' || route.path === '/etl-design/canvas';
}

async function syncCurrentCanvasConversation(options: { forceReload?: boolean } = {}) {
  const shellId = currentShellId();
  if (!isCurrentCanvasRoute() || !shellId) {
    await deactivateCanvas();
    return;
  }
  const forceReload =
    options.forceReload && !(activeShellId.value === shellId && isLoading.value);
  await activateShell(shellId, { forceReload });
}

watch(
  () => [route.name, route.path, route.query.id] as const,
  async () => {
    await syncCurrentCanvasConversation();
  },
  { immediate: true },
);

watch(
  isOpen,
  async (open) => {
    if (!open) return;
    await syncCurrentCanvasConversation({ forceReload: true });
    focusCurrentCanvasConversation();
  },
);

</script>

<template>
  <ElPopover
    v-if="!aiConfigured"
    v-model:visible="isOpen"
    :width="320"
    placement="bottom-end"
    trigger="click"
  >
    <template #reference>
      <div class="flex-center mr-2 h-full">
        <ElButton circle class="ai-button opacity-40" size="small">
          <template #icon><Bot class="size-4" /></template>
        </ElButton>
      </div>
    </template>
    <div class="flex flex-col gap-3 p-2">
      <div class="flex items-center gap-2">
        <Bot class="text-muted-foreground size-5" />
        <span class="font-semibold">AI 助手未启用</span>
      </div>
      <p class="text-muted-foreground text-sm">
        管理员尚未配置 AI 模型的 API 密钥，无法使用 AI 设计助手。
      </p>
      <ElButton size="small" type="primary" @click="goToConfigCenter">
        前往配置中心
      </ElButton>
    </div>
  </ElPopover>

  <ElPopover
    v-else
    v-model:visible="isOpen"
    :width="480"
    placement="bottom-end"
    popper-class="ai-chat-popover"
    trigger="click"
  >
    <template #reference>
      <div class="flex-center mr-2 h-full">
        <ElButton circle class="ai-button" size="small">
          <template #icon><Bot class="size-4" /></template>
        </ElButton>
      </div>
    </template>

    <AiChatPanel/>
  </ElPopover>
</template>

<style scoped>
:deep(.ai-button) {
  color: hsl(var(--foreground));
  background: transparent;
  border: none;
}
</style>

<style>
.ai-chat-popover {
  padding: 0 !important;
  height: 50vh;
  max-height: 85vh;
  overflow: hidden;
}
</style>
