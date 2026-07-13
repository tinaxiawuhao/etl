package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 节点中"数字格式"字段下拉可用的格式字符串。
 */
@Component
public class ConversionNumberFormatOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "conversion.number-formats";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("0", "0", "整数，无小数无千分位，例如 123。"),
                OptionItems.of("0.00", "0.00", "固定两位小数，例如 123.45。"),
                OptionItems.of("0.0000", "0.0000", "固定四位小数，常用于汇率。"),
                OptionItems.of("#,##0", "#,##0", "带千分位的整数，例如 1,234,567。"),
                OptionItems.of("#,##0.00", "#,##0.00", "带千分位和两位小数。"),
                OptionItems.of("#,##0.###", "#,##0.###", "带千分位、最多三位小数，自动去掉无意义的零。"),
                OptionItems.of("0.00%", "0.00%", "百分比格式，自动乘以 100 并加 %。"),
                OptionItems.of("$#,##0.00", "$#,##0.00", "美元货币格式。"),
                OptionItems.of("¥#,##0.00", "¥#,##0.00", "人民币货币格式。")
        );
    }
}
