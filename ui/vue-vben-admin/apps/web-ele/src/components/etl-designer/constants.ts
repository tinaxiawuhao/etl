/**
 * ETL Designer — 集中管理的共享常量
 *
 * 原项目中这些常量散落在 75 个组件文件中，
 * 现在统一集中到这里，所有组件按需引用。
 */

// ─── 禁止设置并行的步骤类型 ──────────────────────────────────────────────────

/** 当上游第一步是这些类型时，当前步骤禁止修改并行数 */
export const FORBIDDEN_NEXT_STEP_PARALLEL = ['SwitchCaseMeta'] as const;

// ─── 忽略重复字段警告的步骤类型 ──────────────────────────────────────────────

/** 这些步骤类型在收集上游字段时不触发重复字段警告 */
export const IGNORE_REPEAT_WARNING_META = [
  'SetValueFieldMeta',
  'SortRowsMeta',
] as const;

// ─── 空值替换选项 ────────────────────────────────────────────────────────────

export const EMPTY_VALUE_OPTIONS = ['Y', 'N'] as const;

// ─── 数据库元数据类型 ────────────────────────────────────────────────────────

export const METADATA_CATEGORIES: Record<string, string[]> = {
  mysql: [
    'int',
    'bigint',
    'varchar',
    'date',
    'datetime',
    'time',
    'decimal',
    'float',
    'double',
  ],
  oracle: [
    'varchar2',
    'number',
    'integer',
    'long',
    'float',
    'date',
    'timestamp',
  ],
};

/** 哪些数据库类型的列长度字段可用 */
export const COLUMN_LENGTH_ENABLED: Record<string, boolean> = {
  bigint: false,
  date: true,
  datetime: true,
  decimal: false,
  double: false,
  float: false,
  int: true,
  integer: false,
  long: false,
  number: false,
  time: true,
  timestamp: true,
  varchar: false,
  varchar2: false,
};

/** 哪些数据库类型的小数位字段可用 */
export const COLUMN_DECIMAL_ENABLED: Record<string, boolean> = {
  bigint: true,
  date: true,
  datetime: true,
  decimal: false,
  double: true,
  float: true,
  int: true,
  number: false,
  time: true,
  varchar: true,
};

// ─── 默认并行数 ──────────────────────────────────────────────────────────────

export const DEFAULT_PARALLEL = 1;
export const MIN_PARALLEL = 1;
export const MAX_PARALLEL = 100;
