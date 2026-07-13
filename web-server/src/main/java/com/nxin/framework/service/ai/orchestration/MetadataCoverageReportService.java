package com.nxin.framework.service.ai.orchestration;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MetadataCoverageReportService {

    private static final String UNPLANNED_CODE = "node_config_unplanned";
    private static final String UNKNOWN_COMPONENT = "UNKNOWN_COMPONENT";
    private static final String DEFAULT_METADATA_PATH = "formSchema.x-ai.nodeConfigPlan";
    private static final String DEFAULT_SUGGESTED_OPERATION = "补充组件 metadata 中的节点配置计划，而不是在 Java 中按组件类型硬编码。";

    public MetadataCoverageReport fromValidationReport(FlowValidationReport report) {
        Map<String, MutableComponentGap> gaps = new LinkedHashMap<>();
        int total = 0;
        for (FlowValidationIssue issue : report == null ? List.<FlowValidationIssue>of() : report.issues()) {
            if (!UNPLANNED_CODE.equals(issue.code())) {
                continue;
            }
            total++;
            String componentType = componentType(issue.componentType());
            gaps.computeIfAbsent(componentType, MutableComponentGap::new).add(issue);
        }
        List<MetadataCoverageReport.ComponentGap> components = gaps.values().stream()
                .map(MutableComponentGap::toReport)
                .sorted((left, right) -> {
                    int countCompare = Integer.compare(right.issueCount(), left.issueCount());
                    return countCompare != 0 ? countCompare : left.componentType().compareTo(right.componentType());
                })
                .toList();
        return new MetadataCoverageReport(total, components);
    }

    private String componentType(String raw) {
        return raw == null || raw.isBlank() ? UNKNOWN_COMPONENT : raw;
    }

    private List<String> metadataPaths(FlowValidationIssue issue) {
        Object rawPath = issue.details().get("metadataPath");
        if (rawPath != null) {
            return stringList(rawPath);
        }
        Object missingMetadata = issue.details().get("missingMetadata");
        List<String> paths = stringList(missingMetadata);
        return paths.isEmpty() ? List.of(DEFAULT_METADATA_PATH) : paths;
    }

    private List<String> suggestedOperations(FlowValidationIssue issue) {
        List<String> operations = stringList(issue.details().get("suggestedOperation"));
        return operations.isEmpty() ? List.of(DEFAULT_SUGGESTED_OPERATION) : operations;
    }

    private String reason(FlowValidationIssue issue) {
        Object rawReason = issue.details().get("reason");
        String reason = rawReason == null ? "" : String.valueOf(rawReason).trim();
        return reason.isBlank() ? issue.message() : reason;
    }

    private List<String> stringList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof Iterable<?> items)) {
            String text = String.valueOf(raw).trim();
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> result = new ArrayList<>();
        for (Object item : items) {
            String text = item == null ? "" : String.valueOf(item).trim();
            if (!text.isBlank() && !result.contains(text)) {
                result.add(text);
            }
        }
        return result;
    }

    private void addDistinct(List<String> target, String value) {
        if (value == null || value.isBlank() || target.contains(value)) {
            return;
        }
        target.add(value);
    }

    private void addDistinct(List<String> target, List<String> values) {
        for (String value : values == null ? List.<String>of() : values) {
            addDistinct(target, value);
        }
    }

    private class MutableComponentGap {
        private final String componentType;
        private final List<String> sampleNodeIds = new ArrayList<>();
        private final List<String> metadataPaths = new ArrayList<>();
        private final List<String> suggestedOperations = new ArrayList<>();
        private final List<String> reasons = new ArrayList<>();
        private int issueCount;

        private MutableComponentGap(String componentType) {
            this.componentType = componentType;
        }

        private void add(FlowValidationIssue issue) {
            issueCount++;
            addDistinct(sampleNodeIds, issue.nodeId());
            addDistinct(metadataPaths, metadataPaths(issue));
            addDistinct(suggestedOperations, suggestedOperations(issue));
            addDistinct(reasons, reason(issue));
        }

        private MetadataCoverageReport.ComponentGap toReport() {
            return new MetadataCoverageReport.ComponentGap(
                    componentType,
                    issueCount,
                    sampleNodeIds,
                    metadataPaths,
                    suggestedOperations,
                    reasons
            );
        }
    }
}
