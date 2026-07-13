package com.nxin.framework.security.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireResourcePermission {
    String category();

    String level() default "2";

    String code();

    ResourcePrivilege privilege() default ResourcePrivilege.READ;

    Class<? extends ResourcePermissionResolver> resolver() default DirectResourcePermissionResolver.class;
}
