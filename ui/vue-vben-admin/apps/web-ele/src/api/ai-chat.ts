import type {
  AiChatRequest,
  AiHistoryItem,
  AiMessage,
  AiNodeChatContext,
  AiSession,
} from '#/components/ai-chat/types';

import { requestClient } from '#/api/request';

export function fetchOrCreateAiSessionApi(shellId: number) {
  return requestClient.get<AiSession>(`/ai/sessions/shell/${shellId}`);
}

export function fetchOrCreateAiNodeSessionApi(
  shellId: number,
  context: AiNodeChatContext,
) {
  return requestClient.get<AiSession>(`/ai/sessions/shell/${shellId}/node`, {
    params: {
      componentKey: context.nodeId,
      componentName: context.title,
      componentType: context.componentType,
    },
  });
}

export function fetchAiMessagesApi(sessionId: number) {
  return requestClient.get<AiMessage[]>(
    `/ai/sessions/${sessionId}/messages`,
  );
}

export function fetchAiHistoryApi() {
  return requestClient.get<AiHistoryItem[]>('/ai/sessions/history');
}

export function clearAiSessionApi(sessionId: number) {
  return requestClient.post<AiSession>(`/ai/sessions/${sessionId}/clear`);
}

export function interruptAiChatApi(
  sessionId: number,
  data: { partialContent?: string; requestId: string },
) {
  return requestClient.post(`/ai/sessions/${sessionId}/interrupt`, data);
}

export function markAiMessageAppliedApi(
  sessionId: number,
  messageId: number,
) {
  return requestClient.post(
    `/ai/sessions/${sessionId}/messages/${messageId}/applied`,
  );
}

export function createAiChatRequest(
  apiUrl: string,
  token: string | undefined,
  data: AiChatRequest,
  signal: AbortSignal,
) {
  return fetch(`${apiUrl}/ai/chat`, {
    body: JSON.stringify(data),
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    method: 'POST',
    signal,
  });
}

export function saveNodeFormContextApi(
  sessionId: number,
  data: {
    form: Record<string, unknown>;
    message?: string;
    requestId?: string;
  },
) {
  return requestClient.post<{ updated: boolean }>(
    `/ai/node/${sessionId}/form-saved`,
    data,
  );
}
