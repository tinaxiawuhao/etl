package com.nxin.framework.security.permission;

import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.service.kettle.ShellService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ShellProjectPermissionResolver implements ResourcePermissionResolver {

    @Autowired
    private ShellService shellService;

    @Override
    public String resolve(String code) {
        Shell shell = shellService.activeById(Long.valueOf(code));
        if (shell == null || shell.getProjectId() == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return shell.getProjectId().toString();
    }
}
