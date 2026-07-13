import { useAccessStore } from '@vben/stores';

import { baseRequestClient, requestClient } from '#/api/request';

export namespace AuthApi {
  /** 登录接口参数 */
  export interface LoginParams {
    password?: string;
    username?: string;
  }

  /** 登录接口返回值 */
  export interface LoginResult {
    accessToken: string;
    authorities?: string[];
    name?: string;
    token: string;
    username?: string;
  }

  /** 修改密码接口参数 */
  export interface ChangePasswordParams {
    oldPassword: string;
    password: string;
  }

}

/**
 * 登录
 */
export async function loginApi(data: AuthApi.LoginParams) {
  const result = await requestClient.post<AuthApi.LoginResult>(
    '/auth/login',
    data,
  );
  return {
    ...result,
    accessToken: result.accessToken || result.token,
  };
}

/**
 * 退出登录（使用 baseRequestClient 避免触发 401 认证拦截器导致递归）
 */
export async function logoutApi(token?: string) {
  return baseRequestClient.post('/auth/logout', undefined, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
}

/**
 * 获取用户权限码
 */
export async function getAccessCodesApi() {
  return requestClient.get<string[]>('/auth/codes');
}

/**
 * 修改密码
 *
 * 使用 baseRequestClient 绕过 401 认证拦截器，
 * 因为后端在原密码错误时返回 401，不应触发重新登录逻辑。
 */
export async function changePasswordApi(data: AuthApi.ChangePasswordParams) {
  const accessStore = useAccessStore();
  const token = accessStore.accessToken;
  try {
    await baseRequestClient.post('/password', data, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
  } catch (error: any) {
    if (error?.response?.status === 401) {
      throw new Error('原密码不正确');
    }
    throw new Error('密码修改失败，请稍后重试');
  }
}
