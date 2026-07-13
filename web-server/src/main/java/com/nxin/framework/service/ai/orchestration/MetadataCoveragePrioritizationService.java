package com.nxin.framework.service.ai.orchestration;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class MetadataCoveragePrioritizationService {

    public MetadataCoveragePriorityReport prioritize(MetadataCoverageReport report,
                                                     Map<String, PrioritySignal> signalsByComponentType) {
        List<MetadataCoveragePriorityReport.ComponentPriority> components =
                (report == null ? List.<MetadataCoverageReport.ComponentGap>of() : report.components()).stream()
                        .map(gap -> toPriority(gap, signal(gap.componentType(), signalsByComponentType)))
                        .sorted((left, right) -> {
                            int scoreCompare = Integer.compare(right.priorityScore(), left.priorityScore());
                            if (scoreCompare != 0) {
                                return scoreCompare;
                            }
                            int countCompare = Integer.compare(right.issueCount(), left.issueCount());
                            return countCompare != 0 ? countCompare : left.componentType().compareTo(right.componentType());
                        })
                        .toList();
        return new MetadataCoveragePriorityReport(report == null ? 0 : report.totalUnplanned(), components);
    }

    private MetadataCoveragePriorityReport.ComponentPriority toPriority(MetadataCoverageReport.ComponentGap gap,
                                                                        PrioritySignal signal) {
        int score = gap.issueCount() * 10
                + signal.businessRisk() * 3
                + signal.frontendFormMaturity() * 2
                - signal.metadataEffort() * 2;
        return new MetadataCoveragePriorityReport.ComponentPriority(
                gap.componentType(),
                gap.issueCount(),
                signal.businessRisk(),
                signal.frontendFormMaturity(),
                signal.metadataEffort(),
                score,
                gap.sampleNodeIds(),
                gap.metadataPaths(),
                gap.suggestedOperations(),
                gap.reasons()
        );
    }

    private PrioritySignal signal(String componentType, Map<String, PrioritySignal> signalsByComponentType) {
        if (signalsByComponentType == null || signalsByComponentType.isEmpty()) {
            return PrioritySignal.DEFAULT;
        }
        return signalsByComponentType.getOrDefault(componentType, PrioritySignal.DEFAULT);
    }

    public record PrioritySignal(
            int businessRisk,
            int frontendFormMaturity,
            int metadataEffort
    ) {
        private static final PrioritySignal DEFAULT = new PrioritySignal(3, 3, 3);

        public PrioritySignal {
            businessRisk = bounded(businessRisk);
            frontendFormMaturity = bounded(frontendFormMaturity);
            metadataEffort = bounded(metadataEffort);
        }

        private static int bounded(int value) {
            return Math.max(1, Math.min(5, value));
        }
    }
}
