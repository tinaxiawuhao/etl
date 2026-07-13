package com.nxin.framework.controller.kettle;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.kettle.ShellConverter;
import com.nxin.framework.converter.bean.kettle.ShellPublishConverter;
import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.dto.kettle.ShellPublishDto;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.CreateJobException;
import com.nxin.framework.exception.StopJobException;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.security.permission.ShellProjectPermissionResolver;
import com.nxin.framework.security.permission.ShellPublishProjectPermissionResolver;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.kettle.ShellPublishVo;
import com.nxin.framework.vo.kettle.ShellVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping
public class ShellPublishController {
    @Autowired
    private ShellService shellService;
    @Autowired
    private ShellPublishService shellPublishService;
    private static final BeanConverter<ShellVo, Shell> shellConverter = new ShellConverter();
    private static final BeanConverter<ShellPublishVo, ShellPublish> shellPublishConverter = new ShellPublishConverter();

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#crudDto.id", resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/publishes")
    public ResponseEntity<?> publishes(@RequestBody CrudDto crudDto) {
        Shell shell = shellService.activeById(crudDto.getId());
        if (shell != null) {
            IPage<ShellPublish> shellPublishPage = shellPublishService.findHistories(crudDto.getId(), crudDto.getPageNo(), crudDto.getPageSize());
            PageVo<ShellPublishVo> shellPublishVoPageVo = new PageVo<>(shellPublishPage.getTotal(), shellPublishConverter.convert(shellPublishPage.getRecords()));
            return ResponseEntity.ok(shellPublishVoPageVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = ShellPublishProjectPermissionResolver.class)
    @GetMapping("/publish/content/{id}")
    public ResponseEntity<?> content(@PathVariable Long id) {
        ShellPublish persisted = shellPublishService.activeById(id);
        if (persisted != null) {
            return ResponseEntity.ok(persisted.getGraphXml());
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/references")
    public ResponseEntity<?> references(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted != null) {
            if (StringUtils.hasLength(persisted.getReference())) {
                List<Long> ids = Arrays.stream(persisted.getReference().split(",")).map(Long::parseLong).collect(Collectors.toList());
                List<ShellPublish> records = shellPublishService.listByIds(ids);
                ids = records.stream().map(ShellPublish::getShellId).collect(Collectors.toList());
                List<Shell> shells = shellService.listByIds(ids);
                List<ShellPublishVo> shellPublishVos = new ArrayList<>();
                records.forEach(item -> {
                    Shell one = shells.stream().filter(s -> s.getId().equals(item.getShellId())).findFirst().orElse(null);
                    ShellPublishVo shellPublishVo = shellPublishConverter.convert(item);
                    if (one != null) {
                        shellPublishVo.setShell(shellConverter.convert(one));
                    }
                    shellPublishVos.add(shellPublishVo);
                });
                return ResponseEntity.ok(shellPublishVos);
            }
            return ApiResponses.badRequest(Constant.EXCEPTION_ETL_GRAMMAR);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    /**
     * 上线新版并下线旧版
     *
     * @param shellPublishDto 脚本发布对象
     */
    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellPublishDto.id", privilege = ResourcePrivilege.WRITE, resolver = ShellPublishProjectPermissionResolver.class)
    @PostMapping("/deploy")
    public ResponseEntity<?> deploy(@RequestBody ShellPublishDto shellPublishDto) {
        ShellPublish persisted = shellPublishService.activeById(shellPublishDto.getId());
        if (persisted != null) {
            Shell shell = shellService.activeById(persisted.getShellId());
            persisted.setShell(shell);
            persisted.setProd(Constant.ACTIVE);
            persisted.setDeployTime(LocalDateTime.now());
            try {
                if (Constant.BATCH.equals(persisted.getStreaming())) {
                    if (!StringUtils.hasLength(shellPublishDto.getCron()) || shellPublishDto.getMisfire() == null) {
                        return ApiResponses.badRequest(Constant.EXCEPTION_ETL_GRAMMAR);
                    }
                    shellPublishService.deploySchedule(persisted, shellPublishDto.getCron(), shellPublishDto.getMisfire());
                } else {
                    shellPublishService.deployStreaming(persisted);
                }
            } catch (CreateJobException | StopJobException e) {
                return ApiResponses.internalError(Constant.EXCEPTION_ADD_SCHEDULE);
            }
            return ResponseEntity.ok(shellPublishConverter.convert(persisted));
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }
}
