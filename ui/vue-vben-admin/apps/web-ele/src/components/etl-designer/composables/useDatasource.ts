import type { DatasourceOption, ShellContext } from '../types';

import type { Ref } from 'vue';
import { onMounted, ref, watch } from 'vue';

import { requestClient } from '#/api/request';

/**
 * 数据源加载 composable
 *
 * 替代原项目中 11 个数据库相关组件重复的数据源加载逻辑。
 * 根据 shellContext.projectId 获取当前项目下的数据源列表。
 */
export function useDatasource(shellContext: Ref<ShellContext | undefined>) {
  const datasourceOptions = ref<DatasourceOption[]>([]);
  const loading = ref(false);

  async function loadDatasources() {
    const ctx = shellContext.value;
    if (!ctx?.projectId) return;
    loading.value = true;
    try {
      const list = await requestClient.post<DatasourceOption[]>(
        '/datasourceList',
        { projectId: ctx.projectId },
      );
      datasourceOptions.value = list;
    } catch {
      // 加载失败保持空列表，不影响组件渲染
    } finally {
      loading.value = false;
    }
  }

  let watcherStop: undefined | (() => void);

  onMounted(() => {
    watcherStop = watch(
      () => shellContext.value?.projectId,
      (projectId) => {
        if (projectId != null) {
          loadDatasources();
        }
      },
      { immediate: true },
    );
  });

  return {
    datasourceOptions,
    datasourceLoading: loading,
    loadDatasources,
  };
}
