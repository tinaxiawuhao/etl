import type { InjectionKey, Ref } from 'vue';

import { inject } from 'vue';

export interface StepFieldPreview {
  error: null | string;
  fieldConflicts?: string[];
  inputFields: string[];
  outputFields: string[];
}

export type StepFieldsById = Record<string, StepFieldPreview>;

export interface StepFieldPreviewContext {
  category: Ref<string>;
  fieldsByStep: Ref<StepFieldsById>;
  loaded: Ref<boolean>;
  loading: Ref<boolean>;
  stepId: Ref<number | string>;
}

export const STEP_FIELD_PREVIEW_CONTEXT: InjectionKey<StepFieldPreviewContext> =
  Symbol('STEP_FIELD_PREVIEW_CONTEXT');

export function useStepFieldPreviewContext() {
  return inject(STEP_FIELD_PREVIEW_CONTEXT, undefined);
}
