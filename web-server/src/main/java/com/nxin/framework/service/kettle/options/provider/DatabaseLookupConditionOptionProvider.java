package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 数据库查询条件中可用的比较运算符。
 * 用在 DatabaseLookup、TableInput 等节点的 WHERE 条件编辑中。
 */
@Component
public class DatabaseLookupConditionOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "database.lookup-conditions";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("等于", "=", "字段值等于给定值。"),
                OptionItems.of("不等于", "<>", "字段值不等于给定值。"),
                OptionItems.of("小于", "<", "字段值小于给定值（数值或日期）。"),
                OptionItems.of("小于等于", "<=", "字段值小于或等于给定值。"),
                OptionItems.of("大于", ">", "字段值大于给定值。"),
                OptionItems.of("大于等于", ">=", "字段值大于或等于给定值。"),
                OptionItems.of("模糊匹配", "LIKE", "使用 SQL LIKE 模式匹配，% 匹配任意字符、_ 匹配单个字符。"),
                OptionItems.of("区间", "BETWEEN", "字段值落在给定最小值与最大值之间。"),
                OptionItems.of("为空", "IS NULL", "字段值为 NULL。"),
                OptionItems.of("非空", "IS NOT NULL", "字段值不为 NULL。")
        );
    }
}
