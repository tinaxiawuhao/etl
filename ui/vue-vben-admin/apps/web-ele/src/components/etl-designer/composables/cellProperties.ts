import type { StepFormResult } from '../types';

import { renameNodeName } from './useDragDrop';

export function applyStepFormResultToCell(
  cell: mxCell,
  model: mxGraphModel,
  result: StepFormResult,
) {
  const cellValue = cell.value ?? cell;
  if (!cellValue?.setAttribute) return;

  const oldName = cellValue.getAttribute?.('title') ?? '';
  const name = result.mxCellProperties.name;
  renameNodeName(oldName, name);
  cellValue.setAttribute('title', name);
  cellValue.setAttribute('form', JSON.stringify(result.mxCellProperties));
  if (cellValue.hasAttribute?.('ext')) {
    cellValue.removeAttribute('ext');
  }

  model.setValue(cell, cellValue);
}
