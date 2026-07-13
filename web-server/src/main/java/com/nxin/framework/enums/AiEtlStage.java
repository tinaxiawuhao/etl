package com.nxin.framework.enums;

import java.util.Arrays;

public enum AiEtlStage {
    PLAN_FLOW,
    ASK_FLOW_CLARIFICATION,
    RETRIEVE_EXAMPLES,
    GENERATE_CANVAS,
    MATCH_TABLES,
    CONFIRM_TABLES,
    MATCH_FIELDS,
    CONFIRM_FIELDS,
    REFINE_CANVAS,
    VALIDATE_OUTPUT,
    DONE,
    FAILED;

    public static AiEtlStage from(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(stage -> stage.name().equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElse(null);
    }
}
