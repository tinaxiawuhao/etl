package com.nxin.framework.service.ai.orchestration;

import java.util.List;

public record MetadataCoverageReport(
        int totalUnplanned,
        List<ComponentGap> components
) {
    public MetadataCoverageReport {
        components = components == null ? List.of() : List.copyOf(components);
    }

    public record ComponentGap(
            String componentType,
            int issueCount,
            List<String> sampleNodeIds,
            List<String> metadataPaths,
            List<String> suggestedOperations,
            List<String> reasons
    ) {
        public ComponentGap {
            componentType = componentType == null || componentType.isBlank() ? "UNKNOWN_COMPONENT" : componentType;
            sampleNodeIds = sampleNodeIds == null ? List.of() : List.copyOf(sampleNodeIds);
            metadataPaths = metadataPaths == null ? List.of() : List.copyOf(metadataPaths);
            suggestedOperations = suggestedOperations == null ? List.of() : List.copyOf(suggestedOperations);
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }
    }
}
