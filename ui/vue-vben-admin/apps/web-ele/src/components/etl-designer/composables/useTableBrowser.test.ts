import { computed, ref } from 'vue';
import { describe, expect, it, vi } from 'vitest';

import { useTableBrowser } from './useTableBrowser';

vi.mock('#/api/request', () => ({
  requestClient: {
    post: vi.fn(),
  },
}));

describe('useTableBrowser', () => {
  it('changes the tree key when datasource changes so lazy table trees reload', () => {
    const datasource = ref<number | undefined>(1);
    const browser = useTableBrowser(computed(() => datasource.value));

    expect(browser.tableTreeKey.value).toBe('table-browser-1');

    datasource.value = 2;

    expect(browser.tableTreeKey.value).toBe('table-browser-2');
  });
});
