package com.nxin.framework.security.permission;

import com.nxin.framework.entity.auth.Resource;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.service.auth.ResourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class PermissionQueryService {
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private ResourceService resourceService;

    public List<String> readableResourceCodes(String category) {
        User user = permissionService.currentUser();
        return resourceService.findByUserIdCategoryAndLevel(user.getId(), category, Constant.RESOURCE_LEVEL_BUSINESS)
                .stream()
                .map(Resource::getCode)
                .distinct()
                .collect(Collectors.toList());
    }

    public List<Long> readableResourceIds(String category) {
        return readableResourceCodes(category).stream()
                .map(Long::valueOf)
                .collect(Collectors.toList());
    }

    public List<Long> readableProjectIds() {
        return readableResourceIds(Constant.RESOURCE_CATEGORY_PROJECT);
    }

    public List<Long> readableDatasourceIds() {
        return readableResourceIds(Constant.RESOURCE_CATEGORY_DATASOURCE);
    }

    public List<Long> readableFtpIds() {
        return readableResourceIds(Constant.RESOURCE_CATEGORY_FTP);
    }
}
