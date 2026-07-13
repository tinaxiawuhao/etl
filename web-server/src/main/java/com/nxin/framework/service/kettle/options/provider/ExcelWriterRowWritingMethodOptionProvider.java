package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Excel Writer 节点的行写入方式，决定数据写入 Excel 的策略。
 */
@Component
public class ExcelWriterRowWritingMethodOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "excel-writer.row-writing-methods";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "覆盖写入",
                        "overwrite",
                        "每次运行都把目标 Sheet 从头覆盖写，保留最新一次的数据。"
                ),
                OptionItems.of(
                        "追加写入",
                        "push",
                        "把数据追加到现有 Sheet 末尾，不清空历史行。"
                )
        );
    }
}
