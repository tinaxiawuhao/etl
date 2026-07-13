package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Combination Lookup（组合查找/技术键生成）节点的主键生成方式。
 * 决定在没有自然主键时如何为维度行分配唯一技术主键。
 */
@Component
public class TechnicalKeyCreationMethodOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "technical-key.creation-methods";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "自增ID",
                        "autoinc",
                        "由数据库自增列自动生成，要求目标表有 AUTO_INCREMENT / SERIAL / IDENTITY 列。"
                ),
                OptionItems.of(
                        "序列",
                        "sequence",
                        "调用数据库 sequence 对象生成下一个值，要求数据库支持 sequence（如 Oracle、PostgreSQL）。"
                ),
                OptionItems.of(
                        "表最大值",
                        "tablemax",
                        "从指定表中读取当前最大 ID 并加 1，跨数据库通用但有并发风险。"
                )
        );
    }
}
