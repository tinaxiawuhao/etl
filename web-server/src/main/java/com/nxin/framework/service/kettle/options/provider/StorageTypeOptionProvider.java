package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Value 字段在内存中的存储方式。
 * 决定 Kettle 内部如何保存一个字段（普通对象 / 二进制字符串 / 索引化）。
 */
@Component
public class StorageTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "value-meta.storage-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "普通对象",
                        "normal",
                        "字段以普通 Java 对象形式存储，存取最直观，占用内存较多。"
                ),
                OptionItems.of(
                        "二进制字符串",
                        "binary-string",
                        "字段以字节数组形式存储，跨数据库迁移时类型稳定。"
                ),
                OptionItems.of(
                        "索引化",
                        "indexed",
                        "Kettle 在内存中维护索引，适合需要按值频繁查找的场景。"
                )
        );
    }
}
