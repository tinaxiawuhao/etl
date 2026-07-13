
package com.nxin.framework.controller.kettle;

import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.kettle.AttachmentStorageConverter;
import com.nxin.framework.dto.kettle.AttachmentStorageDto;
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.service.kettle.AttachmentStorageService;
import com.nxin.framework.vo.kettle.AttachmentStorageVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@SaCheckPermission(value = {"ROOT", "ATTACHMENT_STORAGE"}, mode = SaMode.OR)
@RestController
@RequestMapping
public class AttachmentStorageController {
    @Autowired
    private AttachmentStorageService attachmentStorageService;

    private static final BeanConverter<AttachmentStorageVo, AttachmentStorage> attachmentStorageConverter = new AttachmentStorageConverter();


    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#attachmentStorageDto.projectId")
    @PostMapping("/attachmentStorageList")
    public ResponseEntity<List<AttachmentStorageVo>> list(@RequestBody AttachmentStorageDto attachmentStorageDto) {
        return ResponseEntity.ok(attachmentStorageConverter.convert(attachmentStorageService.all(attachmentStorageDto.getProjectId(), attachmentStorageDto.getShellParentId(), attachmentStorageDto.getCategory())));
    }
}
