/**
 * ETL Designer — Shell（脚本/目录）API 服务
 *
 * 对应旧框架 ShellService.js，接口格式完全兼容后端。
 */
import { requestClient } from '#/api/request';

// ─── 类型定义 ────────────────────────────────────────────────────────────────

/**
 * Shell 数据模型
 * - category: '0' = 目录, '1' = Job(kjb), '2' = Transform(ktr)
 */
export interface Shell {
  category: string;
  content?: string;
  creator?: string;
  createTime?: string;
  description?: string;
  executable?: boolean;
  id?: number;
  name?: string;
  parentId?: number | null;
  projectId?: number;
  streaming?: string;
  version?: number;
  xml?: string;
}

export interface ShellSaveForm {
  category: string;
  description?: string;
  id?: number;
  name?: string;
  parentId?: number | null;
  projectId?: number;
}

export interface ShellContentForm {
  content: string;
  id: number;
}

export interface VersionedShellContentForm extends ShellContentForm {
  version: number;
}

// ─── 查询 ────────────────────────────────────────────────────────────────────

/** 获取项目下的顶级 Shell 列表 */
export function fetchShellsByProjectApi(projectId: number | string) {
  return requestClient.get<Shell[]>(`/shells/${projectId}`);
}

/** 获取指定父目录下的 Shell 列表 */
export function fetchShellsByParentApi(
  projectId: number | string,
  parentId: number | string,
) {
  return requestClient.get<Shell[]>(`/shells/${projectId}/${parentId}`);
}

/** 获取单个 Shell 详情 */
export function fetchShellApi(id: number | string) {
  return requestClient.get<Shell>(`/shell/${id}`);
}

/** 获取 Shell 的画布内容（压缩 XML） */
export function fetchShellContentApi(id: number | string) {
  return requestClient.get<string>(`/shell/content/${id}`);
}

// ─── 写入 ────────────────────────────────────────────────────────────────────

/** 新增/修改 Shell */
export function saveShellApi(data: ShellSaveForm) {
  return requestClient.post<Shell>('/shell', data);
}

/** 删除 Shell */
export function deleteShellApi(id: number | string) {
  return requestClient.delete(`/shell/${id}`);
}

/** 保存 Shell 画布内容 */
export function saveShellContentApi(data: ShellContentForm) {
  return requestClient.post<Shell>('/shell/content', data);
}

/** 使用乐观锁保存 AI 修改后的画布内容 */
export function saveVersionedShellContentApi(data: VersionedShellContentForm) {
  return requestClient.post<Shell>('/shell/content/versioned', data);
}

/** 移动 Shell 列表到目标目录 */
export function moveShellsApi(
  targetParentId: number | string,
  shells: Array<{ id: number }>,
) {
  return requestClient.post(`/moveShells/${targetParentId}`, shells);
}

// ─── 发布 ────────────────────────────────────────────────────────────────────

/** 发布记录 VO */
export interface ShellPublish {
  id: number;
  name?: string;
  description?: string;
  prod?: string;
  reference?: string;
  shell?: Shell;
  shellId?: number;
  streaming?: string;
  taskId?: string;
  deployTime?: string;
  createTime: string;
  creator?: string;
}

/** 分页响应 */
export interface PageResult<T> {
  items: T[];
  total: number;
}

/** 发布 Shell（需先保存） */
export function publishShellApi(data: { id: number; payload: string }) {
  return requestClient.post('/shell/publish', data);
}

/** 查询发布历史（分页） */
export function fetchShellPublishesApi(data: {
  id: number;
  pageNo: number;
  pageSize: number;
}) {
  return requestClient.post<PageResult<ShellPublish>>('/publishes', data);
}

/** 获取某个发布版本的画布内容（用于回滚） */
export function fetchShellPublishContentApi(publishId: number) {
  return requestClient.get<string>(`/publish/content/${publishId}`);
}

/** 查询发布版本依赖的发布快照 */
export function fetchShellPublishReferencesApi(data: { id: number }) {
  return requestClient.post<ShellPublish[]>('/references', data);
}

/** 部署指定发布版本 */
export function deployShellPublishApi(data: {
  cron?: string;
  id: number;
  misfire?: number;
}) {
  return requestClient.post<ShellPublish>('/deploy', data);
}

// ─── 运行/调试 ───────────────────────────────────────────────────────────────

/** 运行参数 */
export interface ExecuteParams {
  /** Shell ID */
  id: number;
  /** Shell 名称 */
  name: string;
  /** Shell 类别 ('1'=Job, '2'=Transform) */
  category: string;
  /** 压缩后的画布 XML 内容 */
  content: string;
}

/** 执行 Shell（运行/调试） */
export function executeShellApi(
  uuid: string,
  data: ExecuteParams,
  config?: { signal?: AbortSignal },
) {
  return requestClient.post(`/design/execute/${uuid}`, data, config);
}

/** 停止正在运行的 Shell */
export function stopShellApi(data: { id: number; payload: string }) {
  return requestClient.post('/design/stop', data);
}

/** 获取执行日志 */
export function fetchShellLogApi(uuid: string) {
  return requestClient.get<string>(`/design/log/${uuid}`);
}
