import type { Ref } from 'vue';

import { computed, ref } from 'vue';

import type { StructureNode } from '../types';

import { requestClient } from '#/api/request';

/** 树节点（用于 ElTree 展示） */
export interface TableTreeNode {
  children?: TableTreeNode[];
  id: string;
  isLeaf?: boolean;
  label: string;
}

/**
 * 数据库表浏览器 composable
 *
 * 替代原项目中约 10 个组件重复的 loadTables / loadColumns / selectTables 逻辑。
 * 提供数据库结构树、列加载、表选择后生成 SQL 等功能。
 */
export function useTableBrowser(
  datasourceId: Ref<number | undefined>,
) {
  const tables = ref<TableTreeNode[]>([]);
  const loading = ref(false);
  const tableTreeKey = computed(
    () => `table-browser-${datasourceId.value ?? 'empty'}`,
  );

  /** 加载指定数据源的表列表 */
  async function loadTables(): Promise<TableTreeNode[]> {
    if (!datasourceId.value) {
      throw new Error('请先选择数据源');
    }
    loading.value = true;
    try {
      const result = await requestClient.post<StructureNode[]>('/structure', {
        category: 'db',
        datasourceId: datasourceId.value,
      });
      const nodes: TableTreeNode[] = result.map((item) => ({
        id: `t_${item.name}`,
        isLeaf: false,
        label: item.name,
      }));
      tables.value = nodes;
      return nodes;
    } finally {
      loading.value = false;
    }
  }

  /** 加载指定表的列信息 */
  async function loadColumns(
    tableName: string,
  ): Promise<TableTreeNode[]> {
    if (!datasourceId.value) return [];
    loading.value = true;
    try {
      const result = await requestClient.post<StructureNode[]>('/structure', {
        category: 'table',
        datasourceId: datasourceId.value,
        name: tableName,
      });
      return result.map((item) => ({
        id: `c_${item.name}`,
        isLeaf: true,
        label: `${item.name}【${item.info || ''}】`,
      }));
    } finally {
      loading.value = false;
    }
  }

  /** 根据表名生成 SELECT SQL */
  async function generateSelectSql(
    tableName: string,
  ): Promise<string> {
    if (!datasourceId.value) return '';
    loading.value = true;
    try {
      const result = await requestClient.post<StructureNode[]>('/structure', {
        category: 'table',
        datasourceId: datasourceId.value,
        name: tableName,
      });
      const columns = result.map((item) => item.name);
      // 空列时使用 SELECT *，避免生成无效 SQL
      if (columns.length === 0) {
        return `SELECT *\nFROM\n${tableName}`;
      }
      return `SELECT \n  ${columns.join('\n, ')}\nFROM\n${tableName}`;
    } finally {
      loading.value = false;
    }
  }

  /** 预览 SQL 查询结果 */
  async function previewSql(sql: string) {
    if (!datasourceId.value) return { columns: [], rows: [] };
    loading.value = true;
    try {
      const result = await requestClient.post<{
        headers: string[];
        records: Array<Record<string, any>>;
      }>('/preview', {
        datasourceId: datasourceId.value,
        sql,
      });
      return {
        columns: result.headers,
        rows: result.records,
      };
    } finally {
      loading.value = false;
    }
  }

  /** 获取 SQL 查询的字段列表 */
  async function fetchSqlFields(sql: string): Promise<string[]> {
    if (!datasourceId.value) return [];
    try {
      return await requestClient.post<string[]>('/fields', {
        datasourceId: datasourceId.value,
        sql,
      });
    } catch {
      return [];
    }
  }

  return {
    fetchSqlFields,
    generateSelectSql,
    loadColumns,
    loadTables,
    previewSql,
    tableLoading: loading,
    tableTreeKey,
    tables,
  };
}
