package com.nxin.framework.service.ai.intent.contract;

import java.util.List;

public record AiIntentContractValidation(
        boolean valid,
        List<String> errors,
        List<String> warnings
) {
    public AiIntentContractValidation {
        errors = errors == null ? List.of() : List.copyOf(errors);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public static AiIntentContractValidation ok() {
        return new AiIntentContractValidation(true, List.of(), List.of());
    }

    public static AiIntentContractValidation valid(List<String> warnings) {
        return new AiIntentContractValidation(true, List.of(), warnings);
    }

    public static AiIntentContractValidation invalid(List<String> errors) {
        return new AiIntentContractValidation(false, errors, List.of());
    }
}
