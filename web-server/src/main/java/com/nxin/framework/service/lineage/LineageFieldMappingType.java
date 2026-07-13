package com.nxin.framework.service.lineage;

public enum LineageFieldMappingType {
    DIRECT("直接映射"),
    EXPRESSION("表达式"),
    CONSTANT("常量"),
    AGGREGATE("聚合"),
    UNKNOWN("未知");

    private final String label;

    LineageFieldMappingType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static String labelOf(String code) {
        if (code == null) {
            return null;
        }
        for (LineageFieldMappingType type : values()) {
            if (type.name().equalsIgnoreCase(code)) {
                return type.getLabel();
            }
        }
        return code;
    }
}
