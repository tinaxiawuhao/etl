package com.nxin.framework.security.permission;

import com.nxin.framework.entity.task.EtlRun;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.service.task.EtlRunService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class EtlRunProjectPermissionResolver implements ResourcePermissionResolver {
    @Autowired
    private EtlRunService etlRunService;

    @Override
    public String resolve(String code) {
        EtlRun etlRun = etlRunService.getById(Long.valueOf(code));
        if (etlRun == null || etlRun.getProjectId() == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return etlRun.getProjectId().toString();
    }
}
