/**
 * 系统配置中心 API
 */
import { requestClient } from '#/api/request';

export interface SysConfigItem {
  id?: number;
  configKey: string;
  configValue: string;
  name: string;
  description: string;
  status: string;
  modifyTime?: string;
}

export function listSysConfigsApi() {
  return requestClient.get<SysConfigItem[]>('/sys/configs');
}

export function saveSysConfigApi(data: SysConfigItem) {
  return requestClient.post('/sys/configs', data);
}

export function deleteSysConfigApi(id: number) {
  return requestClient.delete(`/sys/configs/${id}`);
}

export function evictSysConfigCacheApi() {
  return requestClient.post('/sys/configs/evict-cache');
}

export function fetchAiStatusApi() {
  return requestClient.get<{ configured: boolean }>('/sys/configs/ai/status');
}
