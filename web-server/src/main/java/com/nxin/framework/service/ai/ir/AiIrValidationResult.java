package com.nxin.framework.service.ai.ir;

import java.util.List;

public record AiIrValidationResult(
        boolean valid,
        List<String> errors
) {
    public AiIrValidationResult {
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public static AiIrValidationResult ok() {
        return new AiIrValidationResult(true, List.of());
    }

    public static AiIrValidationResult invalid(List<String> errors) {
        return new AiIrValidationResult(false, errors);
    }
}
