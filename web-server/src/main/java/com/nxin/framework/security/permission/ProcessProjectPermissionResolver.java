package com.nxin.framework.security.permission;

import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.service.kettle.RunningProcessService;
import com.nxin.framework.service.kettle.ShellPublishService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ProcessProjectPermissionResolver implements ResourcePermissionResolver {

    @Autowired
    private RunningProcessService runningProcessService;
    @Autowired
    private ShellPublishService shellPublishService;

    @Override
    public String resolve(String code) {
        Long id = Long.valueOf(code);
        RunningProcess runningProcess = runningProcessService.getById(id);
        if (runningProcess == null) {
            throw new ResourcePermissionNotFoundException();
        }
        Long shellPublishId = runningProcess.getShellPublishId();
        ShellPublish shellPublish = shellPublishService.activeById(shellPublishId);
        if (shellPublish == null || shellPublish.getProjectId() == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return shellPublish.getProjectId().toString();
    }
}
