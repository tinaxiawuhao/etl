package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.denormaliser.DenormaliserTargetField;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Denormaliser（反规范化/行转列）节点的聚合方式。
 * 当同一关键字段对应多行时，决定如何把这些行合并为单个值。
 */
@Component
public class DenormaliserAggregateTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "denormaliser.aggregate-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        List<KettleOptionItem> options = new ArrayList<>(DenormaliserTargetField.typeAggrDesc.length);
        for (int type = 0; type < DenormaliserTargetField.typeAggrDesc.length; type++) {
            String code = DenormaliserTargetField.getAggregationTypeDesc(type);
            options.add(build(type, code));
        }
        return List.copyOf(options);
    }

    private static KettleOptionItem build(int type, String code) {
        String label = labelFor(type, code);
        return OptionItems.of(label, code, descriptionFor(type));
    }

    private static String labelFor(int type, String fallback) {
        return switch (type) {
            case DenormaliserTargetField.TYPE_AGGR_NONE -> "不聚合";
            case DenormaliserTargetField.TYPE_AGGR_SUM -> "求和";
            case DenormaliserTargetField.TYPE_AGGR_AVERAGE -> "平均值";
            case DenormaliserTargetField.TYPE_AGGR_MIN -> "最小值";
            case DenormaliserTargetField.TYPE_AGGR_MAX -> "最大值";
            case DenormaliserTargetField.TYPE_AGGR_COUNT_ALL -> "计数";
            case DenormaliserTargetField.TYPE_AGGR_CONCAT_COMMA -> "逗号拼接";
            default -> fallback;
        };
    }

    private static String descriptionFor(int type) {
        return switch (type) {
            case DenormaliserTargetField.TYPE_AGGR_NONE -> "同关键字段只保留任意一条，不做合并。";
            case DenormaliserTargetField.TYPE_AGGR_SUM -> "同关键字段的所有值相加。";
            case DenormaliserTargetField.TYPE_AGGR_AVERAGE -> "同关键字段的所有值取平均。";
            case DenormaliserTargetField.TYPE_AGGR_MIN -> "同关键字段的所有值中取最小。";
            case DenormaliserTargetField.TYPE_AGGR_MAX -> "同关键字段的所有值中取最大。";
            case DenormaliserTargetField.TYPE_AGGR_COUNT_ALL -> "同关键字段出现的次数，含 NULL。";
            case DenormaliserTargetField.TYPE_AGGR_CONCAT_COMMA -> "同关键字段的字符串用英文逗号拼接。";
            default -> "Denormaliser 聚合方式之一。";
        };
    }
}
