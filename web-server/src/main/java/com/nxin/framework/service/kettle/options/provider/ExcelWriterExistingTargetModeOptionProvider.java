package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Excel Writer 节点中"目标文件已存在"时的处理策略。
 */
@Component
public class ExcelWriterExistingTargetModeOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "excel-writer.existing-target-modes";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "新建文件",
                        "new",
                        "目标文件已存在时丢弃旧文件，重新创建新文件。"
                ),
                OptionItems.of(
                        "复用文件",
                        "reuse",
                        "目标文件已存在时复用现有文件，向其中追加新 Sheet 或覆盖同名 Sheet。"
                )
        );
    }
}
