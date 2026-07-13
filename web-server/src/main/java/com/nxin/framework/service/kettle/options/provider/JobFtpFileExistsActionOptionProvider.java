package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Job 级 FTP 作业项中"目标文件已存在"时的处理策略。
 */
@Component
public class JobFtpFileExistsActionOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "job-ftp.file-exists-actions";
    }

    @Override
    public List<KettleOptionItem> options() {
        return List.of(
                OptionItems.of(
                        "跳过",
                        "0",
                        "目标文件已存在时直接跳过，不下载也不报错。"
                ),
                OptionItems.of(
                        "生成唯一文件名",
                        "1",
                        "目标文件已存在时自动在文件名后加序号生成新文件。"
                ),
                OptionItems.of(
                        "失败",
                        "2",
                        "目标文件已存在时让作业报错终止。"
                )
        );
    }
}
