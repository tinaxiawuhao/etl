package com.nxin.framework.security.permission;

import com.nxin.framework.entity.trace.LineageRun;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.mapper.trace.LineageRunMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class LineageRunProjectPermissionResolver implements ResourcePermissionResolver {

    @Autowired
    private LineageRunMapper lineageRunMapper;

    @Override
    public String resolve(String code) {
        LineageRun run = lineageRunMapper.selectById(Long.valueOf(code));
        if (run == null || run.getProjectId() == null || !Constant.ACTIVE.equals(run.getStatusFlag())) {
            throw new ResourcePermissionNotFoundException();
        }
        return run.getProjectId().toString();
    }
}
