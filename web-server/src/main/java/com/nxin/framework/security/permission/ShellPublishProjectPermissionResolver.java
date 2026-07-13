package com.nxin.framework.security.permission;

import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.service.kettle.ShellPublishService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ShellPublishProjectPermissionResolver implements ResourcePermissionResolver {

    @Autowired
    private ShellPublishService shellPublishService;

    @Override
    public String resolve(String code) {
        ShellPublish shellPublish = shellPublishService.activeById(Long.valueOf(code));
        if (shellPublish == null || shellPublish.getProjectId() == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return shellPublish.getProjectId().toString();
    }
}
