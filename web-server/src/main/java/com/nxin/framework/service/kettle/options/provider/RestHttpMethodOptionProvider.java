package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * REST 客户端节点的 HTTP 请求方法。
 */
@Component
public class RestHttpMethodOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "rest.http-methods";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("GET", "GET", "从服务器获取资源，不修改服务器数据，是最常用的查询方法。"),
                OptionItems.of("POST", "POST", "向服务器提交数据，通常用于创建资源或触发动作。"),
                OptionItems.of("PUT", "PUT", "向服务器上传资源，通常用于整体替换指定资源。"),
                OptionItems.of("DELETE", "DELETE", "请求服务器删除指定资源。"),
                OptionItems.of("PATCH", "PATCH", "对资源做局部更新，只传输需要修改的字段。"),
                OptionItems.of("HEAD", "HEAD", "与 GET 相同但不返回响应体，常用于检查资源是否存在或元信息。"),
                OptionItems.of("OPTIONS", "OPTIONS", "查询服务器支持的 HTTP 方法或跨域配置。")
        );
    }
}
