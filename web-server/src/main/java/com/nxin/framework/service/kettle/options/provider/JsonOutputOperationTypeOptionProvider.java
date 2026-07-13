package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.jsonoutput.JsonOutputMeta;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON Output 节点对每行数据的输出方式。
 * 决定是输出为 JSON 数组、JSON 对象还是不输出。
 */
@Component
public class JsonOutputOperationTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "json-output.operation-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "不输出",
                        "0",
                        "不向目标写入任何内容，常用于占位或调试。"
                ),
                OptionItems.of(
                        "输出为数组",
                        "1",
                        "所有行合并为一个 JSON 数组，例如 [ {行1}, {行2}, ... ]。"
                ),
                OptionItems.of(
                        "输出为对象",
                        "2",
                        "每行单独写成一个 JSON 对象，按行分隔输出。"
                )
        );
    }
}
