package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.calculator.CalculatorMetaFunction;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Calculator（计算器）节点支持的运算类型。
 * 决定对若干输入字段做哪一种数学或日期运算，输出新字段。
 */
@Component
public class CalculatorTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "calculator.calculation-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        List<KettleOptionItem> options = new ArrayList<>();
        for (int type = 1; type < CalculatorMetaFunction.calc_desc.length; type++) {
            String nativeLabel = CalculatorMetaFunction.getCalcFunctionLongDesc(type);
            if (nativeLabel != null && !nativeLabel.isBlank()) {
                options.add(build(type, nativeLabel));
            }
        }
        return List.copyOf(options);
    }

    private static KettleOptionItem build(int type, String nativeLabel) {
        return OptionItems.of(
                nativeLabel,
                nativeLabel,
                descriptionFor(type, nativeLabel)
        );
    }

    private static String descriptionFor(int type, String nativeLabel) {
        return switch (type) {
            case 1 -> "输出一个固定常量值，常用于补齐字段。";
            case 2 -> "两值相加：A + B。";
            case 3 -> "两值相减：A - B。";
            case 4 -> "两值相乘：A × B。";
            case 5 -> "两值相除：A ÷ B，除数不能为 0。";
            case 6 -> "求平方：A × A。";
            case 7 -> "求平方根，仅适用于非负数。";
            case 8 -> "求幂：A 的 B 次方。";
            case 9 -> "取绝对值。";
            case 10 -> "向上取整。";
            case 11 -> "向下取整。";
            case 12 -> "按指定精度四舍五入。";
            case 13 -> "另一种四舍五入策略，区别在 0.5 时的舍入方向。";
            case 14 -> "空值替换：A 为空时返回 B。";
            case 15 -> "在日期 A 上加 B 天。";
            case 16 -> "提取日期 A 的年份。";
            case 17 -> "提取日期 A 的月份（1-12）。";
            case 18 -> "提取日期 A 的日（1-31）。";
            case 19 -> "提取日期 A 在一年中的第几天。";
            case 20 -> "返回日期 A 是星期几（0-6）。";
            case 21 -> "返回日期 A 在一年中的第几周。";
            case 22 -> "按 ISO-8601 规范返回周数。";
            case 23 -> "按 ISO-8601 规范返回年份。";
            case 24 -> "字节转十六进制字符串。";
            case 25 -> "十六进制字符串转字节。";
            case 26 -> "字符转 Unicode 码点。";
            case 27 -> "Unicode 码点转字符。";
            case 28 -> "按位与。";
            case 29 -> "按位或。";
            case 30 -> "按位异或。";
            case 31 -> "按位取反。";
            case 32 -> "取字符串左侧 N 个字符。";
            case 33 -> "取字符串右侧 N 个字符。";
            case 34 -> "取字符串中间 N 个字符。";
            case 35 -> "取字符串长度（字符数）。";
            case 36 -> "字符串转大写。";
            case 37 -> "字符串转小写。";
            case 38 -> "去掉字符串左侧空白。";
            case 39 -> "去掉字符串右侧空白。";
            case 40 -> "去掉字符串两端空白。";
            case 41 -> "把字符串重复 N 次。";
            case 42 -> "左侧填充到指定长度。";
            case 43 -> "右侧填充到指定长度。";
            case 44 -> "取子字符串。";
            case 45 -> "取模：A mod B（取余）。";
            case 46 -> "用掩码字符串遮挡部分字符。";
            default -> "Kettle 计算器运算之一：" + nativeLabel;
        };
    }
}
