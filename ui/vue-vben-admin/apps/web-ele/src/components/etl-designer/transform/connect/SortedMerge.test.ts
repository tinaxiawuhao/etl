import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';

import SortedMerge from './SortedMerge.vue';

describe('SortedMergeMeta form', () => {
  it('preserves field names and ascending directions', () => {
    const wrapper = mount(SortedMerge, {
      global: {
        stubs: {
          ElButton: true,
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
          name: '排序合并',
          parameters: [
            { field: 'id', asc: 'Y' },
            { field: 'created_at', asc: 'N' },
          ],
        },
        previousSteps: [
          { value: 'left', title: '左输入', type: 'SortRowsMeta' },
          { value: 'right', title: '右输入', type: 'SortRowsMeta' },
        ],
      },
    });

    expect(
      (wrapper.vm as unknown as { submitForm: () => any }).submitForm(),
    ).toEqual({
      state: true,
      mxCellProperties: {
        name: '排序合并',
        parameters: [
          { field: 'id', asc: 'Y' },
          { field: 'created_at', asc: 'N' },
        ],
      },
    });
  });
});
