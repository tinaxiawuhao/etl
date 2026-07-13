package com.nxin.framework.security.permission;

import cn.dev33.satoken.exception.NotPermissionException;
import com.nxin.framework.entity.auth.Privilege;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.security.auth.LoginContext;
import com.nxin.framework.service.auth.PrivilegeService;
import com.nxin.framework.service.auth.ResourceService;
import com.nxin.framework.service.auth.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PermissionService {
    @Autowired
    private UserService userService;
    @Autowired
    private ResourceService resourceService;
    @Autowired
    private PrivilegeService privilegeService;
    @Autowired
    private LoginContext loginContext;

    public User currentUser() {
        User user = userService.one(loginContext.requiredUsername());
        if (user == null) {
            throw new NotPermissionException("USER");
        }
        return user;
    }

    public boolean isRoot(User user) {
        return user != null && resourceService.isRoot(user.getId());
    }

    public boolean hasPermission(String resourceCode, String resourceCategory, String resourceLevel, ResourcePrivilege privilege) {
        User user = currentUser();
        if (isRoot(user)) {
            return true;
        }
        if (!resourceService.exists(resourceCode, resourceCategory, resourceLevel)) {
            throw new ResourcePermissionNotFoundException();
        }
        String privilegeCategory = ResourcePrivilege.WRITE.equals(privilege) ? Constant.PRIVILEGE_READ_WRITE : null;
        List<Privilege> records = privilegeService.findByUserAndResource(user.getId(), resourceCode, resourceCategory, resourceLevel, privilegeCategory);
        return !records.isEmpty();
    }

    public void checkPermission(String resourceCode, String resourceCategory, String resourceLevel, ResourcePrivilege privilege) {
        if (!hasPermission(resourceCode, resourceCategory, resourceLevel, privilege)) {
            throw new NotPermissionException(resourceCategory + ":" + resourceCode);
        }
    }

    public void checkPermission(String resourceCode, String resourceCategory, String resourceLevel) {
        checkPermission(resourceCode, resourceCategory, resourceLevel, ResourcePrivilege.READ);
    }
}
