package com.nxin.framework.dto.ai;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.Map;

public final class AiChatDtos {
    private AiChatDtos() {
    }

    @Data
    public static class Chat {
        private Long sessionId;
        private Long shellId;
        private Long projectId;
        private Long datasourceId;
        @NotBlank
        private String requestId;
        @NotBlank
        private String message;
        private Integer shellVersion;
        private String canvasSnapshot;
        private String transparencyLevel;
        private Boolean systemAction;
        private String orchestrationStage;
        private Map<String, Object> orchestrationContext;
        private ClarificationAnswer clarificationAnswer;
        private List<Map<String, Object>> repairActions;
        private Map<String, Object> repairPlan;
    }

    @Data
    public static class ClarificationAnswer {
        private String questionId;
        private String memoryType;
        private String selectedValue;
        private String selectedLabel;
        private Map<String, Object> metadata;
    }

    @Data
    public static class Interrupt {
        @NotBlank
        private String requestId;
        private String partialContent;
    }
}
