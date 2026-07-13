package com.nxin.framework.security.permission;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;

@Aspect
@Component
public class ResourcePermissionAspect {
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    @Autowired
    private PermissionService permissionService;
    @Autowired
    private ApplicationContext applicationContext;

    @Around("@annotation(requireResourcePermission)")
    public Object checkResourcePermission(ProceedingJoinPoint joinPoint, RequireResourcePermission requireResourcePermission) throws Throwable {
        String rawCode = resolveCode(joinPoint, requireResourcePermission.code());
        ResourcePermissionResolver resolver = applicationContext.getBean(requireResourcePermission.resolver());
        String resourceCode = resolver.resolve(rawCode);
        permissionService.checkPermission(resourceCode, requireResourcePermission.category(), requireResourcePermission.level(), requireResourcePermission.privilege());
        return joinPoint.proceed();
    }

    private String resolveCode(ProceedingJoinPoint joinPoint, String expression) {
        if (!StringUtils.hasLength(expression)) {
            throw new IllegalArgumentException("Resource permission code expression must not be empty");
        }
        if (!expression.startsWith("#")) {
            return expression;
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        StandardEvaluationContext context = new StandardEvaluationContext();
        Object[] args = joinPoint.getArgs();
        String[] parameterNames = parameterNameDiscoverer.getParameterNames(method);
        for (int i = 0; i < args.length; i++) {
            context.setVariable("p" + i, args[i]);
            context.setVariable("a" + i, args[i]);
            if (parameterNames != null && i < parameterNames.length) {
                context.setVariable(parameterNames[i], args[i]);
            }
        }
        Object value = expressionParser.parseExpression(expression).getValue(context);
        if (value == null) {
            throw new IllegalArgumentException("Resource permission code expression resolved to null: " + expression);
        }
        return String.valueOf(value);
    }
}
