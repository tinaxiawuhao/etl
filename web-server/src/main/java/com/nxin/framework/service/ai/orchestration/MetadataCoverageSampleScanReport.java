package com.nxin.framework.service.ai.orchestration;

import java.util.List;

public record MetadataCoverageSampleScanReport(
        int sampleCount,
        int issueCount,
        int unplannedIssueCount,
        MetadataCoverageReport coverageReport,
        List<SampleSummary> samples
) {
    public MetadataCoverageSampleScanReport {
        coverageReport = coverageReport == null ? new MetadataCoverageReport(0, List.of()) : coverageReport;
        samples = samples == null ? List.of() : List.copyOf(samples);
    }

    public record SampleSummary(
            String sampleId,
            String displayName,
            int issueCount,
            int unplannedIssueCount,
            List<String> componentTypes
    ) {
        public SampleSummary {
            sampleId = sampleId == null ? "" : sampleId;
            displayName = displayName == null ? "" : displayName;
            componentTypes = componentTypes == null ? List.of() : List.copyOf(componentTypes);
        }
    }
}
