package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 字符串两端空白裁剪方式。
 * 控制字段值在写入下一节点前是否去掉首尾空白字符。
 */
@Component
public class TrimTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "value-meta.trim-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("不处理", "none", "保留字段原始值，不做任何裁剪，常用于数据原样透传。"),
                OptionItems.of("去左侧", "left", "只去掉字段值开头的空白字符（半角空格、Tab 等），保留尾部。"),
                OptionItems.of("去右侧", "right", "只去掉字段值结尾的空白字符，保留开头。"),
                OptionItems.of("去两端", "both", "同时去掉字段值开头和结尾的空白字符，最常用。")
        );
    }
}
