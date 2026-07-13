/**
 * ETL 画布剪贴板 — 支持跨画布 / 跨标签页复制粘贴
 *
 * 存储策略：
 * 1. 模块级变量（内存）— 同页面内跨画布实例共享
 * 2. sessionStorage     — 跨标签页、页面刷新后仍可粘贴
 */

const STORAGE_KEY = 'etl_canvas_clipboard';

export interface ClipboardVertex {
  /** 复制来源画布中的节点 ID，用于粘贴后重写表单内的节点引用 */
  originalId?: string;
  value: Record<string, string>;
  style: string;
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface ClipboardEdge {
  style: string;
  /** 源顶点在 vertices 数组中的索引 */
  sourceIndex: number;
  /** 目标顶点在 vertices 数组中的索引 */
  targetIndex: number;
}

export interface ClipboardData {
  vertices: ClipboardVertex[];
  edges: ClipboardEdge[];
}

const EMPTY_CLIPBOARD: ClipboardData = { vertices: [], edges: [] };

/** 模块级缓存，避免频繁的 JSON 序列化/反序列化 */
let memoryClipboard: ClipboardData = { ...EMPTY_CLIPBOARD };

function readFromStorage(): ClipboardData {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    if (!raw) return { ...EMPTY_CLIPBOARD };
    const parsed = JSON.parse(raw);
    // 兼容旧版纯数组格式
    if (Array.isArray(parsed)) {
      return { vertices: parsed, edges: [] };
    }
    return parsed as ClipboardData;
  } catch {
    return { ...EMPTY_CLIPBOARD };
  }
}

function writeToStorage(data: ClipboardData) {
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(data));
  } catch {
    // sessionStorage 不可用时静默降级
  }
}

export function getClipboard(): ClipboardData {
  if (memoryClipboard.vertices.length > 0) return memoryClipboard;
  const stored = readFromStorage();
  if (stored.vertices.length > 0) memoryClipboard = stored;
  return memoryClipboard;
}

export function setClipboard(data: ClipboardData) {
  memoryClipboard = data;
  writeToStorage(data);
}

export function remapClipboardReferences(
  value: unknown,
  idMapping: ReadonlyMap<string, string>,
): unknown {
  if (Array.isArray(value)) {
    return value.map((item) => remapClipboardReferences(item, idMapping));
  }
  if (value && typeof value === 'object') {
    return Object.fromEntries(
      Object.entries(value).map(([key, item]) => [
        idMapping.get(key) ?? key,
        remapClipboardReferences(item, idMapping),
      ]),
    );
  }
  if (typeof value === 'string') {
    return idMapping.get(value) ?? value;
  }
  return value;
}
