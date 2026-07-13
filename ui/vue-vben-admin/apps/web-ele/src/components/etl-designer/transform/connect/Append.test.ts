import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';

import Append from './Append.vue';

const stubs = {
  ElFormItem: true,
  ElInput: true,
  ElOption: true,
  ElSelect: true,
};

describe('AppendMeta form', () => {
  it('allows a newly dropped step to save before its incoming hops exist', () => {
    const wrapper = mount(Append, {
      global: { stubs },
      props: {
        formData: {
          name: '追加流',
        },
        previousSteps: [],
      },
    });

    expect(
      (wrapper.vm as unknown as { submitForm: () => any }).submitForm(),
    ).toEqual({
      state: true,
      mxCellProperties: {
        name: '追加流',
        headStep: '',
        tailStep: '',
      },
    });
  });

  it('saves the selected front and back steps', () => {
    const wrapper = mount(Append, {
      global: { stubs },
      props: {
        formData: {
          name: '追加流',
          headStep: 'front-id',
          tailStep: 'back-id',
        },
        previousSteps: [
          { value: 'front-id', title: '前步骤', type: 'TableInputMeta' },
          { value: 'back-id', title: '后步骤', type: 'TableInputMeta' },
        ],
      },
    });

    expect(
      (wrapper.vm as unknown as { submitForm: () => any }).submitForm(),
    ).toEqual({
      state: true,
      mxCellProperties: {
        name: '追加流',
        headStep: 'front-id',
        tailStep: 'back-id',
      },
    });
  });

  it('rejects selecting the same step for front and back', () => {
    const wrapper = mount(Append, {
      global: { stubs },
      props: {
        formData: {
          name: '追加流',
          headStep: 'same-id',
          tailStep: 'same-id',
        },
        previousSteps: [
          { value: 'same-id', title: '输入步骤', type: 'TableInputMeta' },
        ],
      },
    });

    expect(
      (wrapper.vm as unknown as { submitForm: () => any }).submitForm().state,
    ).toBe(false);
  });
});
