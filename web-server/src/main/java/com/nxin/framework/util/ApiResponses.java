package com.nxin.framework.util;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 统一 API 响应构建器
 * <p>
 * 将自定义业务码 (Constant.EXCEPTION_*) 映射为标准 HTTP 状态码，
 * 同时在响应体中保留业务码供前端精确判断。
 * <p>
 * 成功响应体格式: {"code": 0, "data": ..., "message": "ok"}
 * 错误响应体格式: {"code": 10001, "message": "..."}
 */
public final class ApiResponses {

    private ApiResponses() {}

    // ── 200 OK ────────────────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> ok(Object data) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", 0);
        body.put("data", data);
        body.put("message", "ok");
        return ResponseEntity.ok(body);
    }

    // ── 401 Unauthorized ──────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> unauthorized(int bizCode) {
        return error(HttpStatus.UNAUTHORIZED, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> unauthorized(int bizCode, String message) {
        return error(HttpStatus.UNAUTHORIZED, bizCode, message);
    }

    // ── 403 Forbidden ─────────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> forbidden(int bizCode) {
        return error(HttpStatus.FORBIDDEN, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> forbidden(int bizCode, String message) {
        return error(HttpStatus.FORBIDDEN, bizCode, message);
    }

    // ── 404 Not Found ─────────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> notFound(int bizCode) {
        return error(HttpStatus.NOT_FOUND, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> notFound(int bizCode, String message) {
        return error(HttpStatus.NOT_FOUND, bizCode, message);
    }

    // ── 400 Bad Request ───────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> badRequest(int bizCode) {
        return error(HttpStatus.BAD_REQUEST, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> badRequest(int bizCode, String message) {
        return error(HttpStatus.BAD_REQUEST, bizCode, message);
    }

    // ── 409 Conflict ──────────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> conflict(int bizCode) {
        return error(HttpStatus.CONFLICT, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> conflict(int bizCode, String message) {
        return error(HttpStatus.CONFLICT, bizCode, message);
    }

    // ── 422 Unprocessable Entity ──────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> unprocessable(int bizCode) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> unprocessable(int bizCode, String message) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, bizCode, message);
    }

    // ── 500 Internal Server Error ─────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> internalError(int bizCode) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> internalError(int bizCode, String message) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, bizCode, message);
    }

    // ── 502 Bad Gateway ───────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> badGateway(int bizCode) {
        return error(HttpStatus.BAD_GATEWAY, bizCode, null);
    }

    public static ResponseEntity<Map<String, Object>> badGateway(int bizCode, String message) {
        return error(HttpStatus.BAD_GATEWAY, bizCode, message);
    }

    // ── Core ──────────────────────────────────────────────────────────────────

    public static ResponseEntity<Map<String, Object>> error(
            HttpStatus httpStatus, int bizCode, String message) {
        if (message != null) {
            return ResponseEntity.status(httpStatus)
                    .body(Map.of("code", bizCode, "message", message));
        }
        return ResponseEntity.status(httpStatus)
                .body(Map.of("code", bizCode));
    }
}
