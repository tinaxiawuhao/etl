package com.nxin.framework.security.permission;

import org.springframework.stereotype.Component;

@Component
public class DirectResourcePermissionResolver implements ResourcePermissionResolver {
    @Override
    public String resolve(String code) {
        return code;
    }
}
