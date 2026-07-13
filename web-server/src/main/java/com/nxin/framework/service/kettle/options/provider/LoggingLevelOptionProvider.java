package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.core.logging.LogLevel;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Kettle 运行日志输出级别。
 * 控制转换/作业运行时写入日志的详细程度，级别越高输出越详细，对性能影响也越大。
 */
@Component
public class LoggingLevelOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "logging.levels";
    }

    @Override
    public List<KettleOptionItem> options() {
        return Arrays.stream(LogLevel.values())
                .map(level -> new KettleOptionItem(
                        labelFor(level),
                        level.getLevel(),
                        descriptionFor(level)
                ))
                .toList();
    }

    private static String labelFor(LogLevel level) {
        return switch (level) {
            case ERROR -> "仅错误";
            case MINIMAL -> "极简";
            case BASIC -> "基础";
            case DETAILED -> "详细";
            case DEBUG -> "调试";
            case ROWLEVEL -> "逐行";
            case NOTHING -> "无日志";
        };
    }

    private static String descriptionFor(LogLevel level) {
        return switch (level) {
            case ERROR -> "只记录运行错误，日常生产推荐。";
            case MINIMAL -> "仅记录最关键的运行状态，默认级别。";
            case BASIC -> "记录基本运行步骤和耗时，常规调试使用。";
            case DETAILED -> "记录每个步骤的输入输出概览，定位问题时使用。";
            case DEBUG -> "记录组件内部调试信息，仅排查复杂问题时临时开启。";
            case ROWLEVEL -> "逐行记录数据流内容，性能开销很大，仅用于极端排查。";
            case NOTHING -> "不输出任何日志，仅在性能压测时使用。";
        };
    }
}
