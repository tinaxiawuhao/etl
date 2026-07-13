package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.groupby.GroupByMeta;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * GroupBy（分组聚合）节点的聚合方式。
 * 决定分组后每个分组如何汇总。
 */
@Component
public class GroupByAggregateTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "group-by.aggregate-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        List<KettleOptionItem> options = new ArrayList<>();
        for (int type = 1; type < GroupByMeta.typeGroupCode.length; type++) {
            String code = GroupByMeta.typeGroupCode[type];
            String nativeLabel = GroupByMeta.getTypeDescLong(type);
            if (code != null && !code.isBlank() && nativeLabel != null && !nativeLabel.isBlank()) {
                options.add(build(type, code, nativeLabel));
            }
        }
        return List.copyOf(options);
    }

    private static KettleOptionItem build(int type, String code, String nativeLabel) {
        String label = labelFor(type, nativeLabel);
        return OptionItems.of(label, code, descriptionFor(type));
    }

    private static String labelFor(int type, String fallback) {
        return switch (type) {
            case 1 -> "求和";
            case 2 -> "平均值";
            case 3 -> "中位数";
            case 4 -> "百分位";
            case 5 -> "最小值";
            case 6 -> "最大值";
            case 7 -> "计数(含空)";
            case 8 -> "去重计数";
            case 9 -> "任意值计数";
            case 10 -> "标准差";
            case 11 -> "逗号拼接";
            case 12 -> "自定义拼接";
            case 13 -> "首条(含空)";
            case 14 -> "末条(含空)";
            case 15 -> "首条(去空)";
            case 16 -> "末条(去空)";
            case 17 -> "累计求和";
            case 18 -> "累计平均";
            case 19 -> "累计最小";
            case 20 -> "累计最大";
            case 21 -> "累计计数";
            case 22 -> "累计去重计数";
            default -> fallback;
        };
    }

    private static String descriptionFor(int type) {
        return switch (type) {
            case 1 -> "分组内数值求和。";
            case 2 -> "分组内数值平均值，NULL 不计入。";
            case 3 -> "分组内排序后的中位数。";
            case 4 -> "分组内按百分位取值。";
            case 5 -> "分组内最小值。";
            case 6 -> "分组内最大值。";
            case 7 -> "分组内的行数，含 NULL 行。";
            case 8 -> "分组内去重后的不同值数量。";
            case 9 -> "分组内非空值的数量。";
            case 10 -> "分组内样本标准差。";
            case 11 -> "分组内字符串用英文逗号拼接。";
            case 12 -> "分组内字符串用指定分隔符拼接。";
            case 13 -> "分组内第一条记录，可能为 NULL。";
            case 14 -> "分组内最后一条记录，可能为 NULL。";
            case 15 -> "分组内第一条非 NULL 记录。";
            case 16 -> "分组内最后一条非 NULL 记录。";
            case 17 -> "按数据顺序的累计求和。";
            case 18 -> "按数据顺序的累计平均。";
            case 19 -> "按数据顺序的累计最小值。";
            case 20 -> "按数据顺序的累计最大值。";
            case 21 -> "按数据顺序的累计行数。";
            case 22 -> "按数据顺序的累计去重计数。";
            default -> "Kettle 分组聚合方式之一。";
        };
    }
}
