package com.nxin.framework.service.auth;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.auth.LoginLog;
import com.nxin.framework.mapper.auth.LoginLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * <p>
 * 用户登录日志 服务实现类
 * </p>
 *
 * @author jesse han
 * @since 2026-07-14
 */
@Slf4j
@Service
public class LoginLogService extends ServiceImpl<LoginLogMapper, LoginLog> {

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILURE = "FAILURE";

    private static final String DEVICE_PC = "PC";
    private static final String DEVICE_MOBILE = "MOBILE";
    private static final String DEVICE_TABLET = "TABLET";
    private static final String DEVICE_BOT = "BOT";

    /**
     * 异步记录一次登录日志，失败时仅打印告警，不影响登录主流程。
     */
    @Async
    public void record(Long userId, String username, String ip, String userAgent, String status, String message) {
        try {
            LoginLog loginLog = new LoginLog();
            loginLog.setUserId(userId);
            loginLog.setUsername(username);
            loginLog.setLoginTime(LocalDateTime.now());
            loginLog.setIp(ip);
            loginLog.setUserAgent(userAgent);
            loginLog.setBrowser(parseBrowser(userAgent));
            loginLog.setOs(parseOs(userAgent));
            loginLog.setDeviceType(parseDeviceType(userAgent));
            loginLog.setStatus(status);
            loginLog.setMessage(message);
            this.save(loginLog);
        } catch (Exception e) {
            log.warn("Failed to record login log for {}", username, e);
        }
    }

    private String parseBrowser(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return null;
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("edg")) {
            return "Microsoft Edge";
        }
        if (ua.contains("chrome")) {
            return "Chrome";
        }
        if (ua.contains("firefox")) {
            return "Firefox";
        }
        if (ua.contains("safari")) {
            return "Safari";
        }
        if (ua.contains("msie") || ua.contains("trident")) {
            return "Internet Explorer";
        }
        return null;
    }

    private String parseOs(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return null;
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("windows")) {
            return "Windows";
        }
        if (ua.contains("mac os") || ua.contains("macintosh")) {
            return "macOS";
        }
        if (ua.contains("android")) {
            return "Android";
        }
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ios")) {
            return "iOS";
        }
        if (ua.contains("linux")) {
            return "Linux";
        }
        return null;
    }

    private String parseDeviceType(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return DEVICE_PC;
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("bot") || ua.contains("spider") || ua.contains("crawl")) {
            return DEVICE_BOT;
        }
        if (ua.contains("ipad") || ua.contains("tablet")) {
            return DEVICE_TABLET;
        }
        if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
            return DEVICE_MOBILE;
        }
        return DEVICE_PC;
    }
}
