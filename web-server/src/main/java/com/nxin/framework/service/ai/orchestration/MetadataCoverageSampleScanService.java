package com.nxin.framework.service.ai.orchestration;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MetadataCoverageSampleScanService {

    private static final String UNPLANNED_CODE = "node_config_unplanned";

    private final MetadataCoverageReportService coverageReportService;

    public MetadataCoverageSampleScanService(MetadataCoverageReportService coverageReportService) {
        this.coverageReportService = coverageReportService == null
                ? new MetadataCoverageReportService()
                : coverageReportService;
    }

    public MetadataCoverageSampleScanReport scan(List<FlowSample> samples) {
        List<FlowValidationIssue> mergedIssues = new ArrayList<>();
        List<MetadataCoverageSampleScanReport.SampleSummary> summaries = new ArrayList<>();
        int issueCount = 0;
        int unplannedIssueCount = 0;

        for (FlowSample sample : samples == null ? List.<FlowSample>of() : samples) {
            FlowValidationReport report = sample.validationReport();
            List<FlowValidationIssue> issues = report == null ? List.of() : report.issues();
            issueCount += issues.size();

            List<String> componentTypes = new ArrayList<>();
            int sampleUnplannedCount = 0;
            for (FlowValidationIssue issue : issues) {
                if (!UNPLANNED_CODE.equals(issue.code())) {
                    continue;
                }
                sampleUnplannedCount++;
                unplannedIssueCount++;
                addDistinct(componentTypes, componentType(issue.componentType()));
                mergedIssues.add(withSamplePrefix(sample.sampleId(), issue));
            }

            summaries.add(new MetadataCoverageSampleScanReport.SampleSummary(
                    sample.sampleId(),
                    sample.displayName(),
                    issues.size(),
                    sampleUnplannedCount,
                    componentTypes
            ));
        }

        MetadataCoverageReport coverageReport = coverageReportService.fromValidationReport(
                new FlowValidationReport(unplannedIssueCount == 0, 0, 0, mergedIssues)
        );
        return new MetadataCoverageSampleScanReport(
                samples == null ? 0 : samples.size(),
                issueCount,
                unplannedIssueCount,
                coverageReport,
                summaries
        );
    }

    private FlowValidationIssue withSamplePrefix(String sampleId, FlowValidationIssue issue) {
        if (sampleId == null || sampleId.isBlank()) {
            return issue;
        }
        Map<String, Object> details = new LinkedHashMap<>(issue.details());
        details.put("sampleId", sampleId);
        return new FlowValidationIssue(
                sampleId + ":" + issue.nodeId(),
                issue.componentType(),
                issue.code(),
                issue.severity(),
                issue.message(),
                details
        );
    }

    private String componentType(String raw) {
        return raw == null || raw.isBlank() ? "UNKNOWN_COMPONENT" : raw;
    }

    private void addDistinct(List<String> target, String value) {
        if (value == null || value.isBlank() || target.contains(value)) {
            return;
        }
        target.add(value);
    }

    public record FlowSample(
            String sampleId,
            String displayName,
            FlowValidationReport validationReport
    ) {
        public FlowSample {
            sampleId = sampleId == null ? "" : sampleId;
            displayName = displayName == null ? "" : displayName;
        }
    }
}
