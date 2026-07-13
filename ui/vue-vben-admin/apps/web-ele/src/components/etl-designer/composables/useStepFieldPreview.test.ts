import { beforeEach, describe, expect, it, vi } from 'vitest';

import { requestClient } from '#/api/request';

import { fetchStepFieldsPreview } from './useStepFieldPreview';

vi.mock('#/api/request', () => ({
  requestClient: {
    post: vi.fn(),
  },
}));

describe('fetchStepFieldsPreview', () => {
  beforeEach(() => {
    vi.mocked(requestClient.post).mockReset();
  });

  it('returns the Kettle fields for the requested graph step', async () => {
    vi.mocked(requestClient.post).mockResolvedValue({
      2: {
        error: null,
        inputFields: [],
        outputFields: ['id', 'username', 'password', 'nickname'],
      },
      3: {
        error: null,
        inputFields: ['id', 'username', 'password', 'nickname'],
        outputFields: ['name'],
      },
      4: {
        error: null,
        inputFields: ['name'],
        outputFields: ['name'],
      },
    });

    const fields = await fetchStepFieldsPreview(
      '2',
      12,
      'compressed-canvas',
    );

    expect(requestClient.post).toHaveBeenCalledWith('/design/step-fields', {
      content: 'compressed-canvas',
      id: 12,
    });
    expect(fields['4']).toEqual({
      error: null,
      inputFields: ['name'],
      outputFields: ['name'],
    });
  });

  it('uses the Job result-field endpoint for job canvases', async () => {
    vi.mocked(requestClient.post).mockResolvedValue({});

    await fetchStepFieldsPreview('1', 13, 'job-canvas');

    expect(requestClient.post).toHaveBeenCalledWith(
      '/design/job-entry-fields',
      {
        content: 'job-canvas',
        id: 13,
      },
    );
  });
});
