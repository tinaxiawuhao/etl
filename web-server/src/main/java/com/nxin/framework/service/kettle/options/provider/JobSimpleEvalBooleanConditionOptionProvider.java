package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.job.entries.simpleeval.JobEntrySimpleEval;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Simple Evaluation 作业项中布尔类型字段的比较条件。
 */
@Component
public class JobSimpleEvalBooleanConditionOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-simple-eval.boolean-conditions";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("为真", "true", "布尔值为真（true/yes/1）时条件成立。"),
                OptionItems.of("为假", "false", "布尔值为假（false/no/0）时条件成立。")
        );
    }
}
