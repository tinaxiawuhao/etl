package com.nxin.framework.dto.kettle;

public final class KettleOptionItem {
    private final String label;
    private final Object value;
    private final String description;

    public KettleOptionItem(String label, Object value, String description) {
        this.label = label;
        this.value = value;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public Object getValue() {
        return value;
    }

    public String getDescription() {
        return description;
    }
}
