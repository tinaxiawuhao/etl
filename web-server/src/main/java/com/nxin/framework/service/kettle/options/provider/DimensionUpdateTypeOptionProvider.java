package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.dimensionlookup.DimensionLookupMeta;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Dimension Lookup（维度查找/慢变维）节点的更新策略。
 * 决定当维度行已存在时如何处理：插入、修改、插入或修改、删除后再插入等。
 */
@Component
public class DimensionUpdateTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "dimension-lookup.update-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        List<KettleOptionItem> options = new ArrayList<>(DimensionLookupMeta.typeDesc.length);
        for (int type = 0; type < DimensionLookupMeta.typeDesc.length; type++) {
            options.add(build(type));
        }
        return List.copyOf(options);
    }

    private static KettleOptionItem build(int type) {
        return OptionItems.of(
                DimensionLookupMeta.getUpdateType(false, type),
                type,
                descriptionFor(type)
        );
    }

    private static String descriptionFor(int type) {
        return switch (type) {
            case 0 -> "维度不存在则插入，存在则更新字段（SCD Type 1）。";
            case 1 -> "用最新值覆盖该关键字段对应的整行历史记录。";
            case 2 -> "保留旧版本，插入新版本（SCD Type 2）。";
            case 3 -> "只在维度不存在时插入新行，存在则跳过。";
            case 4 -> "只在维度存在时更新，不存在则跳过。";
            case 5 -> "按日期范围覆盖历史区间内的相关行。";
            case 6 -> "删除已存在的维度行。";
            default -> "Dimension Lookup 更新策略之一。";
        };
    }
}
