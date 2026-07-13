import { describe, expect, it } from 'vitest';

import fs from 'node:fs';
import path from 'node:path';

describe('Kettle option initialization contract', () => {
  it('initializes after user info and retries from the ETL canvas', () => {
    const root = path.resolve(import.meta.dirname, '..');
    const auth = fs.readFileSync(path.join(root, 'store/auth.ts'), 'utf8');
    const canvas = fs.readFileSync(
      path.join(root, 'views/etl-designer/canvas/design.vue'),
      'utf8',
    );

    expect(auth).toContain('useKettleOptionStore');
    expect(auth).toContain("role === 'ROOT' || role === 'DESIGNER'");
    expect(auth).toContain('.initialize().catch(() => undefined)');
    expect(canvas).toContain('kettleOptionStore.initialize()');
  });
});
