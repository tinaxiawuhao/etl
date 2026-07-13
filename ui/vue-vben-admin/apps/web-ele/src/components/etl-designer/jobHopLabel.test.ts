import { describe, expect, it } from 'vitest';

import {
  createJobHopLabel,
  readJobHopCondition,
  readJobParallel,
} from './jobHopLabel';

describe('createJobHopLabel', () => {
  it('keeps the condition symbol and appends the parallel hop image', () => {
    const label = createJobHopLabel(1, true);

    expect(label).toBeInstanceOf(HTMLElement);
    expect((label as HTMLElement).textContent).toContain('✔');
    expect((label as HTMLElement).querySelector('img')?.getAttribute('src')).toBe(
      '/images/etl/parallel-hop.svg',
    );
  });

  it('returns only the condition symbol when parallel execution is disabled', () => {
    expect(createJobHopLabel(2, false)).toBe('✘');
  });

  it('reads the source parallel flag and target condition', () => {
    const source = {
      getAttribute(name: string) {
        if (name === 'form') return '{"parallel":true}';
        if (name === 'link') return '{"target-id":1}';
        return '';
      },
    } as mxCell;
    const target = { id: 'target-id' } as mxCell;

    expect(readJobParallel(source)).toBe(true);
    expect(readJobHopCondition(source, target)).toBe(1);
  });
});
