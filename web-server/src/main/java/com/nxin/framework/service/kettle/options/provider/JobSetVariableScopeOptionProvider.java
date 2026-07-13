package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Job 级 Set Variables（设置变量）作业项的变量可见范围。
 */
@Component
public class JobSetVariableScopeOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-set-variable.scopes";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "当前JVM",
                        "JVM",
                        "变量在整个 JVM 范围内有效，所有运行中的作业都能访问。"
                ),
                OptionItems.of(
                        "当前作业",
                        "CURRENT_JOB",
                        "变量只在当前作业及其后续转换中可见。"
                ),
                OptionItems.of(
                        "父作业",
                        "PARENT_JOB",
                        "变量返回到调用本作业的父作业中。"
                ),
                OptionItems.of(
                        "根作业",
                        "ROOT_JOB",
                        "变量返回到顶层根作业中，跨多层作业生效。"
                )
        );
    }
}
