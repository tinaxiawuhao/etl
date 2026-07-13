package com.nxin.framework.kettle;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record StepFields(
        List<String> inputFields,
        List<String> outputFields,
        String error,
        List<String> fieldConflicts
) {
    public StepFields(List<String> inputFields, List<String> outputFields, String error) {
        this(inputFields, outputFields, error, List.of());
    }

    /**
     * 检测字段名列表中的重复项,保留首次出现的顺序。
     * 仅返回出现次数大于 1 的字段名。
     */
    public static List<String> detectFieldConflicts(List<String> fields) {
        if (fields == null || fields.size() < 2) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        Set<String> duplicates = new LinkedHashSet<>();
        for (String field : fields) {
            if (field == null || field.isBlank()) {
                continue;
            }
            if (!seen.add(field)) {
                duplicates.add(field);
            }
        }
        return new ArrayList<>(duplicates);
    }
}
