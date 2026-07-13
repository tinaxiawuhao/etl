package com.nxin.framework.controller.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.auth.PrivilegeConverter;
import com.nxin.framework.converter.bean.auth.ResourceConverter;
import com.nxin.framework.converter.bean.auth.UserConverter;
import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.dto.auth.GrantDto;
import com.nxin.framework.entity.auth.Privilege;
import com.nxin.framework.entity.auth.Resource;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.service.auth.AuthorizationManagementService;
import com.nxin.framework.service.auth.PrivilegeService;
import com.nxin.framework.service.auth.ResourceService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.auth.PrivilegeVo;
import com.nxin.framework.vo.auth.ResourceVo;
import com.nxin.framework.vo.auth.UserVo;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping
@SaCheckPermission(value = {"ROOT", "PRIVILEGE"}, mode = SaMode.OR)
public class PrivilegeController {
    @Autowired
    private PrivilegeService privilegeService;
    @Autowired
    private ResourceService resourceService;
    @Autowired
    private AuthorizationManagementService authorizationManagementService;
    private final static BeanConverter<ResourceVo, Resource> resourceConverter = new ResourceConverter();
    private final static BeanConverter<PrivilegeVo, Privilege> privilegeConverter = new PrivilegeConverter();
    private final static BeanConverter<UserVo, User> userConverter = new UserConverter();

    @GetMapping("/resources/{userId}")
    public ResponseEntity<List<ResourceVo>> resources(@PathVariable Long userId) {
        List<Resource> resources = resourceService.findByUserId(userId);
        List<ResourceVo> resourceVos = resourceConverter.convert(resources);
        return ResponseEntity.ok(resourceVos);
    }

    @PostMapping("/resources")
    public ResponseEntity<List<ResourceVo>> resources(@RequestBody CrudDto crudDto) {
        if (StringUtils.hasLength(crudDto.getPayload())) {
            LambdaQueryWrapper<Resource> resourceLambdaQueryWrapper = new LambdaQueryWrapper<>();
            resourceLambdaQueryWrapper.eq(Resource::getStatus, Constant.ACTIVE);
            resourceLambdaQueryWrapper.likeRight(Resource::getName, crudDto.getPayload());
            List<Resource> resources = resourceService.list(resourceLambdaQueryWrapper);
            return ResponseEntity.ok(resourceConverter.convert(resources));
        }
        return ResponseEntity.ok(Collections.emptyList());
    }

    @GetMapping("/privileges/resource/{resourceId}")
    public ResponseEntity<List<PrivilegeVo>> privilegesByResource(@PathVariable Long resourceId) {
        LambdaQueryWrapper<Privilege> privilegeLambdaQueryWrapper = new LambdaQueryWrapper<>();
        privilegeLambdaQueryWrapper.eq(Privilege::getStatus, Constant.ACTIVE);
        privilegeLambdaQueryWrapper.eq(Privilege::getResourceId, resourceId);
        List<Privilege> privileges = privilegeService.list(privilegeLambdaQueryWrapper);
        return ResponseEntity.ok(privilegeConverter.convert(privileges));
    }

    @PostMapping("/privileges")
    public ResponseEntity<PageVo<PrivilegeVo>> privileges(@RequestBody CrudDto crudDto) {
        User loginUser = authorizationManagementService.currentUser();
        IPage<Privilege> page = privilegeService.search(crudDto.getPayload(), loginUser.getId(), crudDto.getPageNo(), crudDto.getPageSize());
        if (!page.getRecords().isEmpty()) {
            List<Long> resourceIdList = page.getRecords().stream().map(Privilege::getResourceId).distinct().collect(Collectors.toList());
            List<Resource> resourceList = resourceService.findAllByIdIn(resourceIdList);
            Map<Long, Resource> resourceMap = resourceList.stream().collect(Collectors.toMap(Resource::getId, v -> v));
            List<PrivilegeVo> privilegeVos = privilegeConverter.convert(page.getRecords());
            privilegeVos.forEach(item -> {
                item.setDescription(resourceMap.getOrDefault(item.getResourceId(), new Resource()).getCategory());
            });
            return ResponseEntity.ok(new PageVo<>(page.getTotal(), privilegeVos));
        }
        return ResponseEntity.ok(new PageVo<>(0, Collections.emptyList()));
    }

    @GetMapping("/privileges/user/{userId}")
    public ResponseEntity<List<PrivilegeVo>> privilegesByUser(@PathVariable Long userId) {
        List<Privilege> grantedPrivileges = privilegeService.findByUserId(userId);
        return ResponseEntity.ok(privilegeConverter.convert(grantedPrivileges));
    }

    @PostMapping("/grantByResource")
    public ResponseEntity<?> grantByResource(@RequestBody List<GrantDto> grantDtos) {
        authorizationManagementService.checkGrantByResource(grantDtos);
        privilegeService.grantByResource(grantDtos);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/grant")
    public ResponseEntity<?> grant(@RequestBody List<GrantDto> grantDtos) {
        authorizationManagementService.checkGrantPrivileges(grantDtos);
        privilegeService.grant(grantDtos);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/grant/{resourceCategory}/{resourceLevel}/{resourceCode}")
    public ResponseEntity<List<UserVo>> grantUsers(@PathVariable String resourceCategory, @PathVariable String resourceLevel, @PathVariable String resourceCode) {
        List<User> members = authorizationManagementService.grantUsersByResource(resourceCode, resourceCategory, resourceLevel);
        List<UserVo> usersVo = new ArrayList<>();
        if (!members.isEmpty()) {
            for (User member : members) {
                List<Privilege> privileges = privilegeService.findByUserAndResource(member.getId(), resourceCode, resourceCategory, resourceLevel, null);
                for (Privilege privilege : privileges) {
                    UserVo userVo = userConverter.convert(member);
                    usersVo.add(userVo);
                    userVo.setRw(privilege.getCategory());
                }
            }
        }
        return ResponseEntity.ok(usersVo);
    }

    @GetMapping("/grant/{privilegeId}")
    public ResponseEntity<List<UserVo>> grantUsers(@PathVariable Long privilegeId) {
        List<User> members = authorizationManagementService.grantUsersByPrivilege(privilegeId);
        List<UserVo> usersVo = userConverter.convert(members);
        return ResponseEntity.ok(usersVo);
    }

    @DeleteMapping("/grant/{resourceCategory}/{resourceLevel}/{resourceCode}/{userId}/{privilegeCategory}")
    public ResponseEntity<List<UserVo>> deleteUser(@PathVariable String resourceCategory, @PathVariable String resourceLevel, @PathVariable String resourceCode, @PathVariable("userId") Long userId, @PathVariable("privilegeCategory") String privilegeCategory) {
        authorizationManagementService.checkDeleteUserFromResource(resourceCode, resourceCategory, resourceLevel, userId);
        privilegeService.deletePrivilegesByResourceAndUser(resourceCode, resourceCategory, resourceLevel, Collections.singletonList(userId), privilegeCategory);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/grant/{privilegeId}/{userId}")
    public ResponseEntity<List<UserVo>> deleteUser(@PathVariable Long privilegeId, @PathVariable("userId") Long userId) {
        authorizationManagementService.checkDeleteUserByPrivilege(privilegeId, userId);
        Privilege deleted = new Privilege();
        deleted.setId(privilegeId);
        privilegeService.deleteGrantedPrivileges(userId, Collections.singletonList(deleted));
        return ResponseEntity.ok().build();
    }
}
