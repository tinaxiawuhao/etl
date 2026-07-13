import { describe, expect, it } from 'vitest';

import { assertCanvasTarget } from './session-manager';

describe('AI canvas target guard', () => {
  it('rejects applying A command while B route is active', () => {
    expect(() =>
      assertCanvasTarget({
        activeShellId: 11,
        bindingShellId: 11,
        commandShellId: 10,
        sessionShellId: 11,
      }),
    ).toThrow('AI 指令目标与当前画布不一致');
  });
});
