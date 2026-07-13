package com.nxin.framework.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.nxin.framework.security.auth.LoginContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class NxinMetaObjectHandler implements MetaObjectHandler {

    @Autowired
    private LoginContext loginContext;

    @Override
    public void insertFill(MetaObject metaObject) {
        this.setFieldValByName("creator", loginContext.currentUsername(), metaObject);
        this.setFieldValByName("modifier", loginContext.currentUsername(), metaObject);
        this.setFieldValByName("createTime", LocalDateTime.now(), metaObject);
        this.setFieldValByName("modifyTime", LocalDateTime.now(), metaObject);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.setFieldValByName("modifier", loginContext.currentUsername(), metaObject);
        this.setFieldValByName("modifyTime", LocalDateTime.now(), metaObject);
    }
}
