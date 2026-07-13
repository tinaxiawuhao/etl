import { readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

import { ref } from 'vue';
import { describe, expect, it } from 'vitest';

import type { StepFieldPreviewContext } from './stepFieldContext';

import { resolveSourceFields } from './useSourceFields';

describe('useSourceFields', () => {
  it('uses Kettle input fields without changing ancestor step options', () => {
    const context: StepFieldPreviewContext = {
      category: ref('2'),
      fieldsByStep: ref({
        current: {
          error: null,
          inputFields: ['name'],
          outputFields: ['name'],
        },
      }),
      loaded: ref(true),
      loading: ref(false),
      stepId: ref('current'),
    };

    expect(
      resolveSourceFields(context),
    ).toEqual(['name']);
  });

  it('honors an empty Kettle input schema instead of reviving legacy fields', () => {
    const context: StepFieldPreviewContext = {
      category: ref('2'),
      fieldsByStep: ref({
        source: {
          error: null,
          inputFields: [],
          outputFields: ['generated'],
        },
      }),
      loaded: ref(true),
      loading: ref(false),
      stepId: ref('source'),
    };

    expect(resolveSourceFields(context)).toEqual([]);
  });

  it('returns no fields when Kettle cannot infer the step', () => {
    const context: StepFieldPreviewContext = {
      category: ref('2'),
      fieldsByStep: ref({
        broken: {
          error: 'cannot infer fields',
          inputFields: [],
          outputFields: [],
        },
      }),
      loaded: ref(true),
      loading: ref(false),
      stepId: ref('broken'),
    };

    expect(resolveSourceFields(context)).toEqual([]);
  });

  it('returns no fields before the preview has loaded', () => {
    const context: StepFieldPreviewContext = {
      category: ref('1'),
      fieldsByStep: ref({}),
      loaded: ref(false),
      loading: ref(true),
      stepId: ref('job-step'),
    };

    expect(resolveSourceFields(context)).toEqual([]);
  });

  it('does not parse legacy ext fields in merge components', () => {
    const directory = dirname(fileURLToPath(import.meta.url));
    for (const file of ['MergeJoin.vue', 'MergeRows.vue', 'MultiMergeJoin.vue']) {
      const source = readFileSync(
        resolve(directory, `../transform/connect/${file}`),
        'utf8',
      );
      expect(source).not.toMatch(/ext\.(sourceFields|replaceFields)/);
    }
  });
});
