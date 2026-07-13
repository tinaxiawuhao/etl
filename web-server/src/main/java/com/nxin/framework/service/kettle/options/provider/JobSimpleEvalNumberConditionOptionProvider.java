package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.job.entries.simpleeval.JobEntrySimpleEval;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Simple Evaluation 作业项中数字类型字段的比较条件。
 */
@Component
public class JobSimpleEvalNumberConditionOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-simple-eval.number-conditions";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("等于", "equal", "数值相等。"),
                OptionItems.of("不等于", "unequal", "数值不相等。"),
                OptionItems.of("小于", "smaller", "字段值小于给定值。"),
                OptionItems.of("大于", "greater", "字段值大于给定值。"),
                OptionItems.of("区间内", "between", "字段值落在两个给定值之间（含端点）。"),
                OptionItems.of("在列表中", "inlist", "字段值出现在给定数值列表中。"),
                OptionItems.of("不在列表中", "notinlist", "字段值不在给定数值列表中。")
        );
    }
}
