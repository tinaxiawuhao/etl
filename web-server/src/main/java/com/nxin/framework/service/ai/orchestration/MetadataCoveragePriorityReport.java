package com.nxin.framework.service.ai.orchestration;

import java.util.List;

public record MetadataCoveragePriorityReport(
        int totalUnplanned,
        List<ComponentPriority> components
) {
    public MetadataCoveragePriorityReport {
        components = components == null ? List.of() : List.copyOf(components);
    }

    public record ComponentPriority(
            String componentType,
            int issueCount,
            int businessRisk,
            int frontendFormMaturity,
            int metadataEffort,
            int priorityScore,
            List<String> sampleNodeIds,
            List<String> metadataPaths,
            List<String> suggestedOperations,
            List<String> reasons
    ) {
        public ComponentPriority {
            componentType = componentType == null || componentType.isBlank() ? "UNKNOWN_COMPONENT" : componentType;
            sampleNodeIds = sampleNodeIds == null ? List.of() : List.copyOf(sampleNodeIds);
            metadataPaths = metadataPaths == null ? List.of() : List.copyOf(metadataPaths);
            suggestedOperations = suggestedOperations == null ? List.of() : List.copyOf(suggestedOperations);
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }
    }
}
