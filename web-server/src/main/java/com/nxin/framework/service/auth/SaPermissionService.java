package com.nxin.framework.service.auth;

import cn.dev33.satoken.stp.StpInterface;
import com.nxin.framework.entity.auth.Resource;
import com.nxin.framework.entity.auth.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SaPermissionService implements StpInterface {

    @Autowired
    private UserService userService;
    @Autowired
    private ResourceService resourceService;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        User user = userService.one(String.valueOf(loginId));
        if (user == null) {
            return Collections.emptyList();
        }
        return resourceService.findByUserId(user.getId()).stream()
                .map(Resource::getCode)
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return Collections.emptyList();
    }
}
