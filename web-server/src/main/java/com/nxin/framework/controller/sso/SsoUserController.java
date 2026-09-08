package com.nxin.framework.controller.sso;

import cn.dev33.satoken.stp.StpUtil;
import com.nxin.framework.entity.auth.Privilege;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.service.auth.PrivilegeService;
import com.nxin.framework.service.auth.ResourceService;
import com.nxin.framework.service.auth.UserService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * MateClaw 账号同步登录端点（服务账号专用）。
 *
 * <p>MateClaw 用户登录 MateClaw 后，由 MateClaw 后端以<b>集成服务账号</b>（ROOT）身份调用
 * {@code POST /sso/sync-login}（body {@code {email, name}}）：
 * <ol>
 *   <li>nxin 中已存在该 email 账号（激活中）→ 直接签发该用户的会话令牌；</li>
 *   <li>不存在 → 同步创建用户（状态激活、初始密码由 {@code init.password} 统一生成，
 *       无需 MateClaw 持有明文密码），并把服务账号的全部资源授权镜像给新用户，
 *       保证新用户在 nxin UI 中能看到与集成视角一致的工程/菜单；再签发会话令牌；</li>
 *   <li>存在但被停用/锁定 → 重新激活后签发（同 email 不重复建号）。</li>
 * </ol>
 *
 * <p>安全：仅允许 ROOT 用户调用（防任意登录用户冒充他人）；nxin 独立部署时本端点
 * 不被调用，用户照常走登录页。
 */
@Slf4j
@RestController
public class SsoUserController {

    @Autowired
    private UserService userService;
    @Autowired
    private ResourceService resourceService;
    @Autowired
    private PrivilegeService privilegeService;

    public record SyncLoginRequest(String email, String name) {
    }

    @PostMapping("/sso/sync-login")
    public ResponseEntity<Map<String, String>> syncLogin(
            @RequestBody(required = false) SyncLoginRequest request,
            HttpServletResponse response) {
        // 1) 调用方必须是 ROOT（集成服务账号）
        String callerLogin = StpUtil.getLoginIdAsString();
        User caller = userService.one(callerLogin);
        if (caller == null || !resourceService.isRoot(caller.getId())) {
            log.warn("[SSO-sync] 非 ROOT 调用被拒绝：{}", callerLogin);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "only root service account allowed"));
        }
        if (request == null || !StringUtils.hasText(request.email())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "email is required"));
        }
        String email = request.email().trim();
        String name = StringUtils.hasText(request.name()) ? request.name().trim() : email;

        // 2) 已有账号（激活）→ 直接登录
        User existing = userService.one(email);
        if (existing == null) {
            // 3) 无激活账号：停用/锁定中的同 email 账号先复活，避免重复建号；否则新建
            User stale = userService.oneIncludeInactive(email);
            if (stale != null) {
                stale.setStatus(Constant.ACTIVE);
                stale.setName(name);
                userService.save(stale);
                existing = stale;
                log.info("[SSO-sync] 复活停用账号 {} (id={})", email, stale.getId());
            } else {
                User created = new User();
                created.setEmail(email);
                created.setName(name);
                userService.save(created);
                existing = created;
                // 4) 镜像服务账号的资源授权，保证新用户在 UI 可见同等工程/菜单
                try {
                    List<Privilege> grants = privilegeService.findByUserId(caller.getId());
                    if (!grants.isEmpty()) {
                        privilegeService.grant(grants, created.getId(), false);
                    }
                    log.info("[SSO-sync] 已同步创建用户 {} (id={})，授权镜像 {} 条", email, created.getId(), grants.size());
                } catch (Exception e) {
                    // 授权镜像失败不回滚用户创建：UI 至少可登录（权限可按需后补）
                    log.warn("[SSO-sync] 用户 {} 授权镜像失败：{}", email, e.toString());
                }
            }
        }

        // 5) 签发该用户的会话令牌（Sa-Token loginId = email）
        StpUtil.login(existing.getEmail());
        String token = StpUtil.getTokenValue();
        log.info("[SSO-sync] 账号同步登录成功：{} (id={})", existing.getEmail(), existing.getId());
        return ResponseEntity.ok(Map.of("token", token));
    }
}
