const CONDITION_SYMBOLS: Record<number, string> = {
  0: '🔒',
  1: '✔',
  2: '✘',
};

export function createJobHopLabel(
  condition: number,
  parallel: boolean,
): HTMLElement | string {
  const symbol = CONDITION_SYMBOLS[condition] ?? CONDITION_SYMBOLS[0]!;
  if (!parallel) return symbol;

  const label = document.createElement('span');
  label.style.alignItems = 'center';
  label.style.display = 'inline-flex';
  label.style.gap = '3px';
  label.append(document.createTextNode(symbol));

  const image = document.createElement('img');
  image.alt = 'parallel';
  image.height = 16;
  image.src = '/images/etl/parallel-hop.svg';
  image.width = 16;
  label.append(image);
  return label;
}

export function readJobParallel(cell: mxCell): boolean {
  try {
    return JSON.parse(cell.getAttribute('form') || '{}').parallel === true;
  } catch {
    return false;
  }
}

export function readJobHopCondition(source: mxCell, target: mxCell): number {
  try {
    const links = JSON.parse(source.getAttribute('link') || '{}');
    const condition = Number(links[target.id ?? '']);
    return condition === 1 || condition === 2 ? condition : 0;
  } catch {
    return 0;
  }
}
