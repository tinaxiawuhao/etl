import { describe, expect, it } from 'vitest';

import { collectPreviousStepsForStep } from './graphSteps';

function createCell(
  id: string,
  style: string,
  title: string,
  form?: string,
) {
  return {
    id,
    style,
    getAttribute(name: string) {
      return { form, title }[name];
    },
  };
}

type TestCell = ReturnType<typeof createCell>;
type TestEdge = { source?: TestCell; target?: TestCell };

function createTraversal(edges: Array<[TestCell, TestCell]>) {
  const incomingEdges = new Map<TestCell, TestEdge[]>();
  const outgoingEdges = new Map<TestCell, TestEdge[]>();

  for (const [source, target] of edges) {
    const edge = { source, target };
    incomingEdges.set(target, [...(incomingEdges.get(target) ?? []), edge]);
    outgoingEdges.set(source, [...(outgoingEdges.get(source) ?? []), edge]);
  }

  return {
    getIncomingEdges: (cell: TestCell) => incomingEdges.get(cell) ?? [],
    getOutgoingEdges: (cell: TestCell) => outgoingEdges.get(cell) ?? [],
  };
}

describe('graph step ranges', () => {
  it('gives ordinary components only their direct previous steps', () => {
    const source = createCell('a', 'TableInputMeta', 'A');
    const previous = createCell('b', 'SelectValuesMeta', 'B');
    const current = createCell('c', 'DummyTransMeta', 'C');
    const traversal = createTraversal([
      [source, previous],
      [previous, current],
    ]);

    expect(
      collectPreviousStepsForStep(
        current.style,
        current,
        [source, previous, current],
        traversal.getIncomingEdges,
        traversal.getOutgoingEdges,
      ),
    ).toEqual([
      {
        type: 'SelectValuesMeta',
        title: 'B',
        form: undefined,
        value: 'b',
      },
    ]);
  });

  it('returns every direct input when a component has multiple incoming hops', () => {
    const source = createCell('source', 'TableInputMeta', '源节点');
    const left = createCell('left', 'SortRowsMeta', '左输入');
    const right = createCell('right', 'SortRowsMeta', '右输入');
    const merge = createCell('merge', 'MergeJoinMeta', '合并');
    const traversal = createTraversal([
      [source, left],
      [left, merge],
      [right, merge],
    ]);

    expect(
      collectPreviousStepsForStep(
        merge.style,
        merge,
        [source, left, right, merge],
        traversal.getIncomingEdges,
        traversal.getOutgoingEdges,
      ),
    ).toEqual([
      {
        type: 'SortRowsMeta',
        title: '左输入',
        form: undefined,
        value: 'left',
      },
      {
        type: 'SortRowsMeta',
        title: '右输入',
        form: undefined,
        value: 'right',
      },
    ]);
  });

  it('lets block-until select every node except itself and descendants', () => {
    const source = createCell('a', 'TableInputMeta', 'A');
    const previous = createCell('b', 'SelectValuesMeta', 'B');
    const block = createCell('c', 'BlockUntilStepsFinishMeta', 'C');
    const descendant = createCell('d', 'DummyTransMeta', 'D');
    const branchSource = createCell('x', 'TableInputMeta', 'X');
    const branchTarget = createCell('y', 'DummyTransMeta', 'Y');
    const traversal = createTraversal([
      [source, previous],
      [previous, block],
      [block, descendant],
      [branchSource, branchTarget],
    ]);

    expect(
      collectPreviousStepsForStep(
        block.style,
        block,
        [source, previous, block, descendant, branchSource, branchTarget],
        traversal.getIncomingEdges,
        traversal.getOutgoingEdges,
      ),
    ).toEqual([
      {
        type: 'TableInputMeta',
        title: 'A',
        form: undefined,
        value: 'a',
      },
      {
        type: 'SelectValuesMeta',
        title: 'B',
        form: undefined,
        value: 'b',
      },
      {
        type: 'TableInputMeta',
        title: 'X',
        form: undefined,
        value: 'x',
      },
      {
        type: 'DummyTransMeta',
        title: 'Y',
        form: undefined,
        value: 'y',
      },
    ]);
  });
});
