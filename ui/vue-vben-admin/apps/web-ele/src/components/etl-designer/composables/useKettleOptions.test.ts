import { beforeEach, describe, expect, it } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

import { useKettleOptionStore } from '#/store/kettle-options';

import { useKettleOptions } from './useKettleOptions';

describe('useKettleOptions', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
  });

  it('reacts to catalog initialization', () => {
    const store = useKettleOptionStore();
    const state = useKettleOptions('value-meta.types');

    expect(state.options.value).toEqual([]);
    expect(state.ready.value).toBe(false);

    store.options = {
      'value-meta.types': [{ label: 'String', value: 'String' }],
    };
    store.initialized = true;

    expect(state.options.value).toEqual([{ label: 'String', value: 'String' }]);
    expect(state.ready.value).toBe(true);
  });
});
