package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.randomvalue.RandomValueMeta;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Random Value（生成随机值）节点支持的随机值类型。
 * 决定每个新增字段生成哪种随机数据。
 */
@Component
public class RandomValueTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "random-value.types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "随机整数",
                        "1",
                        "生成 0 到 Long.MAX_VALUE 之间的随机整数。"
                ),
                OptionItems.of(
                        "随机UUID",
                        "2",
                        "生成符合 RFC 4122 标准的 UUID 字符串。"
                ),
                OptionItems.of(
                        "随机UUID (无连字符)",
                        "3",
                        "生成不带连字符的 32 位十六进制字符串。"
                ),
                OptionItems.of(
                        "随机HASH MD5",
                        "4",
                        "对种子值做 MD5 哈希，返回十六进制字符串。"
                ),
                OptionItems.of(
                        "随机HASH SHA1",
                        "5",
                        "对种子值做 SHA-1 哈希，返回十六进制字符串。"
                ),
                OptionItems.of(
                        "随机字节",
                        "6",
                        "生成指定长度的随机字节数组，常用于生成随机密钥。"
                ),
                OptionItems.of(
                        "随机HmacMD5",
                        "7",
                        "使用 HMAC-MD5 算法对种子值生成签名。"
                )
        );
    }
}
