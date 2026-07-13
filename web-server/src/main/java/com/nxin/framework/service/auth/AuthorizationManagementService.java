package com.nxin.framework.service.auth;

import cn.dev33.satoken.exception.NotPermissionException;
import com.nxin.framework.dto.auth.GrantDto;
import com.nxin.framework.dto.auth.UserPrivilegeDto;
import com.nxin.framework.entity.auth.Apply;
import com.nxin.framework.entity.auth.Resource;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ForbiddenRemoveSelfException;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.ResourcePrivilege;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Objects;

@Service
public class AuthorizationManagementService {

    @Autowired
    private PermissionService permissionService;
    @Autowired
    private ResourceService resourceService;
    @Autowired
    private UserService userService;

    public User currentUser() {
        return permissionService.currentUser();
    }

    public void checkManageResource(String resourceCode, String resourceCategory, String resourceLevel) {
        permissionService.checkPermission(resourceCode, resourceCategory, resourceLevel, ResourcePrivilege.WRITE);
    }

    public void checkManagePrivilege(Long privilegeId) {
        Resource resource = requireResourceByPrivilege(privilegeId);
        checkManageResource(resource.getCode(), resource.getCategory(), resource.getLevel());
    }

    public boolean canManagePrivilege(Long privilegeId) {
        Resource resource = requireResourceByPrivilege(privilegeId);
        return permissionService.hasPermission(resource.getCode(), resource.getCategory(), resource.getLevel(), ResourcePrivilege.WRITE);
    }

    public Resource requireResourceByPrivilege(Long privilegeId) {
        Resource resource = resourceService.findByPrivilegeId(privilegeId);
        if (resource == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return resource;
    }

    public void checkGrantByResource(List<GrantDto> grantDtos) {
        if (CollectionUtils.isEmpty(grantDtos)) {
            throw new ResourcePermissionNotFoundException();
        }
        for (GrantDto grantDto : grantDtos) {
            checkManageResource(grantDto.getResourceCode(), grantDto.getResourceCategory(), grantDto.getResourceLevel());
            if (!CollectionUtils.isEmpty(grantDto.getUserPrivileges())) {
                for (UserPrivilegeDto userPrivilegeDto : grantDto.getUserPrivileges()) {
                    requireUser(userPrivilegeDto.getUserId());
                }
            }
        }
    }

    public void checkGrantPrivileges(List<GrantDto> grantDtos) {
        if (CollectionUtils.isEmpty(grantDtos)) {
            throw new ResourcePermissionNotFoundException();
        }
        for (GrantDto grantDto : grantDtos) {
            checkManagePrivilege(grantDto.getPrivilegeId());
            requireUser(grantDto.getUserId());
        }
    }

    public void checkReadableApply(Apply apply) {
        User currentUser = currentUser();
        if (Objects.equals(apply.getCreator(), currentUser.getEmail()) || canManagePrivilege(apply.getPrivilegeId())) {
            return;
        }
        throw new NotPermissionException("APPLY:" + apply.getId());
    }

    public List<User> grantUsersByResource(String resourceCode, String resourceCategory, String resourceLevel) {
        checkManageResource(resourceCode, resourceCategory, resourceLevel);
        return userService.findByResource(resourceCode, resourceCategory, resourceLevel, null);
    }

    public List<User> grantUsersByPrivilege(Long privilegeId) {
        checkManagePrivilege(privilegeId);
        return userService.findByPrivilegeAndRw(privilegeId, null);
    }

    public void checkDeleteUserFromResource(String resourceCode, String resourceCategory, String resourceLevel, Long userId) {
        checkManageResource(resourceCode, resourceCategory, resourceLevel);
        List<User> writeMembers = userService.findByResource(resourceCode, resourceCategory, resourceLevel, Constant.PRIVILEGE_READ_WRITE);
        if (writeMembers.size() == 1 && Objects.equals(writeMembers.get(0).getId(), userId)) {
            throw new ForbiddenRemoveSelfException();
        }
    }

    public void checkDeleteUserByPrivilege(Long privilegeId, Long userId) {
        Resource resource = requireResourceByPrivilege(privilegeId);
        checkDeleteUserFromResource(resource.getCode(), resource.getCategory(), resource.getLevel(), userId);
    }

    private User requireUser(Long userId) {
        User user = userService.getById(userId);
        if (user == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return user;
    }
}
