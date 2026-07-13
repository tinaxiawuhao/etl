import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';

import AiChatHistory from './AiChatHistory.vue';

describe('AI chat history', () => {
  it('disables deleted history entries', () => {
    const wrapper = mount(AiChatHistory, {
      props: {
        items: [
          {
            accessStatus: 'deleted',
            projectId: 3,
            sessionId: 1,
            shellCategory: 'transform',
            shellId: 10,
            shellName: '转换A',
          },
        ],
      },
    });

    expect(
      wrapper.get('[data-shell-id="10"]').attributes('disabled'),
    ).toBeDefined();
  });
});
