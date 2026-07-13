import { describe, expect, it } from 'vitest';

import {
  formatSqlSuggestionPreview,
  isSqlSuggestion,
  previewSuggestionValue,
} from './suggestion-preview';

describe('AI suggestion preview', () => {
  it('renders SQL path suggestions with the SQL preview editor', () => {
    expect(
      isSqlSuggestion({
        explanation: '读取明细',
        targetPath: '$.sql',
        title: '读取账单明细数据',
        value: 'SELECT id FROM public.exchange_billing_detail',
      }),
    ).toBe(true);
  });

  it('renders SQL-looking string suggestions with the SQL preview editor', () => {
    expect(
      isSqlSuggestion({
        explanation: '按时间过滤',
        targetPath: '$.condition',
        title: '过滤条件',
        value: 'with detail as (select * from exchange_billing_detail) select * from detail',
      }),
    ).toBe(true);
  });

  it('keeps non-SQL object suggestions as formatted JSON preview', () => {
    const suggestion = {
      explanation: '限制行数',
      targetPath: '$.rowLimit',
      title: '记录数限制',
      value: { enabled: true, value: 100 },
    };

    expect(isSqlSuggestion(suggestion)).toBe(false);
    expect(previewSuggestionValue(suggestion.value)).toBe(
      '{\n  "enabled": true,\n  "value": 100\n}',
    );
  });

  it('formats selected SQL fields one per line for preview', () => {
    expect(
      formatSqlSuggestionPreview(
        'SELECT id, tenant_id, exchange_billing_id, app_key, endpoint_path FROM public.exchange_billing_detail WHERE deleted = 0',
      ),
    ).toBe(
      [
        'SELECT',
        '  id,',
        '  tenant_id,',
        '  exchange_billing_id,',
        '  app_key,',
        '  endpoint_path',
        'FROM public.exchange_billing_detail',
        'WHERE deleted = 0',
      ].join('\n'),
    );
  });

  it('formats joins and multiple where conditions for preview', () => {
    expect(
      formatSqlSuggestionPreview(
        'SELECT d.id, d.tenant_id, b.bill_month, d.amount FROM public.exchange_billing_detail d LEFT JOIN public.exchange_billing b ON d.exchange_billing_id = b.id INNER JOIN public.tenant t ON d.tenant_id = t.id WHERE d.deleted = 0 AND b.bill_month = :month AND t.company_code = :companyCode OR d.amount > 0 ORDER BY d.create_time DESC',
      ),
    ).toBe(
      [
        'SELECT',
        '  d.id,',
        '  d.tenant_id,',
        '  b.bill_month,',
        '  d.amount',
        'FROM public.exchange_billing_detail d',
        'LEFT JOIN public.exchange_billing b',
        '  ON d.exchange_billing_id = b.id',
        'INNER JOIN public.tenant t',
        '  ON d.tenant_id = t.id',
        'WHERE d.deleted = 0',
        '  AND b.bill_month = :month',
        '  AND t.company_code = :companyCode',
        '  OR d.amount > 0',
        'ORDER BY d.create_time DESC',
      ].join('\n'),
    );
  });
});
