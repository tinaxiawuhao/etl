package com.nxin.framework.service.ai;

import java.util.LinkedHashMap;
import java.util.Map;

public record AiIrGovernanceStatsReport(
        double intentHitRate,
        double patchValidationFailureRate,
        double metadataCoverageRate,
        double repairActionCompletionRate,
        Map<String, Integer> counters
) {
    public AiIrGovernanceStatsReport {
        intentHitRate = clamp(intentHitRate);
        patchValidationFailureRate = clamp(patchValidationFailureRate);
        metadataCoverageRate = clamp(metadataCoverageRate);
        repairActionCompletionRate = clamp(repairActionCompletionRate);
        counters = counters == null ? Map.of() : Map.copyOf(new LinkedHashMap<>(counters));
    }

    private static double clamp(double value) {
        if (Double.isNaN(value) || value < 0) {
            return 0.0;
        }
        return Math.min(value, 1.0);
    }
}
