package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.job.entries.simpleeval.JobEntrySimpleEval;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Simple Evaluation（简单求值）作业项的取值来源，决定比较对象是字段还是变量。
 */
@Component
public class JobSimpleEvalValueTypeOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-simple-eval.value-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "字段值",
                        "field",
                        "从前一步骤产生的字段中取值进行比较。"
                ),
                OptionItems.of(
                        "变量值",
                        "variable",
                        "从当前作业/转换中已设置的变量取值进行比较。"
                )
        );
    }
}
