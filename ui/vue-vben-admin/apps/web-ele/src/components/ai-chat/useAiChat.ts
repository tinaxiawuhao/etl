import { useAppConfig } from '@vben/hooks';
import { useAccessStore } from '@vben/stores';

import {
  clearAiSessionApi,
  createAiChatRequest,
  fetchAiHistoryApi,
  fetchAiMessagesApi,
  fetchOrCreateAiNodeSessionApi,
  fetchOrCreateAiSessionApi,
  interruptAiChatApi,
  markAiMessageAppliedApi,
} from '#/api/ai-chat';
import { saveVersionedShellContentApi } from '#/api/shell';

import { createAiSessionManager } from './session-manager';
import { createSseParser } from './sse';

let manager: ReturnType<typeof createAiSessionManager> | undefined;

export function useAiChat() {
  if (!manager) {
    const accessStore = useAccessStore();
    const { apiURL } = useAppConfig(import.meta.env, import.meta.env.PROD);
    manager = createAiSessionManager({
      clear: clearAiSessionApi,
      getHistory: fetchAiHistoryApi,
      getMessages: fetchAiMessagesApi,
      getOrCreate: fetchOrCreateAiSessionApi,
      getOrCreateNode: fetchOrCreateAiNodeSessionApi,
      interrupt: interruptAiChatApi,
      markApplied: markAiMessageAppliedApi,
      saveCanvas: saveVersionedShellContentApi,
      async stream(request, signal, onEvent) {
        const response = await createAiChatRequest(
          apiURL,
          accessStore.accessToken ?? undefined,
          request,
          signal,
        );
        if (!response.ok) {
          throw new Error(`AI 请求失败：HTTP ${response.status}`);
        }
        const reader = response.body?.getReader();
        if (!reader) throw new Error('AI 响应为空');
        const decoder = new TextDecoder();
        const parser = createSseParser(onEvent);
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          parser.push(decoder.decode(value, { stream: true }));
        }
      },
    });
  }
  return manager;
}
