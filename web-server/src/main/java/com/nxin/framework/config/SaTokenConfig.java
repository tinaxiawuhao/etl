package com.nxin.framework.config;

import cn.dev33.satoken.fun.strategy.SaCorsHandleFunction;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaHttpMethod;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Value("${sa-token.timeout:-1}")
    private long tokenTimeout;

    @Bean
    public SaCorsHandleFunction corsHandle() {
        return (req, res, sto) -> {
            res.setHeader("Access-Control-Allow-Origin", "*")
                    .setHeader("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,PATCH,OPTIONS")
                    .setHeader("Access-Control-Allow-Headers", "*")
                    .setHeader("Access-Control-Expose-Headers", "Authorization")
                    .setHeader("Access-Control-Max-Age", "3600");

            SaRouter.match(SaHttpMethod.OPTIONS).back();
        };
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        SaInterceptor saInterceptor = new SaInterceptor(handler -> {
                    StpUtil.checkLogin();
                    if (tokenTimeout > 0) {
                        StpUtil.renewTimeout(tokenTimeout);
                    }
                    StpUtil.updateLastActiveToNow();
                }).isAnnotation(true);

        // SseEmitter 完成后 Tomcat 会做 ASYNC re-dispatch，此时 Sa-Token 的
        // ThreadLocal 上下文已清理，再次 checkLogin 会抛异常。
        // 原始请求已通过鉴权，ASYNC dispatch 直接放行。
        registry.addInterceptor(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(@NonNull HttpServletRequest request,
                                             @NonNull HttpServletResponse response,
                                             @NonNull Object handler) throws Exception {
                        if (request.getDispatcherType() == DispatcherType.ASYNC) {
                            return true;
                        }
                        return saInterceptor.preHandle(request, response, handler);
                    }

                    @Override
                    public void postHandle(@NonNull HttpServletRequest request,
                                           @NonNull HttpServletResponse response,
                                           @NonNull Object handler,
                                           ModelAndView modelAndView) throws Exception {
                        if (request.getDispatcherType() != DispatcherType.ASYNC) {
                            saInterceptor.postHandle(request, response, handler, modelAndView);
                        }
                    }

                    @Override
                    public void afterCompletion(@NonNull HttpServletRequest request,
                                                @NonNull HttpServletResponse response,
                                                @NonNull Object handler,
                                                Exception ex) throws Exception {
                        if (request.getDispatcherType() != DispatcherType.ASYNC) {
                            saInterceptor.afterCompletion(request, response, handler, ex);
                        }
                    }
                })
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/error",
                        "/socket/**",
                        "/authenticate",
                        "/sso-relay",
                        "/auth/login",
                        "/auth/logout",
                        "/register",
                        "/forgot",
                        "/reset",
                        "/static/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs/**"
                );
    }
}
