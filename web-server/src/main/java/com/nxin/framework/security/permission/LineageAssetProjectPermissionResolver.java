package com.nxin.framework.security.permission;

import com.nxin.framework.entity.lineage.LineageAsset;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ResourcePermissionNotFoundException;
import com.nxin.framework.mapper.lineage.LineageAssetMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class LineageAssetProjectPermissionResolver implements ResourcePermissionResolver {

    @Autowired
    private LineageAssetMapper lineageAssetMapper;

    @Override
    public String resolve(String code) {
        LineageAsset asset = lineageAssetMapper.selectById(Long.valueOf(code));
        if (asset == null || asset.getProjectId() == null || !Constant.ACTIVE.equals(asset.getStatus())) {
            throw new ResourcePermissionNotFoundException();
        }
        return asset.getProjectId().toString();
    }
}
