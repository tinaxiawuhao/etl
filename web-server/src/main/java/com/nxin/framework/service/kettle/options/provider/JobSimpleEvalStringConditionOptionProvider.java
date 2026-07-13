package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.job.entries.simpleeval.JobEntrySimpleEval;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Simple Evaluation 作业项中字符串类型字段的比较条件。
 */
@Component
public class JobSimpleEvalStringConditionOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-simple-eval.string-conditions";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("等于", "equal", "字符串完全相等。"),
                OptionItems.of("不等于", "unequal", "字符串不相等。"),
                OptionItems.of("包含", "contains", "字段值包含指定子串。"),
                OptionItems.of("不包含", "notcontains", "字段值不包含指定子串。"),
                OptionItems.of("开头为", "startswith", "字段值以指定子串开头。"),
                OptionItems.of("结尾为", "endswith", "字段值以指定子串结尾。"),
                OptionItems.of("正则匹配", "regexp", "字段值匹配给定正则表达式。"),
                OptionItems.of("在列表中", "inlist", "字段值出现在指定列表中。"),
                OptionItems.of("不在列表中", "notinlist", "字段值不在指定列表中。")
        );
    }
}
