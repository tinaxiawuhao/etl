import { describe, expect, it } from 'vitest';

import {
  resolveRequestErrorMessage,
  shouldSilenceErrorMessage,
} from './request-error';

describe('request error message handling', () => {
  it('silences 401 errors because re-authentication redirects to login', () => {
    expect(
      shouldSilenceErrorMessage({
        response: {
          status: 401,
        },
      }),
    ).toBe(true);
  });

  it('keeps non-auth errors visible', () => {
    expect(
      shouldSilenceErrorMessage({
        response: {
          status: 500,
        },
      }),
    ).toBe(false);
  });

  it('uses backend message when provided', () => {
    expect(
      resolveRequestErrorMessage('请求错误', {
        response: {
          data: {
            code: 10007,
            message: '数据库连接失败：密码错误',
          },
        },
      }),
    ).toBe('数据库连接失败：密码错误');
  });

  it('maps backend error code when message is absent', () => {
    expect(
      resolveRequestErrorMessage('请求错误', {
        response: {
          data: {
            code: 10008,
          },
        },
      }),
    ).toBe('SQL 语法错误');
  });

  it('falls back to interceptor message for unknown error code', () => {
    expect(
      resolveRequestErrorMessage('服务器错误', {
        response: {
          data: {
            code: 19999,
          },
        },
      }),
    ).toBe('服务器错误');
  });
});
