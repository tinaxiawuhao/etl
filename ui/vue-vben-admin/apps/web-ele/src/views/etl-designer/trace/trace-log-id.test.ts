import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { describe, expect, it } from 'vitest';

const tracePageSource = readFileSync(
  join(process.cwd(), 'apps/web-ele/src/views/etl-designer/trace/index.vue'),
  'utf8',
);

const traceApiSource = readFileSync(
  join(process.cwd(), 'apps/web-ele/src/api/trace.ts'),
  'utf8',
);

describe('trace run task log lookup', () => {
  it('uses etlRunId from trace runs when opening task logs', () => {
    expect(traceApiSource).toContain('etlRunId?: number');
    expect(traceApiSource).not.toContain('taskHistoryId?: number');
    expect(tracePageSource).toContain('if (!row.etlRunId)');
    expect(tracePageSource).toContain('fetchBatchTaskLogApi(row.etlRunId)');
    expect(tracePageSource).toContain('fetchStreamingTaskLogApi(row.etlRunId)');
    expect(tracePageSource).not.toContain('row.taskHistoryId');
  });

  it('shows empty log text instead of an error when trace logs cannot be loaded', () => {
    expect(tracePageSource).toContain("logContent.value = '暂无日志'");
    expect(tracePageSource).not.toContain("ElMessage.error('加载任务日志失败')");
  });
});
