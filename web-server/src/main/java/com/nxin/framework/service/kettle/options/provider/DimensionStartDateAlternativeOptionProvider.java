package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.dimensionlookup.DimensionLookupMeta;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Dimension Lookup（维度查找/慢变维）节点中历史记录的起始日期取值方式。
 * 决定维度行第一次出现时如何初始化"生效起始时间"。
 */
@Component
public class DimensionStartDateAlternativeOptionProvider
        implements KettleOptionProvider {
    @Override
    public String key() {
        return "dimension-lookup.start-date-alternatives";
    }

    @Override
    public List<KettleOptionItem> options() {
        List<KettleOptionItem> options = new ArrayList<>(4);
        for (int type = DimensionLookupMeta.START_DATE_ALTERNATIVE_SYSDATE;
             type <= DimensionLookupMeta.START_DATE_ALTERNATIVE_COLUMN_VALUE;
             type++) {
            options.add(build(type));
        }
        return List.copyOf(options);
    }

    private static KettleOptionItem build(int type) {
        return OptionItems.of(
                labelFor(type),
                String.valueOf(type),
                descriptionFor(type)
        );
    }

    private static String labelFor(int type) {
        return switch (type) {
            case 1 -> "系统当前时间";
            case 2 -> "管道起点时间";
            case 3 -> "空值";
            case 4 -> "源字段值";
            default -> "未知";
        };
    }

    private static String descriptionFor(int type) {
        return switch (type) {
            case 1 -> "用数据库当前时间作为该维度的生效起始时间。";
            case 2 -> "用转换启动那一刻的时间作为起始时间。";
            case 3 -> "起始时间记为 NULL，常配合后续 SQL 处理。";
            case 4 -> "从输入流指定字段读取时间值作为起始时间。";
            default -> "维度起始日期取值方式之一。";
        };
    }
}
