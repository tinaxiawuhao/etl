import type { Ref } from 'vue';

import { computed } from 'vue';

import type { StepNode } from '../types';

import { FORBIDDEN_NEXT_STEP_PARALLEL } from '../constants';

/**
 * 并行数禁用检查 composable
 *
 * 替代原项目中 50 个组件重复的 FORBIDDEN_NEXT_STEP_PARALLEL 检查。
 * 当上游第一步是禁止类型时，返回 true 表示应禁用并行数输入。
 */
export function useParallelCheck(
  previousSteps: Ref<StepNode[] | undefined>,
) {
  const forbiddenParallel = computed(() => {
    const steps = previousSteps.value;
    if (!steps || steps.length === 0) return false;
    const firstStep = steps[0];
    return firstStep?.type
      ? (FORBIDDEN_NEXT_STEP_PARALLEL as readonly string[]).includes(
          firstStep.type,
        )
      : false;
  });

  return { forbiddenParallel };
}
