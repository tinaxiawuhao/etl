import type { StepNode } from './types';

interface GraphStepCell {
  id?: null | number | string;
  style?: null | string;
  getAttribute(name: string): null | string | undefined;
}

interface IncomingEdge<TCell> {
  source?: null | TCell;
}

interface OutgoingEdge<TCell> {
  target?: null | TCell;
}

function toStepNode(cell: GraphStepCell): StepNode {
  return {
    type: cell.style ?? '',
    title: cell.getAttribute('title') ?? '',
    form: cell.getAttribute('form') ?? undefined,
    value: cell.id ?? undefined,
  };
}

export function collectPreviousSteps<TCell extends GraphStepCell>(
  cell: TCell,
  getIncomingEdges: (cell: TCell) => Array<IncomingEdge<TCell>>,
): StepNode[] {
  return getIncomingEdges(cell)
    .map((edge) => edge.source)
    .filter((source): source is TCell => Boolean(source && source !== cell))
    .map(toStepNode);
}

function collectDescendants<TCell extends GraphStepCell>(
  cell: TCell,
  getOutgoingEdges: (cell: TCell) => Array<OutgoingEdge<TCell>>,
): Set<TCell> {
  const descendants = new Set<TCell>();
  const pending = [cell];

  while (pending.length > 0) {
    const current = pending.pop()!;
    for (const edge of getOutgoingEdges(current)) {
      const target = edge.target;
      if (!target || target === cell || descendants.has(target)) continue;
      descendants.add(target);
      pending.push(target);
    }
  }

  return descendants;
}

export function collectPreviousStepsForStep<TCell extends GraphStepCell>(
  stepType: string,
  cell: TCell,
  allCells: TCell[],
  getIncomingEdges: (cell: TCell) => Array<IncomingEdge<TCell>>,
  getOutgoingEdges: (cell: TCell) => Array<OutgoingEdge<TCell>>,
): StepNode[] {
  if (stepType.split(';')[0] !== 'BlockUntilStepsFinishMeta') {
    return collectPreviousSteps(cell, getIncomingEdges);
  }

  const excluded = collectDescendants(cell, getOutgoingEdges);
  excluded.add(cell);
  return allCells
    .filter((candidate) => !excluded.has(candidate))
    .map(toStepNode);
}

export function collectNextSteps<TCell extends GraphStepCell>(
  cell: TCell,
  getOutgoingEdges: (cell: TCell) => Array<OutgoingEdge<TCell>>,
): StepNode[] {
  const result: StepNode[] = [];

  for (const edge of getOutgoingEdges(cell)) {
    const target = edge.target;
    if (!target || target === cell) continue;
    result.push(toStepNode(target));
  }

  return result;
}
