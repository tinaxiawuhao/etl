import { describe, expect, it } from 'vitest';

import { createSseParser } from './sse';

describe('AI SSE parser', () => {
  it('parses an event split across network chunks', () => {
    const events: unknown[] = [];
    const parser = createSseParser((event) => events.push(event));

    parser.push('data: {"type":"text","payload":{"content":"你');
    parser.push('好"}}\n\n');

    expect(events).toEqual([
      { payload: { content: '你好' }, type: 'text' },
    ]);
  });
});
