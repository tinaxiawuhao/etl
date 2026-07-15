package com.nxin.framework.entity.auth;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 用户登录日志
 * </p>
 *
 * @author jesse han
 * @since 2026-07-14
 */
@TableName("auth_login_log")
@Schema(name = "LoginLog对象", description = "用户登录日志")
public class LoginLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "用户ID，登录失败时可能为空")
    private Long userId;

    @Schema(description = "登录账号")
    private String username;

    @Schema(description = "登录时间")
    private LocalDateTime loginTime;

    @Schema(description = "登录IP")
    private String ip;

    @Schema(description = "原始User-Agent")
    private String userAgent;

    @Schema(description = "解析出的浏览器")
    private String browser;

    @Schema(description = "解析出的操作系统")
    private String os;

    @Schema(description = "设备类型: PC/MOBILE/TABLET/BOT")
    private String deviceType;

    @Schema(description = "登录状态: SUCCESS/FAILURE")
    private String status;

    @Schema(description = "说明信息，如失败原因")
    private String message;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(LocalDateTime loginTime) {
        this.loginTime = loginTime;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public String getBrowser() {
        return browser;
    }

    public void setBrowser(String browser) {
        this.browser = browser;
    }

    public String getOs() {
        return os;
    }

    public void setOs(String os) {
        this.os = os;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(String deviceType) {
        this.deviceType = deviceType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    @Override
    public String toString() {
        return "LoginLog{" +
            "id = " + id +
            ", userId = " + userId +
            ", username = " + username +
            ", loginTime = " + loginTime +
            ", ip = " + ip +
            ", userAgent = " + userAgent +
            ", browser = " + browser +
            ", os = " + os +
            ", deviceType = " + deviceType +
            ", status = " + status +
            ", message = " + message +
        "}";
    }
}
