package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 过滤/筛选条件中的比较函数。
 * 用于 FilterRows、Calculator 等节点中"字段 与 字段/常量"的比较关系。
 */
@Component
public class ConditionFunctionOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "condition.functions";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("等于", "=", "左侧值等于右侧值，字符串区分大小写。"),
                OptionItems.of("不等于", "<>", "左侧值不等于右侧值时为真。"),
                OptionItems.of("小于", "<", "左侧数值小于右侧数值。"),
                OptionItems.of("小于等于", "<=", "左侧数值小于或等于右侧数值。"),
                OptionItems.of("大于", ">", "左侧数值大于右侧数值。"),
                OptionItems.of("大于等于", ">=", "左侧数值大于或等于右侧数值。"),
                OptionItems.of("模糊匹配", "LIKE", "使用 SQL LIKE 模式匹配，% 匹配任意字符、_ 匹配单个字符。"),
                OptionItems.of("区间", "BETWEEN", "左侧值落在右侧给定的最小值与最大值之间（含端点）。"),
                OptionItems.of("为空", "IS NULL", "左侧值为 NULL 时为真。"),
                OptionItems.of("非空", "IS NOT NULL", "左侧值不为 NULL 时为真。"),
                OptionItems.of("在列表中", "IN LIST", "左侧值出现在右侧用分号分隔的列表中。"),
                OptionItems.of("正则匹配", "REGEXP", "左侧值匹配右侧给出的正则表达式。"),
                OptionItems.of("不为真", "NOT NULL", "用于布尔字段，值非空且为 false 时为真。")
        );
    }
}
