package com.nxin.framework.security.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.SaTokenContextException;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Component;

@Component
public class LoginContext {

    private static final String SYSTEM_OPERATOR = "SYSTEM";

    public String currentUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (NotLoginException | SaTokenContextException e) {
            return SYSTEM_OPERATOR;
        }
    }

    public String requiredUsername() {
        return StpUtil.getLoginIdAsString();
    }
}
