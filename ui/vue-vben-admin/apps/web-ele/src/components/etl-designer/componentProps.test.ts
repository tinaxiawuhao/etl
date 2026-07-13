import { readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

import { describe, expect, it } from 'vitest';

import { buildStepComponentProps } from './componentProps';

const context = {
  formData: { name: 'step' },
  nextSteps: [{ title: 'next', type: 'DummyTransMeta' }],
  previousSteps: [{ title: 'previous', type: 'TableInputMeta' }],
  shellContext: { category: '2', id: 1 },
};

describe('buildStepComponentProps', () => {
  it('does not pass unsupported attributes to fragment components', () => {
    expect(buildStepComponentProps('ConcatFieldsMeta', context)).toEqual({
      formData: context.formData,
      previousSteps: context.previousSteps,
    });
  });

  it('passes all declared context to TableInput', () => {
    expect(buildStepComponentProps('TableInputMeta', context)).toEqual(context);
  });

  it('passes Job result fields only to Job entries that consume them', () => {
    expect(
      buildStepComponentProps('JobEntrySimpleEval', {
        ...context,
        shellContext: { category: '1', id: 1 },
      }),
    ).toEqual({
      formData: context.formData,
      previousSteps: context.previousSteps,
    });
  });

  it('passes only props declared by every registered dynamic component', () => {
    const directory = dirname(fileURLToPath(import.meta.url));
    const registry = readFileSync(
      resolve(directory, 'component-registry.ts'),
      'utf8',
    );
    const entries = [
      ...registry.matchAll(
        /(\w+):\s*\(\)\s*=>\s*import\('([^']+\.vue)'\)/g,
      ),
    ];

    expect(entries.length).toBeGreaterThan(60);
    for (const [, stepType, relativePath] of entries) {
      const source = readFileSync(resolve(directory, relativePath!), 'utf8');
      const propsBlock = source.match(/interface Props\s*\{([\s\S]*?)\n\}/)?.[1] ?? '';
      const declaredProps = new Set(
        [...propsBlock.matchAll(/^\s*(\w+)\??:/gm)].map((match) => match[1]),
      );
      const category = relativePath!.includes('/job/') ? '1' : '2';
      const passedProps = buildStepComponentProps(stepType!, {
        ...context,
        shellContext: { category, id: 1 },
      });

      for (const propName of Object.keys(passedProps)) {
        expect(
          declaredProps.has(propName),
          `${stepType} does not declare prop ${propName}`,
        ).toBe(true);
      }
    }
  });

  it('registered components do not persist legacy ext metadata', () => {
    const directory = dirname(fileURLToPath(import.meta.url));
    const registry = readFileSync(
      resolve(directory, 'component-registry.ts'),
      'utf8',
    );
    const componentPaths = [
      ...registry.matchAll(/import\('([^']+\.vue)'\)/g),
    ].map((match) => match[1]!);

    for (const relativePath of componentPaths) {
      const source = readFileSync(resolve(directory, relativePath), 'utf8');
      expect(source, relativePath).not.toMatch(/^\s*ext\s*:/m);
    }
  });
});
