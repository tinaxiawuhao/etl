package com.nxin.framework.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class NxinMetaObjectHandler implements MetaObjectHandler {
    private static final String SYSTEM_OPERATOR = "SYSTEM";

    @Override
    public void insertFill(MetaObject metaObject) {
        this.setFieldValByName("creator", SYSTEM_OPERATOR, metaObject);
        this.setFieldValByName("modifier", SYSTEM_OPERATOR, metaObject);
        this.setFieldValByName("createTime", LocalDateTime.now(), metaObject);
        this.setFieldValByName("modifyTime", LocalDateTime.now(), metaObject);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.setFieldValByName("modifier", SYSTEM_OPERATOR, metaObject);
        this.setFieldValByName("modifyTime", LocalDateTime.now(), metaObject);
    }
}
