package com.nxin.framework.service.ai.orchestration;

import java.util.List;

public record FlowValidationReport(
        boolean success,
        int taskCount,
        int configuredCount,
        List<FlowValidationIssue> issues
) {
    public FlowValidationReport {
        issues = issues == null ? List.of() : List.copyOf(issues);
    }
}
