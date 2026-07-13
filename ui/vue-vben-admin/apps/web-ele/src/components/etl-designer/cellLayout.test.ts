import { describe, expect, it } from 'vitest';

import { findAvailableCellPosition, resolveCellPosition } from './cellLayout';

describe('cell layout collision fallback', () => {
  it('keeps a requested position when it does not collide', () => {
    expect(
      findAvailableCellPosition(
        { height: 45, width: 45, x: 300, y: 120 },
        [{ height: 45, width: 45, x: 120, y: 120 }],
      ),
    ).toEqual({ x: 300, y: 120 });
  });

  it('drifts to the next horizontal slot when a position is occupied', () => {
    expect(
      findAvailableCellPosition(
        { height: 45, width: 45, x: 120, y: 120 },
        [{ height: 45, width: 45, x: 120, y: 120 }],
      ),
    ).toEqual({ x: 300, y: 120 });
  });

  it('wraps to a lower row after five occupied slots', () => {
    const occupied = [120, 300, 480, 660, 840].map((x) => ({
      height: 45,
      width: 45,
      x,
      y: 120,
    }));

    expect(
      findAvailableCellPosition(
        { height: 45, width: 45, x: 120, y: 120 },
        occupied,
      ),
    ).toEqual({ x: 120, y: 260 });
  });

  it('searches from the provided grid index when drifting', () => {
    expect(
      findAvailableCellPosition(
        { height: 45, width: 45, x: 120, y: 120 },
        [{ height: 45, width: 45, x: 120, y: 120 }],
        3,
      ),
    ).toEqual({ x: 660, y: 120 });
  });

  it('uses fallback grid coordinates when source coordinates are missing', () => {
    expect(resolveCellPosition({}, [], 2)).toEqual({ x: 480, y: 120 });
  });
});
