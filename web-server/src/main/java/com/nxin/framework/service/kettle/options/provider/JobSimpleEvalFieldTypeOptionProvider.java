package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.job.entries.simpleeval.JobEntrySimpleEval;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Simple Evaluation 作业项的字段类型，决定如何解析字段/变量值。
 */
@Component
public class JobSimpleEvalFieldTypeOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-simple-eval.field-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("字符串", "string", "按字符串类型解析并比较。"),
                OptionItems.of("数字", "number", "按数值类型解析，必要时做数值转换。"),
                OptionItems.of("日期时间", "datetime", "按日期时间类型解析，需要配合日期格式。"),
                OptionItems.of("布尔", "boolean", "按布尔值解析，识别 true/false、yes/no 等。")
        );
    }
}
