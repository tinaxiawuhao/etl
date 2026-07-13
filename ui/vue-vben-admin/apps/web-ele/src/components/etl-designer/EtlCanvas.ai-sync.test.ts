import { describe, expect, it } from 'vitest';

import fs from 'node:fs';
import path from 'node:path';

function readEtlCanvas() {
  return fs.readFileSync(
    path.resolve(import.meta.dirname, 'EtlCanvas.vue'),
    'utf8',
  );
}

describe('EtlCanvas AI session synchronization', () => {
  it('syncs the AI canvas baseline after manual canvas saves', () => {
    const source = readEtlCanvas();

    expect(source).toContain('syncCanvasSavedVersion,');
    expect(source).toContain(
      'syncCanvasSavedVersion(shellId, saved.version);',
    );
  });
});
