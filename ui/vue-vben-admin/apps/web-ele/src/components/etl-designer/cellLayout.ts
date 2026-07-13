export interface CellBounds {
  height?: number;
  width?: number;
  x?: number;
  y?: number;
}

export interface CellPosition {
  x: number;
  y: number;
}

const DEFAULT_X = 120;
const DEFAULT_Y = 120;
const X_GAP = 180;
const Y_GAP = 140;
const COLUMNS = 5;
const DEFAULT_SIZE = 45;

export function resolveCellPosition(
  bounds: CellBounds,
  occupied: CellBounds[],
  index = 0,
): CellPosition {
  return findAvailableCellPosition(
    {
      height: bounds.height ?? DEFAULT_SIZE,
      width: bounds.width ?? DEFAULT_SIZE,
      x: bounds.x ?? gridX(index),
      y: bounds.y ?? gridY(index),
    },
    occupied,
    index,
  );
}

export function findAvailableCellPosition(
  requested: Required<CellBounds>,
  occupied: CellBounds[],
  startIndex = 0,
): CellPosition {
  if (!isOccupied(requested, occupied)) {
    return { x: requested.x, y: requested.y };
  }

  for (let index = Math.max(startIndex, 0); index < startIndex + 500; index++) {
    const candidate = {
      ...requested,
      x: gridX(index),
      y: gridY(index),
    };
    if (!isOccupied(candidate, occupied)) {
      return { x: candidate.x, y: candidate.y };
    }
  }

  return {
    x: requested.x + X_GAP,
    y: requested.y + Y_GAP,
  };
}

export function collectVertexBounds(graph: mxGraph, exclude?: mxCell) {
  const model = graph.getModel();
  const parent = graph.getDefaultParent();
  const count = model.getChildCount(parent);
  const bounds: CellBounds[] = [];
  for (let index = 0; index < count; index++) {
    const child = model.getChildAt(parent, index);
    if (!child?.vertex || child === exclude) continue;
    if (!child.geometry) continue;
    bounds.push({
      height: child.geometry.height ?? DEFAULT_SIZE,
      width: child.geometry.width ?? DEFAULT_SIZE,
      x: child.geometry.x ?? DEFAULT_X,
      y: child.geometry.y ?? DEFAULT_Y,
    });
  }
  return bounds;
}

export function driftCollidingVertices(graph: mxGraph) {
  const model = graph.getModel();
  const parent = graph.getDefaultParent();
  const count = model.getChildCount(parent);
  const occupied: CellBounds[] = [];
  for (let index = 0; index < count; index++) {
    const cell = model.getChildAt(parent, index);
    if (!cell?.vertex || !cell.geometry) continue;
    const geometry = cell.geometry;
    const position = resolveCellPosition(
      {
        height: geometry.height ?? DEFAULT_SIZE,
        width: geometry.width ?? DEFAULT_SIZE,
        x: geometry.x,
        y: geometry.y,
      },
      occupied,
      index,
    );
    if (position.x !== geometry.x || position.y !== geometry.y) {
      const nextGeometry = geometry.clone();
      nextGeometry.x = position.x;
      nextGeometry.y = position.y;
      model.setGeometry(cell, nextGeometry);
    }
    occupied.push({
      height: geometry.height ?? DEFAULT_SIZE,
      width: geometry.width ?? DEFAULT_SIZE,
      x: position.x,
      y: position.y,
    });
  }
}

function isOccupied(candidate: Required<CellBounds>, occupied: CellBounds[]) {
  return occupied.some((item) => intersects(candidate, {
    height: item.height ?? DEFAULT_SIZE,
    width: item.width ?? DEFAULT_SIZE,
    x: item.x ?? DEFAULT_X,
    y: item.y ?? DEFAULT_Y,
  }));
}

function intersects(a: Required<CellBounds>, b: Required<CellBounds>) {
  return a.x < b.x + b.width
    && a.x + a.width > b.x
    && a.y < b.y + b.height
    && a.y + a.height > b.y;
}

function gridX(index: number) {
  return DEFAULT_X + (Math.max(index, 0) % COLUMNS) * X_GAP;
}

function gridY(index: number) {
  return DEFAULT_Y + Math.floor(Math.max(index, 0) / COLUMNS) * Y_GAP;
}
