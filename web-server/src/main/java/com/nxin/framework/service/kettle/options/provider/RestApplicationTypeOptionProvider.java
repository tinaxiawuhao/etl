package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * REST 客户端节点的请求/响应内容类型（Content-Type / Accept）。
 */
@Component
public class RestApplicationTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "rest.application-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("纯文本", "TEXT PLAIN", "text/plain，纯文本格式。"),
                OptionItems.of("JSON", "JSON", "application/json，主流接口数据格式。"),
                OptionItems.of("XML", "XML", "application/xml，传统企业系统常用格式。"),
                OptionItems.of("表单", "URLENCODED", "application/x-www-form-urlencoded，HTML 表单提交格式。"),
                OptionItems.of("二进制", "OCTET_STREAM", "application/octet-stream，任意二进制流，常用于文件下载。")
        );
    }
}
