package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 节点中"日期格式"字段下拉可用的格式字符串。
 */
@Component
public class ConversionDateFormatOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "conversion.date-formats";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of("yyyy-MM-dd", "yyyy-MM-dd", "年-月-日，例如 2026-07-06。"),
                OptionItems.of("yyyy/MM/dd", "yyyy/MM/dd", "年/月/日，例如 2026/07/06。"),
                OptionItems.of("dd/MM/yyyy", "dd/MM/yyyy", "日/月/年，例如 06/07/2026。"),
                OptionItems.of("MM/dd/yyyy", "MM/dd/yyyy", "月/日/年，例如 07/06/2026。"),
                OptionItems.of("yyyyMMdd", "yyyyMMdd", "紧凑型 8 位日期，例如 20260706。"),
                OptionItems.of("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm:ss", "带时分秒的完整时间戳。"),
                OptionItems.of("yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss", "斜杠分隔的日期时间。"),
                OptionItems.of("yyyy-MM-dd HH:mm:ss.SSS", "yyyy-MM-dd HH:mm:ss.SSS", "含毫秒的时间戳。"),
                OptionItems.of("HH:mm:ss", "HH:mm:ss", "纯时分秒。"),
                OptionItems.of("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "ISO-8601 标准时间格式。")
        );
    }
}
