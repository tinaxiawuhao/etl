import type { KettleOptionKey } from '#/api/kettle-options';

import { computed } from 'vue';

import { useKettleOptionStore } from '#/store/kettle-options';

export function useKettleOptions(key: KettleOptionKey) {
  const store = useKettleOptionStore();

  return {
    error: computed(() => store.error),
    loading: computed(() => store.loading),
    options: computed(() => store.getOptions(key)),
    ready: computed(() => store.initialized),
    values: computed(() => store.getOptions(key).map((item) => item.value)),
  };
}
