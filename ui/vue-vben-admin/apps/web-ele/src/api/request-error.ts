const backendErrorMessages: Record<number, string> = {
  10001: '请求的数据不存在',
  10002: '登录已过期或没有访问权限',
  10003: '项目拥有者不能执行该操作',
  10004: '账号已禁用',
  10005: '用户名或密码错误',
  10006: '邮箱已存在',
  10007: '数据源连接失败',
  10008: 'SQL 语法错误',
  10009: 'ETL 配置语法错误',
  10010: '请求数据不正确',
  10011: '记录不匹配',
  10012: '添加调度失败',
  10013: '连接失败',
  10014: '删除调度失败',
  10015: '不能移除当前登录用户',
};

export function shouldSilenceErrorMessage(error: any) {
  return error?.response?.status === 401;
}

export function resolveRequestErrorMessage(defaultMessage: string, error: any) {
  const responseData = error?.response?.data ?? error ?? {};
  const backendMessage = responseData?.error ?? responseData?.message;
  if (backendMessage) {
    return backendMessage;
  }

  const code = Number(responseData?.code);
  if (Number.isFinite(code) && backendErrorMessages[code]) {
    return backendErrorMessages[code];
  }

  return defaultMessage;
}
