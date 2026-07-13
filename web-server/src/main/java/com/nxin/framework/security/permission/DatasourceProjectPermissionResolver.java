package com.nxin.framework.security.permission;

import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.service.basic.DatasourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class DatasourceProjectPermissionResolver implements ResourcePermissionResolver {
    @Autowired
    private DatasourceService datasourceService;

    @Override
    public String resolve(String code) {
        Datasource datasource = datasourceService.one(Long.valueOf(code));
        if (datasource == null || datasource.getProjectId() == null) {
            throw new ResourcePermissionNotFoundException();
        }
        return datasource.getProjectId().toString();
    }
}
