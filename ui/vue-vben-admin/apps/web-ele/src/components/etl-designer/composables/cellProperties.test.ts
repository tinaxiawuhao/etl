import { describe, expect, it, vi } from 'vitest';

import { applyStepFormResultToCell } from './cellProperties';
import { generateNodeName } from './useDragDrop';

function createCell(title: string) {
  const data = document.implementation.createDocument('', '', null).createElement('data');
  data.setAttribute('title', title);
  data.setAttribute('form', JSON.stringify({ name: title }));

  return {
    value: data,
  };
}

describe('applyStepFormResultToCell', () => {
  it('updates the cell title and notifies mxGraph model so the canvas label refreshes', () => {
    const cell = createCell('TableInput');
    const setValue = vi.fn();
    const model = { setValue };

    applyStepFormResultToCell(
      cell as unknown as mxCell,
      model as unknown as mxGraphModel,
      {
        state: true,
        mxCellProperties: { name: 'CustomerInput', sql: 'select * from customer' },
      },
    );

    expect(cell.value.getAttribute('title')).toBe('CustomerInput');
    expect(cell.value.getAttribute('form')).toBe(
      JSON.stringify({ name: 'CustomerInput', sql: 'select * from customer' }),
    );
    expect(setValue).toHaveBeenCalledOnce();
    expect(setValue).toHaveBeenCalledWith(cell, cell.value);
  });

  it('moves the generated-name reservation from the old title to the new title', () => {
    const oldBase = 'RenameSourceAlpha';
    const newBase = 'RenameTargetAlpha';
    const oldName = generateNodeName(oldBase);
    const cell = createCell(oldName);

    applyStepFormResultToCell(
      cell as unknown as mxCell,
      { setValue: vi.fn() } as unknown as mxGraphModel,
      {
        state: true,
        mxCellProperties: { name: newBase },
      },
    );

    expect(generateNodeName(oldBase)).toBe(oldBase);
    expect(generateNodeName(newBase)).toBe(`${newBase}1`);
  });

  it('removes legacy ext metadata when saving a step', () => {
    const cell = createCell('Legacy');
    cell.value.setAttribute('ext', '{"sourceFields":["legacy"]}');

    applyStepFormResultToCell(
      cell as unknown as mxCell,
      { setValue: vi.fn() } as unknown as mxGraphModel,
      {
        state: true,
        mxCellProperties: { name: 'Current' },
      },
    );

    expect(cell.value.hasAttribute('ext')).toBe(false);
  });
});
