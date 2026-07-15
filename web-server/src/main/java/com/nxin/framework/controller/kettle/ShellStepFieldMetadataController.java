package com.nxin.framework.controller.kettle;

import com.nxin.framework.enums.Constant;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ShellProjectPermissionResolver;
import com.nxin.framework.security.permission.ShellPublishProjectPermissionResolver;
import com.nxin.framework.service.kettle.ShellStepFieldMetadataService;
import com.nxin.framework.vo.kettle.TransformStepFieldMetadataVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping
public class ShellStepFieldMetadataController {

    @Autowired
    private ShellStepFieldMetadataService shellStepFieldMetadataService;
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private ShellPublishProjectPermissionResolver shellPublishProjectPermissionResolver;

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = ShellProjectPermissionResolver.class)
    @GetMapping("/shell/{id}/step-field-metadata")
    public ResponseEntity<?> shellMetadata(@PathVariable Long id) {
        return ResponseEntity.ok(shellStepFieldMetadataService.shellMetadata(id));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = ShellPublishProjectPermissionResolver.class)
    @GetMapping("/publish/{id}/step-field-metadata")
    public ResponseEntity<?> publishMetadata(@PathVariable Long id) {
        return ResponseEntity.ok(shellStepFieldMetadataService.publishMetadata(id));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = ShellPublishProjectPermissionResolver.class)
    @GetMapping("/publish/{id}/transform-step-field-metadata")
    public ResponseEntity<?> aggregatePublishMetadata(@PathVariable Long id) {
        List<TransformStepFieldMetadataVo> metadata = shellStepFieldMetadataService.aggregatePublishMetadata(id);
        for (TransformStepFieldMetadataVo transform : metadata) {
            if (transform.getShellPublishId() == null) {
                continue;
            }
            String projectId = shellPublishProjectPermissionResolver.resolve(String.valueOf(transform.getShellPublishId()));
            permissionService.checkPermission(projectId, Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS);
        }
        return ResponseEntity.ok(metadata);
    }
}
