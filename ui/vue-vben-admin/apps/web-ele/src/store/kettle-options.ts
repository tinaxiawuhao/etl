import type {
  KettleOption,
  KettleOptionCatalog,
  KettleOptionKey,
} from '#/api/kettle-options';

import { ref } from 'vue';

import { defineStore } from 'pinia';

import { fetchKettleOptionsApi } from '#/api/kettle-options';

type LoadedKettleOptions = Partial<Record<KettleOptionKey, KettleOption[]>>;

export const useKettleOptionStore = defineStore('kettle-options', () => {
  const options = ref<LoadedKettleOptions>({});
  const initialized = ref(false);
  const loading = ref(false);
  const error = ref<null | string>(null);
  let pendingRequest: null | Promise<void> = null;
  let generation = 0;

  function initialize(force = false): Promise<void> {
    if (initialized.value && !force) {
      return Promise.resolve();
    }
    if (pendingRequest) {
      return pendingRequest;
    }

    loading.value = true;
    error.value = null;
    const requestGeneration = generation;
    const request: Promise<void> = fetchKettleOptionsApi()
      .then((catalog: KettleOptionCatalog) => {
        if (requestGeneration !== generation) {
          return;
        }
        options.value = catalog;
        initialized.value = true;
      })
      .catch((cause: unknown) => {
        if (requestGeneration === generation) {
          error.value =
            cause instanceof Error ? cause.message : 'Kettle 选项加载失败';
        }
        throw cause;
      })
      .finally(() => {
        if (pendingRequest === request) {
          loading.value = false;
          pendingRequest = null;
        }
      });
    pendingRequest = request;
    return pendingRequest;
  }

  function getOptions(key: KettleOptionKey): KettleOption[] {
    return options.value[key] ?? [];
  }

  function $reset() {
    generation++;
    options.value = {};
    initialized.value = false;
    loading.value = false;
    error.value = null;
    pendingRequest = null;
  }

  return {
    $reset,
    error,
    getOptions,
    initialize,
    initialized,
    loading,
    options,
  };
});
