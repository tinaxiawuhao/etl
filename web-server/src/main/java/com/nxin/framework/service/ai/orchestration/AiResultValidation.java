package com.nxin.framework.service.ai.orchestration;

public record AiResultValidation(
        boolean success,
        String reason
) {
    public static AiResultValidation ok() {
        return new AiResultValidation(true, "");
    }

    public static AiResultValidation invalid(String reason) {
        return new AiResultValidation(false, reason == null ? "" : reason);
    }
}
