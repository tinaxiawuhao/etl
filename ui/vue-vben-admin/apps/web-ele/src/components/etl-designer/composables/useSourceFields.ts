import type { Ref } from 'vue';

import { computed } from 'vue';

import type { StepNode } from '../types';

import { useStepFieldPreviewContext } from './stepFieldContext';
import type { StepFieldPreviewContext } from './stepFieldContext';

/** 用于 select 选项的上游步骤 */
export interface PreviousStepOption {
  label: string;
  value: number | string;
}

export function resolveSourceFields(
  fieldPreview: StepFieldPreviewContext | undefined,
): string[] {
  const stepId = fieldPreview?.stepId.value;
  const preview =
    stepId === undefined || stepId === ''
      ? undefined
      : fieldPreview?.fieldsByStep.value[String(stepId)];
  if (fieldPreview?.loaded.value && preview && !preview.error) {
    return preview.inputFields;
  }
  return [];
}

/**
 * 解析当前步骤的上游字段冲突列表。
 * 优先使用服务端返回的 fieldConflicts;若服务端未返回,则回退到前端基于 inputFields 的去重比对。
 */
export function resolveFieldConflicts(
  fieldPreview: StepFieldPreviewContext | undefined,
): string[] {
  const stepId = fieldPreview?.stepId.value;
  const preview =
    stepId === undefined || stepId === ''
      ? undefined
      : fieldPreview?.fieldsByStep.value[String(stepId)];
  if (!preview) return [];
  if (preview.fieldConflicts && preview.fieldConflicts.length > 0) {
    return preview.fieldConflicts;
  }
  const fields = preview.inputFields ?? [];
  if (fields.length < 2) return [];
  const seen = new Set<string>();
  const conflicts = new Set<string>();
  for (const field of fields) {
    if (!field) continue;
    if (!seen.add(field)) {
      conflicts.add(field);
    }
  }
  return Array.from(conflicts);
}

/**
 * 上游字段收集 composable
 *
 * 字段来自 Kettle 字段预览接口；previousSteps 仅用于步骤选项。
 */
export function useSourceFields(
  previousSteps: Ref<StepNode[] | undefined>,
) {
  const fieldPreview = useStepFieldPreviewContext();

  /** 上游步骤选项（用于 select 下拉框） */
  const previousStepOptions = computed<PreviousStepOption[]>(() => {
    const steps = previousSteps.value;
    if (!steps) return [];
    return steps.map((step) => ({
      label: step.title,
      value: step.value ?? step.title,
    }));
  });

  const sourceFields = computed(() => {
    return resolveSourceFields(fieldPreview);
  });

  /** 上游字段重名冲突列表(服务端权威返回,前端兜底) */
  const fieldConflicts = computed(() => resolveFieldConflicts(fieldPreview));

  const duplicateDetected = computed(() => fieldConflicts.value.length > 0);

  return {
    duplicateDetected,
    fieldConflicts,
    previousStepOptions,
    sourceFields,
  };
}
