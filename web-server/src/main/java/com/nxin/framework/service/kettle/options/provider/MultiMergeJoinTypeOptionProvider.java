package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Multi Merge Join（多路合并连接）节点支持的连接类型。
 * 与 Merge Join 类似，但支持两个以上输入流同时合并。
 */
@Component
public class MultiMergeJoinTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "multi-merge-join.types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("内连接", "INNER", "只输出所有输入流都能匹配的记录。"),
                OptionItems.of("全外连接", "FULL OUTER", "输出所有输入流的全部记录，无匹配的字段填 NULL。"),
                OptionItems.of("左外连接", "LEFT OUTER", "以第一个输入流为基准，其他流无匹配时填 NULL。"),
                OptionItems.of("右外连接", "RIGHT OUTER", "以最后一个输入流为基准，其他流无匹配时填 NULL。")
        );
    }
}
