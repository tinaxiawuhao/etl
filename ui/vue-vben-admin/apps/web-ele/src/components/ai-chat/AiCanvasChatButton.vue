<script lang="ts" setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue';

import { Bot } from '@vben/icons';

import { ElButton, ElPopover } from 'element-plus';

import { fetchAiStatusApi } from '#/api/config';

import AiChatPanel from './AiChatPanel.vue';
import { useAiChat } from './useAiChat';

const props = defineProps<{
  shellId: number;
}>();

defineOptions({ name: 'AiCanvasChatButton' });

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

async function syncCanvasConversation(options: { forceReload?: boolean } = {}) {
  const shellId = props.shellId;
  if (!shellId) {
    await deactivateCanvas();
    return;
  }
  const forceReload =
    options.forceReload && !(activeShellId.value === shellId && isLoading.value);
  await activateShell(shellId, { forceReload });
}

watch(
  () => props.shellId,
  async () => {
    await syncCanvasConversation();
  },
  { immediate: true },
);

watch(
  isOpen,
  async (open) => {
    if (!open) return;
    await syncCanvasConversation({ forceReload: true });
    focusCurrentCanvasConversation();
  },
);

onBeforeUnmount(async () => {
  await deactivateCanvas();
});
</script>

<template>
  <ElPopover
    v-if="aiConfigured"
    v-model:visible="isOpen"
    :width="480"
    placement="bottom-end"
    popper-class="ai-chat-popover"
    trigger="click"
    :teleported="false"
  >
    <template #reference>
      <span class="inline-flex">
        <ElButton
          :type="isOpen ? 'primary' : 'default'"
          size="small"
        >
          <template #icon><Bot class="size-4" /></template>
          AI 助手
        </ElButton>
      </span>
    </template>
    <AiChatPanel />
  </ElPopover>

  <ElButton
    v-else
    disabled
    size="small"
  >
    <template #icon><Bot class="size-4" /></template>
    AI 未配置
  </ElButton>
</template>

<style>
.ai-chat-popover {
  padding: 0 !important;
  height: 50vh;
  max-height: 85vh;
  overflow: hidden;
}
</style>
