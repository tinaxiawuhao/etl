import { describe, expect, it } from 'vitest';

import { remapClipboardReferences } from './useClipboard';

describe('remapClipboardReferences', () => {
  it('remaps copied node ids in nested values and object keys', () => {
    const form = {
      headStep: '2',
      tailStep: '3',
      steps: [{ step: '2', copyNr: 0 }],
      inputStep: {
        2: true,
        3: true,
      },
      parallel: 2,
      unrelated: 'keep-me',
    };

    expect(
      remapClipboardReferences(
        form,
        new Map([
          ['2', '12'],
          ['3', '13'],
        ]),
      ),
    ).toEqual({
      headStep: '12',
      tailStep: '13',
      steps: [{ step: '12', copyNr: 0 }],
      inputStep: {
        12: true,
        13: true,
      },
      parallel: 2,
      unrelated: 'keep-me',
    });
  });
});
