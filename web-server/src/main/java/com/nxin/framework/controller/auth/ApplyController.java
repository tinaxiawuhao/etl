package com.nxin.framework.controller.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.auth.ApplyConverter;
import com.nxin.framework.dto.auth.ApplyDto;
import com.nxin.framework.entity.auth.Apply;
import com.nxin.framework.entity.auth.Privilege;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.exception.ExistedException;
import com.nxin.framework.exception.RecordsNotMatchException;
import com.nxin.framework.service.auth.ApplyService;
import com.nxin.framework.service.auth.PrivilegeService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.auth.ApplyVo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 权限申请 前端控制器
 * </p>
 *
 * @author jesse han
 * @since 2025-06-23
 */
@RestController
@SaCheckPermission(value = {"ROOT", "APPLY"}, mode = SaMode.OR)
public class ApplyController {

    @Autowired
    private ApplyService applyService;
    @Autowired
    private PrivilegeService privilegeService;

    private static final BeanConverter<ApplyVo, Apply> applyConverter = new ApplyConverter();

    @GetMapping("/apply/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Apply apply = applyService.oneReadable(id);
        if (apply != null) {
            ApplyVo chartVo = applyConverter.convert(apply);
            return ResponseEntity.ok(chartVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/applyPage")
    public ResponseEntity<PageVo<ApplyVo>> page(@RequestBody ApplyDto applyDto) {
        IPage<Apply> applyIPage = applyService.search(applyDto.getSearchAudit(), applyDto.getCreator(), applyDto.getPageNo(), applyDto.getPageSize());
        List<ApplyVo> applyVos = applyConverter.convert(applyIPage.getRecords());
        if (!applyIPage.getRecords().isEmpty()) {
            LambdaQueryWrapper<Privilege> privilegeLambdaQueryWrapper = new LambdaQueryWrapper<>();
            privilegeLambdaQueryWrapper.in(Privilege::getId, applyIPage.getRecords().stream().map(Apply::getPrivilegeId).collect(Collectors.toList()));
            privilegeLambdaQueryWrapper.eq(Privilege::getStatus, Constant.ACTIVE);
            List<Privilege> privilegeList = privilegeService.list(privilegeLambdaQueryWrapper);
            Map<Long, Privilege> privilegeMap = privilegeList.stream().collect(Collectors.toMap(Privilege::getId, v -> v));
            applyVos.forEach(item -> {
                item.setPrivilegeName(privilegeMap.get(item.getPrivilegeId()).getName());
                item.setPrivilegeCategory(privilegeMap.get(item.getPrivilegeId()).getCategory());
            });
        }
        return ResponseEntity.ok(new PageVo<>(applyIPage.getTotal(), applyVos));
    }

    @PostMapping("/apply")
    public ResponseEntity<?> save(@RequestBody ApplyDto applyDto) {
        Apply apply = new Apply();
        BeanUtils.copyProperties(applyDto, apply);
        apply.setAuditStatus(Constant.AUDIT_STATUS_APPLY);
        try {
            applyService.save(apply);
            return ResponseEntity.ok().build();
        } catch (RecordsNotMatchException e) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        } catch (ExistedException e) {
            return ApiResponses.conflict(Constant.EXCEPTION_DUPLICATED, e.getMessage());
        }
    }

    @PostMapping("/audit")
    public ResponseEntity<ApplyVo> audit(@RequestBody ApplyDto applyDto) {
        applyService.audit(applyDto.getApplyIdList(), applyDto.getAuditStatus());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/apply/{id}")
    public ResponseEntity<ApplyVo> delete(@PathVariable Long id) {
        applyService.deleteByCurrentUser(id);
        return ResponseEntity.ok().build();
    }
}
