import type { StepFieldPreviewContext } from '../../composables/stepFieldContext';

import { nextTick, ref } from 'vue';

import { mount } from '@vue/test-utils';
import { createPinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { STEP_FIELD_PREVIEW_CONTEXT } from '../../composables/stepFieldContext';
import MergeJoin from './MergeJoin.vue';

function createPreviewContext(loaded: boolean): StepFieldPreviewContext {
  return {
    category: ref('2'),
    fieldsByStep: ref({}),
    loaded: ref(loaded),
    loading: ref(!loaded),
    stepId: ref('merge-join'),
  };
}

describe('mergeJoin', () => {
  it('preserves saved merge field mappings when field preview has not loaded on open', async () => {
    const wrapper = mount(MergeJoin, {
      global: {
        plugins: [createPinia()],
        provide: {
          [STEP_FIELD_PREVIEW_CONTEXT as symbol]: createPreviewContext(false),
        },
        stubs: {
          ElButton: true,
          ElDropdown: true,
          ElDropdownItem: true,
          ElDropdownMenu: true,
          ElFormItem: true,
          ElInput: true,
          ElOption: true,
          ElSelect: true,
          ElTable: true,
          ElTableColumn: true,
        },
      },
      props: {
        formData: {
          name: 'merge join',
          type: 'MergeJoin',
          distribute: true,
          fieldMappingData: [
            { target: 'id', source: 'id' },
            { target: 'name', source: 'name' },
          ],
          joinType: 'INNER',
          step1: '1',
          step2: '2',
        },
        previousSteps: [
          { value: 1, title: '步骤1', type: 'TableInput' },
          { value: 2, title: '步骤2', type: 'TableInput' },
        ],
      },
    });

    await nextTick();
    await nextTick();

    const result = (
      wrapper.vm as unknown as { submitForm: () => any }
    ).submitForm();

    expect(result.mxCellProperties.fieldMappingData).toEqual([
      { target: 'id', source: 'id' },
      { target: 'name', source: 'name' },
    ]);
  });
});
