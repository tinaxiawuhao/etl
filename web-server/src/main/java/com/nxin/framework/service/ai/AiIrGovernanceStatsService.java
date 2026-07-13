package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.entity.ai.AiIrAuditRecord;
import com.nxin.framework.service.ai.orchestration.FlowRepairExecutionResult;
import com.nxin.framework.service.ai.orchestration.MetadataCoverageReport;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiIrGovernanceStatsService {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    public AiIrGovernanceStatsReport summarize(List<Map<String, Object>> auditRecords,
                                               MetadataCoverageReport metadataCoverageReport,
                                               List<FlowRepairExecutionResult> repairResults,
                                               int metadataTotalComponents) {
        List<Map<String, Object>> records = auditRecords == null ? List.of() : auditRecords;
        List<FlowRepairExecutionResult> repairs = repairResults == null ? List.of() : repairResults;

        int resolvedIntentTotal = 0;
        int resolvedIntentHit = 0;
        int validatorResultTotal = 0;
        int validatorResultFailed = 0;
        for (Map<String, Object> record : records) {
            String artifactType = stringValue(record.get("artifactType"));
            Map<String, Object> artifact = mapValue(record.get("artifact"));
            if ("resolved_intent".equals(artifactType)) {
                resolvedIntentTotal++;
                if (booleanValue(artifact.get("matched"))) {
                    resolvedIntentHit++;
                }
            }
            if ("validator_result".equals(artifactType)) {
                validatorResultTotal++;
                if (!booleanValue(artifact.get("valid"))) {
                    validatorResultFailed++;
                }
            }
        }

        int metadataUnplannedComponents = metadataCoverageReport == null
                ? 0
                : metadataCoverageReport.totalUnplanned();
        int repairActionTotal = repairs.size();
        int repairActionCompleted = (int) repairs.stream()
                .filter(result -> isCompletedStatus(result.status()))
                .count();

        Map<String, Integer> counters = new LinkedHashMap<>();
        counters.put("resolvedIntentTotal", resolvedIntentTotal);
        counters.put("resolvedIntentHit", resolvedIntentHit);
        counters.put("validatorResultTotal", validatorResultTotal);
        counters.put("validatorResultFailed", validatorResultFailed);
        counters.put("metadataTotalComponents", Math.max(metadataTotalComponents, 0));
        counters.put("metadataUnplannedComponents", metadataUnplannedComponents);
        counters.put("repairActionTotal", repairActionTotal);
        counters.put("repairActionCompleted", repairActionCompleted);

        return new AiIrGovernanceStatsReport(
                rate(resolvedIntentHit, resolvedIntentTotal),
                rate(validatorResultFailed, validatorResultTotal),
                metadataCoverageRate(metadataTotalComponents, metadataUnplannedComponents),
                rate(repairActionCompleted, repairActionTotal),
                counters
        );
    }

    public AiIrGovernanceStatsReport summarizePersistedAuditRecords(List<AiIrAuditRecord> auditRecords,
                                                                    MetadataCoverageReport metadataCoverageReport,
                                                                    List<FlowRepairExecutionResult> repairResults,
                                                                    int metadataTotalComponents) {
        List<Map<String, Object>> records = auditRecords == null
                ? List.of()
                : auditRecords.stream()
                .map(this::toAuditRecordMap)
                .toList();
        return summarize(records, metadataCoverageReport, repairResults, metadataTotalComponents);
    }

    private Map<String, Object> toAuditRecordMap(AiIrAuditRecord record) {
        if (record == null) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("artifactType", record.getArtifactType());
        result.put("toolName", record.getToolName());
        result.put("requestId", record.getRequestId());
        result.put("sessionId", record.getSessionId());
        result.put("shellId", record.getShellId());
        result.put("messageId", record.getMessageId());
        result.put("traceId", record.getTraceId());
        result.put("parentRecordId", record.getParentRecordId());
        result.put("artifact", parseArtifactJson(record.getArtifactJson()));
        return result;
    }

    private Map<String, Object> parseArtifactJson(String artifactJson) {
        if (artifactJson == null || artifactJson.isBlank()) {
            return Map.of();
        }
        try {
            return OBJECT_MAPPER.readValue(artifactJson, MAP_TYPE);
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(stringValue(value));
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private boolean isCompletedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toLowerCase();
        return "applied".equals(normalized)
                || "completed".equals(normalized)
                || "success".equals(normalized)
                || "succeeded".equals(normalized);
    }

    private double metadataCoverageRate(int totalComponents, int unplannedComponents) {
        if (totalComponents <= 0) {
            return 0.0;
        }
        int covered = Math.max(totalComponents - Math.max(unplannedComponents, 0), 0);
        return rate(covered, totalComponents);
    }

    private double rate(int numerator, int denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return (double) numerator / denominator;
    }
}
