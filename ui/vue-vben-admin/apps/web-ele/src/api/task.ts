import { requestClient } from '#/api/request';

export interface PageResult<T> {
  items: T[];
  total: number;
}

export interface TaskQuery {
  pageNo?: number;
  pageSize?: number;
  payload?: string;
}

export interface TaskDependencyShell {
  category?: string;
  id: number;
  name?: string;
  shellId?: number;
}

export interface BatchTask {
  cron?: string;
  dependencyShells?: TaskDependencyShell[];
  description?: string;
  id: number;
  misfire?: number;
  name?: string;
  nextFireTime?: string;
  previousFireTime?: string;
  projectId?: number;
  startTime?: string;
  state?: string;
}

export interface StreamingTask {
  dependencyShells?: TaskDependencyShell[];
  id: number;
  instanceId?: string;
  name?: string;
  projectId?: number;
  runningProcessId?: number;
  shellId?: number;
  shellPublishId?: number;
  startTime?: string;
  state?: string;
}

export interface RunningProcess {
  category?: string;
  createTime?: string;
  id: number;
  instanceId?: string;
  instanceName?: string;
  owner?: string;
  prod?: string;
  shellId?: number;
  shellPublishId?: number;
}

export interface RunningProcessShutdownResult {
  message?: string;
  status?: string;
}

export interface TaskHistoryQuery {
  beginTime?: string;
  endTime?: string;
  pageNo?: number;
  pageSize?: number;
  shellPublishId: number;
}

export interface BatchTaskHistory {
  beginTime?: string;
  endTime?: string;
  id: number;
  logChannelId?: string;
  shellPublishId?: number;
  status?: string;
}

export interface ModifyBatchTaskPayload {
  cron: string;
  misfire: number;
}

export function fetchBatchTasksApi(data: TaskQuery) {
  return requestClient.post<PageResult<BatchTask>>('/task/batches', data);
}

export function fetchStreamingTasksApi(data: TaskQuery) {
  return requestClient.post<PageResult<StreamingTask>>('/task/streaming', data);
}

export function fetchRunningProcessesApi(data: TaskQuery) {
  return requestClient.post<PageResult<RunningProcess>>('/process/running', data);
}

export function fetchBatchTaskHistoryApi(data: TaskHistoryQuery) {
  return requestClient.post<PageResult<BatchTaskHistory>>(
    '/task/batch/history',
    data,
  );
}

export function fetchBatchTaskLogApi(taskHistoryId: number) {
  return requestClient.get<string>(`/task/batch/logs/${taskHistoryId}`);
}

export function fetchStreamingTaskHistoryApi(data: TaskHistoryQuery) {
  return requestClient.post<PageResult<BatchTaskHistory>>(
    '/task/streaming/history',
    data,
  );
}

export function fetchStreamingTaskLogApi(taskHistoryId: number) {
  return requestClient.get<string>(`/task/streaming/logs/${taskHistoryId}`);
}

export function pauseBatchTaskApi(shellPublishId: number) {
  return requestClient.post('/task/pause', { id: shellPublishId });
}

export function resumeBatchTaskApi(shellPublishId: number) {
  return requestClient.post('/task/resume', { id: shellPublishId });
}

export function stopBatchTaskApi(shellPublishId: number) {
  return requestClient.post('/task/stop', { id: shellPublishId });
}

export function stopStreamingTaskApi(shellPublishId: number) {
  return requestClient.post('/task/streaming/stop', { id: shellPublishId });
}

export function shutdownRunningProcessApi(runningProcessId: number) {
  return requestClient.post<RunningProcessShutdownResult>('/process/shutdown', {
    id: runningProcessId,
  });
}

export function modifyBatchTaskApi(
  shellPublishId: number,
  data: ModifyBatchTaskPayload,
) {
  return requestClient.post('/task/modify', {
    id: shellPublishId,
    ...data,
  });
}
