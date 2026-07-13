package com.nxin.framework.service.ai.orchestration;

import java.util.List;

public record FlowRepairPlan(
        boolean blocked,
        String summary,
        List<FlowRepairAction> actions
) {
    public FlowRepairPlan {
        summary = summary == null ? "" : summary;
        actions = actions == null ? List.of() : List.copyOf(actions);
    }
}
