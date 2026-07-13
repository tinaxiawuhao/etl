package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Select Values、String Operations 等节点中字段格式转换的格式字符串。
 * 包含日期格式（yyyy-MM-dd 等）和数字格式（#,##0.### 等）。
 */
@Component
public class ConversionFormatOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "conversion.formats";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "yyyy-MM-dd",
                        "yyyy-MM-dd",
                        "标准短日期格式，例如 2026-07-06。"
                ),
                OptionItems.of(
                        "yyyy/MM/dd HH:mm:ss",
                        "yyyy/MM/dd HH:mm:ss",
                        "斜杠分隔的日期时间，例如 2026/07/06 14:30:25。"
                ),
                OptionItems.of(
                        "yyyyMMdd",
                        "yyyyMMdd",
                        "紧凑型短日期，常用于文件名，例如 20260706。"
                ),
                OptionItems.of(
                        "dd/MM/yyyy",
                        "dd/MM/yyyy",
                        "欧洲习惯的日-月-年格式，例如 06/07/2026。"
                ),
                OptionItems.of(
                        "MM/dd/yyyy",
                        "MM/dd/yyyy",
                        "美式月-日-年格式，例如 07/06/2026。"
                ),
                OptionItems.of(
                        "yyyy-MM-dd HH:mm:ss.SSS",
                        "yyyy-MM-dd HH:mm:ss.SSS",
                        "含毫秒的完整时间戳，常用于日志与接口字段。"
                ),
                OptionItems.of(
                        "HH:mm:ss",
                        "HH:mm:ss",
                        "纯时间格式，例如 14:30:25。"
                ),
                OptionItems.of(
                        "0",
                        "0",
                        "整数显示，无小数无千分位。"
                ),
                OptionItems.of(
                        "0.00",
                        "0.00",
                        "固定两位小数，例如 123.45。"
                ),
                OptionItems.of(
                        "#,##0",
                        "#,##0",
                        "带千分位的整数，例如 12,345。"
                ),
                OptionItems.of(
                        "#,##0.00",
                        "#,##0.00",
                        "带千分位和两位小数，例如 1,234,567.89。"
                ),
                OptionItems.of(
                        "#,##0.###",
                        "#,##0.###",
                        "带千分位、最多三位小数，会去掉无意义的零。"
                ),
                OptionItems.of(
                        "0.00%",
                        "0.00%",
                        "百分比显示，自动乘以 100 并加 %。"
                ),
                OptionItems.of(
                        "yyyy-MM-dd'T'HH:mm:ss",
                        "yyyy-MM-dd'T'HH:mm:ss",
                        "ISO-8601 格式，常用于 JSON 接口字段。"
                )
        );
    }
}
