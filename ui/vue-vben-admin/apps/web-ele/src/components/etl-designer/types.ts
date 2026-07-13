/**
 * ETL Designer — 核心类型定义
 */

// ─── 步骤节点上下文 ──────────────────────────────────────────────────────────

/** 上游/下游步骤的元信息（由画布注入） */
export interface StepNode {
  /** 步骤类型，如 'TableInputMeta' */
  type: string;
  /** 步骤标题 */
  title: string;
  /** 序列化的 form 数据（JSON 字符串） */
  form?: string;
  /** 用于 select 选项的 value */
  value?: number | string;
}

/** Shell（脚本）上下文 */
export interface ShellContext {
  category?: string;
  id?: number;
  componentId?: number;
  parentId?: number;
  projectId?: number;
}

/** 步骤表单保存时的回传结构 */
export interface StepFormResult {
  /** 是否成功关闭对话框 */
  state: boolean;
  /** 表单数据，序列化后存到 maxGraph cell */
  mxCellProperties: Record<string, any>;
}

// ─── 数据源相关 ──────────────────────────────────────────────────────────────

export interface DatasourceOption {
  category?: string;
  driver?: string;
  generic?: boolean;
  host?: string;
  id: number;
  name: string;
  port?: string;
  url?: string;
}

/** 数据库结构节点（表/列树） */
export interface StructureNode {
  info?: string;
  name: string;
  type?: string;
}

// ─── 字段映射 ────────────────────────────────────────────────────────────────

/** 通用字段映射行 */
export interface FieldMappingRow {
  [key: string]: any;
}

// ─── 步骤表单通用 Props ────────────────────────────────────────────────────

/** 所有步骤表单组件的公共 props */
export interface StepFormProps {
  /** 已保存的表单数据（从 maxGraph cell 属性读取） */
  formData?: Record<string, any>;
  /** 上游步骤列表 */
  previousSteps?: StepNode[];
  /** 下游步骤列表 */
  nextSteps?: StepNode[];
  /** Shell 上下文 */
  shellContext?: ShellContext;
}

// ─── 工具栏配置 ──────────────────────────────────────────────────────────────

export interface ToolbarItem {
  /** 图标路径 */
  icon: string;
  /** 显示名称 */
  name: string;
  /** 步骤类型（对应 component-registry 中的 key） */
  type: string;
}

export interface ToolbarCategory {
  [category: string]: ToolbarItem[];
}

export interface ToolbarConfig {
  job: ToolbarCategory;
  transform: ToolbarCategory;
}
