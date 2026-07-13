package com.nxin.framework.controller.kettle;

import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.kettle.ShellConverter;
import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.dto.kettle.ShellDto;
import com.nxin.framework.dto.kettle.ShellContentSaveRequest;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ConvertException;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.exception.RecordsNotMatchException;
import com.nxin.framework.exception.XmlParseException;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.security.permission.ShellProjectPermissionResolver;
import com.nxin.framework.service.kettle.ShellPublishService;
import com.nxin.framework.service.kettle.ShellService;
import com.nxin.framework.vo.kettle.ShellVo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import jakarta.validation.Valid;
import java.util.stream.Collectors;

@RestController
@RequestMapping
public class ShellController {
    @Autowired
    private ShellService shellService;
    @Autowired
    private ShellPublishService shellPublishService;
    @Autowired
    private PermissionService permissionService;
    private static final BeanConverter<ShellVo, Shell> shellConverter = new ShellConverter();

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = ShellProjectPermissionResolver.class)
    @GetMapping("/shell/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Shell persisted = shellService.activeById(id);
        if (persisted != null) {
            ShellVo shellVo = shellConverter.convert(persisted);
            return ResponseEntity.ok(shellVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", resolver = ShellProjectPermissionResolver.class)
    @GetMapping("/shell/content/{id}")
    public ResponseEntity<?> content(@PathVariable Long id) {
        Shell persisted = shellService.activeById(id);
        if (persisted != null) {
            return ResponseEntity.ok(persisted.getGraphXml());
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id")
    @GetMapping("/shells/{id}")
    public ResponseEntity<List<ShellVo>> shells(@PathVariable Long id) {
        List<Shell> shells = shellService.all(id, null);
        return ResponseEntity.ok(shellConverter.convert(shells));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#projectId")
    @GetMapping("/shells/{projectId}/{parentId}")
    public ResponseEntity<List<ShellVo>> shells(@PathVariable Long projectId, @PathVariable Long parentId) {
        List<Shell> shells = shellService.all(projectId, parentId);
        return ResponseEntity.ok(shellConverter.convert(shells));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#payload.id", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/shell/publish")
    public ResponseEntity<?> publish(@RequestBody CrudDto payload) {
        Shell persisted = shellService.activeById(payload.getId());
        if (persisted != null) {
            if (persisted.getExecutable()) {
                try {
                    shellPublishService.save(persisted, payload.getPayload());
                    ShellVo shellVo = shellConverter.convert(persisted);
                    return ResponseEntity.ok(shellVo);
                } catch (RecordsNotMatchException e) {
                    return ApiResponses.badRequest(Constant.EXCEPTION_RECORDS_NOT_MATCH, e.getMessage());
                }
            }
            return ApiResponses.badRequest(Constant.EXCEPTION_ETL_GRAMMAR);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/shell")
    public ResponseEntity<?> save(@RequestBody ShellDto shellDto) {
        Shell shell;
        if (shellDto.getId() != null) {
            shell = shellService.activeById(shellDto.getId());
            if (shell == null) {
                return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
            }
            permissionService.checkPermission(shell.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
            BeanUtils.copyProperties(shellDto, shell, "xml", "projectId");
        } else {
            permissionService.checkPermission(shellDto.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
            shell = new Shell();
            BeanUtils.copyProperties(shellDto, shell, "xml");
        }
        try {
            shellService.save(shell);
            return ResponseEntity.ok(shell);
        } catch (DuplicateKeyException e) {
            return ApiResponses.conflict(Constant.EXCEPTION_DUPLICATED, shellDto.getName());
        } catch (XmlParseException e) {
            return ApiResponses.badRequest(Constant.EXCEPTION_XML_PARSE);
        } catch (ConvertException e) {
            return ApiResponses.internalError(Constant.EXCEPTION_PLUGIN_CONVERT, e.getMessage());
        }
    }

    @PostMapping("/moveShells/{parentId}")
    public ResponseEntity<?> save(@PathVariable Long parentId, @RequestBody List<ShellDto> shellDtoList) {
        List<Long> requestedIds = shellDtoList.stream().map(ShellDto::getId).filter(Objects::nonNull).collect(Collectors.toList());
        if (requestedIds.size() != shellDtoList.size()) {
            return ApiResponses.badRequest(Constant.EXCEPTION_DATA);
        }
        Shell parent = null;
        if (parentId > 0) {
            parent = shellService.activeById(parentId);
            if (parent == null) {
                return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
            }
            permissionService.checkPermission(parent.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
        }
        List<Shell> shells = shellService.listByIds(requestedIds);
        if (shells.size() != requestedIds.size()) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        List<Long> idList = new ArrayList<>();
        for (Shell shell : shells) {
            if (!Constant.ACTIVE.equals(shell.getStatus())) {
                return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
            }
            if (parent != null && !Objects.equals(shell.getProjectId(), parent.getProjectId())) {
                return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
            }
            permissionService.checkPermission(shell.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
            idList.add(shell.getId());
        }
        shellService.move(parentId, idList);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/shell/content")
    public ResponseEntity<?> content(@RequestBody ShellDto shellDto) {
        if (shellDto.getId() != null) {
            Shell persisted = shellService.activeById(shellDto.getId());
            if (persisted != null) {
                permissionService.checkPermission(persisted.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
                persisted.setContent(shellDto.getContent());
                try {
                    shellService.save(persisted);
                } catch (XmlParseException e) {
                    return ApiResponses.badRequest(Constant.EXCEPTION_XML_PARSE);
                } catch (ConvertException e) {
                    return ApiResponses.internalError(Constant.EXCEPTION_PLUGIN_CONVERT, e.getMessage());
                }
                return ResponseEntity.ok(shellConverter.convert(persisted));
            }
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/shell/content/versioned")
    public ResponseEntity<?> versionedContent(
            @Valid @RequestBody ShellContentSaveRequest request) {
        try {
            Shell saved = shellService.saveContent(
                    request.getId(), request.getContent(), request.getVersion());
            if (saved == null) {
                return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
            }
            return ResponseEntity.ok(shellConverter.convert(saved));
        } catch (OptimisticLockingFailureException conflict) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", conflict.getMessage()));
        } catch (XmlParseException e) {
            return ApiResponses.badRequest(Constant.EXCEPTION_XML_PARSE);
        } catch (ConvertException e) {
            return ApiResponses.internalError(
                    Constant.EXCEPTION_PLUGIN_CONVERT, e.getMessage());
        }
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @DeleteMapping("/shell/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        Shell persisted = shellService.activeById(id);
        if (persisted != null) {
            shellService.delete(persisted.getProjectId(), Collections.singletonList(persisted.getId()));
            return ResponseEntity.ok().build();
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }
}
