import type { Ref } from 'vue';

import { nextTick, onBeforeUnmount, onMounted, reactive, watch } from 'vue';

/**
 * 表单回填 composable
 *
 * 替代原项目中 75 个组件各自重复的 mounted() 表单回填逻辑。
 * 从 props.formData（由画布从 maxGraph cell 属性读取后传入）恢复表单状态。
 *
 * @param defaultForm 表单默认值（组件自身的初始结构）
 * @param formData    由父组件通过 props 传入的已保存数据
 * @param options     可选配置：onHydrated 在回填完成后的 nextTick 调用，
 *                    可用于加载依赖数据（如表列信息）
 */

/** 模块级回填中标志：同一 tick 内只有一个组件在回填 */
let _hydrating = false;

/** 供组件 watcher 调用，判断当前是否处于表单回填阶段 */
export function isFormHydrating(): boolean {
  return _hydrating;
}

export function useFormHydration<T extends Record<string, any>>(
  defaultForm: T,
  formData?: Ref<Record<string, any> | undefined>,
  options?: { onHydrated?: () => void },
): T {
  const form = reactive({ ...defaultForm }) as T;
  let hydrated = false;
  let syncing = false;

  function releaseSyncing() {
    void nextTick(() => {
      syncing = false;
    });
  }

  onMounted(async () => {
    if (formData?.value) {
      _hydrating = true;
      syncing = true;
      hydrated = true;
      try {
        Object.assign(form, formData.value);
        await nextTick();
        options?.onHydrated?.();
      } finally {
        releaseSyncing();
        _hydrating = false;
      }
    }
  });

  if (formData) {
    watch(
      formData,
      (value) => {
        if (syncing || !value) return;
        syncing = true;
        try {
          Object.assign(form, value);
        } finally {
          releaseSyncing();
        }
      },
      { deep: true },
    );

    watch(
      form,
      (value) => {
        if (syncing) return;
        syncing = true;
        try {
          if (!formData.value) {
            formData.value = {};
          }
          Object.assign(formData.value, value);
        } finally {
          releaseSyncing();
        }
      },
      { deep: true },
    );
  }

  // 安全兜底：组件异常卸载时确保标志重置
  onBeforeUnmount(() => {
    if (hydrated && _hydrating) {
      _hydrating = false;
    }
  });

  return form;
}
