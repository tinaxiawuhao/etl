package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.core.row.ValueMetaInterface;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 字段数据类型。决定字段在内存中如何存储、比较和输出。
 */
@Component
public class ValueMetaTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "value-meta.types";
    }

    @Override
    public List<KettleOptionItem> options() {
        List<KettleOptionItem> options = new ArrayList<>();
        for (int type = ValueMetaInterface.TYPE_NUMBER;
             type <= ValueMetaInterface.TYPE_INET;
             type++) {
            if (type == ValueMetaInterface.TYPE_SERIALIZABLE) {
                continue;
            }
            String name = ValueMetaInterface.getTypeDescription(type);
            if (name != null && !name.isBlank() && !"-".equals(name)) {
                options.add(buildItem(type, name));
            }
        }
        return List.copyOf(options);
    }

    private static KettleOptionItem buildItem(int type, String nativeDesc) {
        String label = labelFor(type, nativeDesc);
        return OptionItems.of(label, nativeDesc, descriptionFor(type));
    }

    private static String labelFor(int type, String nativeDesc) {
        return switch (type) {
            case ValueMetaInterface.TYPE_NUMBER -> "数值";
            case ValueMetaInterface.TYPE_STRING -> "字符串";
            case ValueMetaInterface.TYPE_DATE -> "日期";
            case ValueMetaInterface.TYPE_BOOLEAN -> "布尔";
            case ValueMetaInterface.TYPE_INTEGER -> "整数";
            case ValueMetaInterface.TYPE_BIGNUMBER -> "高精度数值";
            case ValueMetaInterface.TYPE_TIMESTAMP -> "时间戳";
            case ValueMetaInterface.TYPE_INET -> "IP地址";
            default -> nativeDesc;
        };
    }

    private static String descriptionFor(int type) {
        return switch (type) {
            case ValueMetaInterface.TYPE_NUMBER -> "带小数部分的数值（Double），适合金额、比率等需要小数的场景。";
            case ValueMetaInterface.TYPE_STRING -> "任意长度的文本，Kettle 默认类型，几乎所有字段都可被它容纳。";
            case ValueMetaInterface.TYPE_DATE -> "日期时间类型，可按日期格式解析与格式化。";
            case ValueMetaInterface.TYPE_BOOLEAN -> "是/否二值字段。";
            case ValueMetaInterface.TYPE_INTEGER -> "整数（Long），适合 ID、计数等无小数场景。";
            case ValueMetaInterface.TYPE_BIGNUMBER -> "高精度十进制数（BigDecimal），适合金融、税务等不能丢失精度的计算。";
            case ValueMetaInterface.TYPE_TIMESTAMP -> "数据库时间戳类型，含纳秒精度。";
            case ValueMetaInterface.TYPE_INET -> "IPv4/IPv6 地址类型。";
            default -> "Kettle 字段类型之一。";
        };
    }
}
