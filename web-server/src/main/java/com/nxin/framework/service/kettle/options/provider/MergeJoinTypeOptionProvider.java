package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Merge Join（合并连接）节点支持的连接类型。
 * 决定左右两侧输入流在没有匹配上时如何处理。
 */
@Component
public class MergeJoinTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "merge-join.types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("内连接", "INNER", "只输出左右两侧都能匹配的记录，最常用。"),
                OptionItems.of("左外连接", "LEFT OUTER", "输出左表全部记录，右表无匹配时填充 NULL。"),
                OptionItems.of("右外连接", "RIGHT OUTER", "输出右表全部记录，左表无匹配时填充 NULL。"),
                OptionItems.of("全外连接", "FULL OUTER", "输出左右两表全部记录，无匹配的一侧填充 NULL。")
        );
    }
}
