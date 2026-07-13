package com.nxin.framework.dto.ai;

import lombok.Data;
import java.util.Map;

@Data
public class FormSuggestionRequest {
    private String requestId;
    private String componentType;
    private Long datasourceId;
    private Map<String, Object> currentForm;
    private Map<String, Object> suggestedForm;
    private String flowPlanReason;
    private String flowStepPurpose;
    private String originalUserMessage;
    private String userMessage;
    private Map<String, Object> flowPlanContext;
    private Map<String, Object> nodeContext;
    private Map<String, Object> nodeIntent;
}
