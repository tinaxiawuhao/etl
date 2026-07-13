package com.nxin.framework.vo.ai;

import lombok.Data;

import java.time.LocalDateTime;

public final class AiChatVos {
    private AiChatVos() {
    }

    @Data
    public static class Session {
        private Long id;
        private Long shellId;
        private Long projectId;
        private String shellCategory;
        private String conversationScope;
        private String componentKey;
        private String componentType;
        private String componentName;
        private String title;
        private Integer currentRound;
        private String orchestrationStage;
        private String orchestrationContext;
        private LocalDateTime lastActiveTime;
    }

    @Data
    public static class Message {
        private Long id;
        private Long sessionId;
        private Integer roundNo;
        private String requestId;
        private String role;
        private String content;
        private String extractedXml;
        private String commandType;
        private String commandPayload;
        private String status;
        private String errorMessage;
        private LocalDateTime createTime;
        private LocalDateTime modifyTime;
    }

    @Data
    public static class History {
        private Long sessionId;
        private Long shellId;
        private String shellName;
        private String shellCategory;
        private Long projectId;
        private String projectName;
        private LocalDateTime lastActiveTime;
        private String accessStatus;
    }
}
