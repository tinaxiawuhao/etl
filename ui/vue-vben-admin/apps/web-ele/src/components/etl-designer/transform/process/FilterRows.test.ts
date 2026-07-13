import { nextTick } from 'vue';

import { mount } from '@vue/test-utils';
import { createPinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import FilterRows from './FilterRows.vue';

describe('filterRows', () => {
  it('normalizes saved empty conditions so the condition tree can render', async () => {
    const wrapper = mount(FilterRows, {
      global: {
        plugins: [createPinia()],
        stubs: {
          ElButton: true,
          ElDialog: true,
          ElFormItem: true,
          ElInput: true,
          ElInputNumber: true,
          ElOption: true,
          ElSelect: true,
          ElTree: true,
        },
      },
      props: {
        formData: {
          name: '条件过滤',
          initFlag: true,
          sendTrueTo: '4',
          sendFalseTo: '4',
          conditions: [],
        },
      },
    });

    await nextTick();
    await nextTick();

    const result = (
      wrapper.vm as unknown as { submitForm: () => any }
    ).submitForm();

    expect(result.mxCellProperties.conditions).toEqual([
      {
        id: 0,
        label: '条件列',
        header: 'root',
        expandable: true,
        children: [],
      },
    ]);
  });
});
