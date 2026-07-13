/**
 * AI 助手 API 服务
 */
import { requestClient } from '#/api/request';

// ─── 提示词模板管理 ───────────────────────────────────────────────────

export interface PromptTemplate {
  id?: number;
  code: string;
  version?: number;
  name: string;
  content: string;
  sortOrder: number;
  status: string;
  changeNote: string;
  modifyTime?: string;
}

export function listPromptTemplatesApi() {
  return requestClient.get<PromptTemplate[]>('/ai/prompt-templates');
}

export function savePromptTemplateApi(data: PromptTemplate) {
  return requestClient.post('/ai/prompt-templates', data);
}

export function deletePromptTemplateApi(id: number) {
  return requestClient.delete(`/ai/prompt-templates/${id}`);
}

export function activatePromptTemplateApi(id: number) {
  return requestClient.post(`/ai/prompt-templates/${id}/activate`);
}

export function evictPromptCacheApi() {
  return requestClient.post('/ai/prompt-templates/evict-cache');
}
