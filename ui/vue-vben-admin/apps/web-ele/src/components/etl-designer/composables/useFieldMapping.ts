import { ref } from 'vue';

/**
 * 字段映射表 CRUD composable
 *
 * 替代原项目中大量组件重复的字段映射行添加/删除逻辑。
 * 管理一个响应式的行数组，提供增删操作。
 *
 * @param createRow 创建空行的工厂函数
 */
export function useFieldMapping<T extends Record<string, any>>(
  createRow: () => T,
) {
  const rows = ref<T[]>([]) as { value: T[] };

  function addRow(): void {
    rows.value.push(createRow());
  }

  function addRows(count: number): void {
    for (let i = 0; i < count; i++) {
      rows.value.push(createRow());
    }
  }

  function removeRow(index: number): void {
    rows.value.splice(index, 1);
  }

  function clearRows(): void {
    rows.value.splice(0, rows.value.length);
  }

  function setRows(newRows: T[]): void {
    rows.value.splice(0, rows.value.length, ...newRows);
  }

  return {
    addRow,
    addRows,
    clearRows,
    removeRow,
    rows,
    setRows,
  };
}
