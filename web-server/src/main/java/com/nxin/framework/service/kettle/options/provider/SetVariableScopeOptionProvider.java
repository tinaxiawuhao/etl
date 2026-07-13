package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Set Variable（设置变量）节点中变量可见范围。
 * 决定变量在哪个层级的作业/转换中可被访问。
 */
@Component
public class SetVariableScopeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "set-variable.scopes";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "当前JVM",
                        "JVM",
                        "变量写入当前 Java 虚拟机内的根作业中，对所有转换可见。"
                ),
                OptionItems.of(
                        "父作业",
                        "PARENT_JOB",
                        "变量返回到父作业中，父作业及其子作业可访问。"
                ),
                OptionItems.of(
                        "祖父作业",
                        "GP_JOB",
                        "变量返回到祖父作业中，跨更多层级生效。"
                ),
                OptionItems.of(
                        "根作业",
                        "ROOT_JOB",
                        "变量返回到最外层根作业中，所有子层都能访问。"
                )
        );
    }
}
