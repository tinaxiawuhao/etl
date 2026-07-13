import { requestClient } from '#/api/request';

import type { StepFieldsById } from './stepFieldContext';

export async function fetchStepFieldsPreview(
  category: string,
  shellId: number,
  content: string,
): Promise<StepFieldsById> {
  const endpoint =
    category === '1'
      ? '/design/job-entry-fields'
      : '/design/step-fields';
  return requestClient.post<StepFieldsById>(endpoint, {
    content,
    id: shellId,
  });
}
