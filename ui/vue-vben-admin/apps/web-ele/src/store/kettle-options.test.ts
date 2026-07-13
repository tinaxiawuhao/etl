import type { KettleOptionCatalog } from '#/api/kettle-options';

import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

import { fetchKettleOptionsApi } from '#/api/kettle-options';

import { useKettleOptionStore } from './kettle-options';

vi.mock('#/api/kettle-options', () => ({
  fetchKettleOptionsApi: vi.fn(),
}));

const catalog = {
  'calculator.calculation-types': [{ label: 'A + B', value: 'A + B' }],
  'condition.functions': [{ label: '=', value: '=' }],
  'conversion.date-formats': [{ label: 'yyyy-MM-dd', value: 'yyyy-MM-dd' }],
  'conversion.formats': [{ label: 'yyyy-MM-dd', value: 'yyyy-MM-dd' }],
  'conversion.number-formats': [{ label: '#', value: '#' }],
  'database.lookup-conditions': [{ label: '=', value: '=' }],
  'denormaliser.aggregate-types': [{ label: 'Sum', value: 'SUM' }],
  'dimension-lookup.start-date-alternatives': [
    { label: 'System date', value: '1' },
  ],
  'dimension-lookup.update-types': [{ label: 'Insert', value: 0 }],
  'excel-input.spreadsheet-types': [{ label: 'POI', value: 'POI' }],
  'excel-writer.builtin-formats': [{ label: 'General', value: 'General' }],
  'excel-writer.existing-target-modes': [{ label: 'new', value: 'new' }],
  'excel-writer.row-writing-methods': [
    { label: 'overwrite', value: 'overwrite' },
  ],
  'group-by.aggregate-types': [{ label: 'Sum', value: 'SUM' }],
  'json-output.operation-types': [{ label: 'Output value', value: '0' }],
  'job-set-variable.scopes': [{ label: 'JVM', value: 'JVM' }],
  'job-ftp.file-exists-actions': [{ label: 'skip', value: '0' }],
  'job-simple-eval.boolean-conditions': [{ label: 'True', value: 'true' }],
  'job-simple-eval.field-types': [{ label: 'String', value: 'string' }],
  'job-simple-eval.number-conditions': [{ label: 'Equal', value: 'equal' }],
  'job-simple-eval.string-conditions': [{ label: 'Equal', value: 'equal' }],
  'job-simple-eval.value-types': [{ label: 'Field', value: 'field' }],
  'logging.levels': [{ label: 'Basic', value: 3 }],
  'merge-join.types': [{ label: 'INNER', value: 'INNER' }],
  'multi-merge-join.types': [{ label: 'INNER', value: 'INNER' }],
  'random-value.types': [{ label: 'Random integer', value: 2 }],
  'rest.application-types': [{ label: 'JSON', value: 'JSON' }],
  'rest.http-methods': [{ label: 'GET', value: 'GET' }],
  'set-variable.scopes': [{ label: 'JVM', value: 'JVM' }],
  'technical-key.creation-methods': [{ label: 'autoinc', value: 'autoinc' }],
  'value-meta.storage-types': [{ label: 'normal', value: 'normal' }],
  'value-meta.trim-types': [{ label: 'none', value: 'none' }],
  'value-meta.types': [{ label: 'String', value: 'String' }],
} satisfies KettleOptionCatalog;

describe('useKettleOptionStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.mocked(fetchKettleOptionsApi).mockReset();
  });

  it('loads the catalog once for concurrent callers', async () => {
    let resolveRequest!: (value: KettleOptionCatalog) => void;
    vi.mocked(fetchKettleOptionsApi).mockReturnValueOnce(
      new Promise((resolve) => {
        resolveRequest = resolve;
      }),
    );
    const store = useKettleOptionStore();

    const first = store.initialize();
    const second = store.initialize();
    resolveRequest(catalog);
    await Promise.all([first, second]);

    expect(fetchKettleOptionsApi).toHaveBeenCalledTimes(1);
    expect(store.initialized).toBe(true);
    expect(store.options).toEqual(catalog);
  });

  it('keeps the previous catalog atomic when a forced reload fails', async () => {
    const store = useKettleOptionStore();
    store.options = catalog;
    store.initialized = true;
    vi.mocked(fetchKettleOptionsApi).mockRejectedValueOnce(
      new Error('offline'),
    );

    await expect(store.initialize(true)).rejects.toThrow('offline');

    expect(store.options).toEqual(catalog);
    expect(store.initialized).toBe(true);
    expect(store.error).toBe('offline');
  });

  it('can retry after failure and resets on logout', async () => {
    vi.mocked(fetchKettleOptionsApi)
      .mockRejectedValueOnce(new Error('offline'))
      .mockResolvedValueOnce(catalog);
    const store = useKettleOptionStore();

    await expect(store.initialize()).rejects.toThrow('offline');
    await store.initialize();
    expect(fetchKettleOptionsApi).toHaveBeenCalledTimes(2);

    store.$reset();
    expect(store.initialized).toBe(false);
    expect(store.loading).toBe(false);
    expect(store.error).toBeNull();
    expect(store.options).toEqual({});
  });

  it('does not repopulate the store when an old request finishes after reset', async () => {
    let resolveRequest!: (value: KettleOptionCatalog) => void;
    vi.mocked(fetchKettleOptionsApi).mockReturnValueOnce(
      new Promise((resolve) => {
        resolveRequest = resolve;
      }),
    );
    const store = useKettleOptionStore();

    const request = store.initialize();
    store.$reset();
    resolveRequest(catalog);
    await request;

    expect(store.initialized).toBe(false);
    expect(store.options).toEqual({});
  });
});
