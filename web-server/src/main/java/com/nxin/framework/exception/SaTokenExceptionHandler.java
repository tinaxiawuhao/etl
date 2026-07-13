package com.nxin.framework.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class SaTokenExceptionHandler {

    @ExceptionHandler({NotLoginException.class})
    public ResponseEntity<Map<String, Object>> handleNotLogin(NotLoginException e) {
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler({NotPermissionException.class})
    public ResponseEntity<Map<String, Object>> handleNotPermission() {
        return ApiResponses.forbidden(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @ExceptionHandler(ResourcePermissionNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleResourcePermissionNotFound() {
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @ExceptionHandler(ForbiddenRemoveSelfException.class)
    public ResponseEntity<Map<String, Object>> handleForbiddenRemoveSelf() {
        return ApiResponses.forbidden(Constant.EXCEPTION_FORBIDDEN_REMOVE_SELF);
    }
}
