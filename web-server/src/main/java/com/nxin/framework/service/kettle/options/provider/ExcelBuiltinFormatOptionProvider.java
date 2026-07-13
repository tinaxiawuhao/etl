package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Excel Writer 节点中"单元格格式"下拉可用的 Excel 内置数字格式。
 * 格式代码与 Excel 单元格格式一致。
 */
@Component
public class ExcelBuiltinFormatOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "excel-writer.builtin-formats";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("常规", "General", "Excel 默认通用格式，按值自动选择。"),
                OptionItems.of("0", "0", "整数，无小数。"),
                OptionItems.of("0.00", "0.00", "固定两位小数。"),
                OptionItems.of("#,##0", "#,##0", "带千分位的整数。"),
                OptionItems.of("#,##0.00", "#,##0.00", "带千分位和两位小数。"),
                OptionItems.of("m/d/yy", "m/d/yy", "美式短日期，例如 7/6/26。"),
                OptionItems.of("d-mmm-yy", "d-mmm-yy", "英文短日期带月份缩写，例如 6-Jul-26。"),
                OptionItems.of("h:mm AM/PM", "h:mm AM/PM", "12 小时制时间。"),
                OptionItems.of("h:mm:ss AM/PM", "h:mm:ss AM/PM", "12 小时制含秒。"),
                OptionItems.of("h:mm", "h:mm", "24 小时制时间。"),
                OptionItems.of("h:mm:ss", "h:mm:ss", "24 小时制含秒。"),
                OptionItems.of("m/d/yy h:mm", "m/d/yy h:mm", "日期+时间组合。"),
                OptionItems.of("0%", "0%", "整数百分比。"),
                OptionItems.of("0.00%", "0.00%", "两位小数百分比。"),
                OptionItems.of("@", "@", "纯文本格式，不做任何转换。")
        );
    }
}
