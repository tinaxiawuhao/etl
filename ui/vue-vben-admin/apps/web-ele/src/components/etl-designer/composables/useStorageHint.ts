import type { Ref } from 'vue';

import { computed } from 'vue';

/**
 * 文件输出组件的存储路径提示
 *
 * 根据 shellContext（projectId / parentId / shellId）计算文件将被写入的目录前缀，
 * 在文件名输入框下方展示给用户。
 *
 * 后端实际路径：{attachment.dir}/{projectId}/{parentId}/{shellId}/{cellId}/{filename}
 * 前端提示到 shellId 级别即可（cellId 由运行时动态生成）。
 */
export function useStorageHint(
  shellContext: Ref<{ id?: number; parentId?: number; projectId?: number } | undefined>,
) {
  return computed(() => {
    const ctx = shellContext.value;
    if (!ctx?.projectId) return '';
    const parts = [
      '${attachment.dir}',
      ctx.projectId,
      ctx.parentId ?? '',
      ctx.id ?? '',
    ].filter(Boolean);
    return `${parts.join('/')}/`;
  });
}
