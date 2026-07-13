package com.nxin.framework.controller.basic;

import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.base.ProjectConverter;
import com.nxin.framework.dto.basic.ProjectDto;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.entity.basic.Project;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.service.auth.UserService;
import com.nxin.framework.service.basic.ProjectService;
import com.nxin.framework.vo.basic.ProjectVo;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

@SaCheckPermission(value = {"ROOT", "PROJECT"}, mode = SaMode.OR)
@RestController
@RequestMapping
public class ProjectController {
    @Autowired
    private ProjectService projectService;
    @Autowired
    private UserService userService;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private PermissionService permissionService;

    private static final BeanConverter<ProjectVo, Project> projectConverter = new ProjectConverter();

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#id")
    @GetMapping("/project/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Project project = projectService.one(id);
        if (project != null) {
            return ResponseEntity.ok(projectConverter.convert(project));
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/projects")
    public ResponseEntity<List<ProjectVo>> projects(@RequestBody ProjectDto projectDto) {
        List<Long> projectIdList = permissionQueryService.readableProjectIds();
        List<Project> projects = projectService.search(projectIdList, projectDto.getPayload());
        List<ProjectVo> projectsVo = projectConverter.convert(projects);
        return ResponseEntity.ok(projectsVo);
    }

    @PostMapping("/project")
    public ResponseEntity<ProjectVo> save(@RequestBody ProjectDto projectDto) {
        if (projectDto.getId() != null) {
            permissionService.checkPermission(projectDto.getId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
        }
        Project project = new Project();
        BeanUtils.copyProperties(projectDto, project);
        projectService.save(project);
        return ResponseEntity.ok(projectConverter.convert(project));
    }

    @DeleteMapping("/project/{id}")
    public ResponseEntity<?> delete(@PathVariable("id") Long id) {
        User loginUser = permissionService.currentUser();
        Project persisted = projectService.one(id);
        if (persisted != null && Objects.equals(loginUser.getId(), persisted.getUserId())) { // 登陆人为工程拥有人
            List<User> members = userService.findByResource(persisted.getId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, null);
            if (members.size() == 1 && Objects.equals(members.get(0).getId(), loginUser.getId())) { // 项目成员仅剩负责人自己
                projectService.delete(persisted);
                return ResponseEntity.ok().build();
            }
            return ApiResponses.forbidden(Constant.EXCEPTION_OWNER);
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @PostMapping("/project/{projectId}/owner/{userId}")
    public ResponseEntity<?> transferProject(@PathVariable("projectId") Long projectId, @PathVariable("userId") Long userId) {
        User loginUser = permissionService.currentUser();
        Project persisted = projectService.one(projectId);
        if (persisted != null && Objects.equals(loginUser.getId(), persisted.getUserId())) { // 登陆人为工程拥有人
            persisted.setUserId(userId);
            projectService.save(persisted);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @PostMapping("/project/quit/{projectId}")
    public ResponseEntity<?> quitProject(@PathVariable("projectId") Long projectId) {
        User loginUser = permissionService.currentUser();
        Project persisted = projectService.one(projectId);
        if (persisted != null && !Objects.equals(loginUser.getId(), persisted.getUserId())) { // 退出人不能为工程拥有人
            projectService.deleteMember(persisted, Collections.singletonList(loginUser.getId()));
            return ResponseEntity.ok().build();
        }
        return ApiResponses.forbidden(Constant.EXCEPTION_OWNER);
    }
}
