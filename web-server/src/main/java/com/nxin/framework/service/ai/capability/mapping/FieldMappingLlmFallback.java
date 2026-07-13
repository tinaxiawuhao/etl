package com.nxin.framework.service.ai.capability.mapping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.service.ai.AiModelClient;
import com.nxin.framework.service.ai.SysConfigService;
import com.nxin.framework.service.ai.capability.mapping.FieldMappingMatcher.FieldMatch;
import com.nxin.framework.service.ai.capability.mapping.FieldMappingMatcher.TargetField;
import com.nxin.framework.service.ai.lineage.SqlColumnSourceResolver.EnrichedField;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class FieldMappingLlmFallback {

    private static final Logger log = LoggerFactory.getLogger(FieldMappingLlmFallback.class);
    private static final int MAX_RESIDUAL_SOURCES = 30;
    private static final double MIN_CONFIDENCE = 0.55;
    private static final double MAX_CONFIDENCE = 0.70;
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");

    @Autowired(required = false)
    private AiModelClient modelClient;

    @Autowired(required = false)
    private SysConfigService sysConfigService;

    private final ObjectMapper mapper = new ObjectMapper();

    public List<FieldMatch> matchResidual(List<EnrichedField> unmatchedSources,
                                           List<TargetField> candidateTargets) {
        if (unmatchedSources == null || unmatchedSources.isEmpty()) {
            return List.of();
        }
        if (unmatchedSources.size() > MAX_RESIDUAL_SOURCES) {
            log.debug("残差源字段数 {} 超过上限 {}，跳过 LLM 兜底",
                    unmatchedSources.size(), MAX_RESIDUAL_SOURCES);
            return List.of();
        }
        if (modelClient == null || sysConfigService == null || !sysConfigService.isAiConfigured()) {
            return List.of();
        }
        if (candidateTargets == null || candidateTargets.isEmpty()) {
            return List.of();
        }

        Set<String> sourceNames = unmatchedSources.stream()
                .map(EnrichedField::name)
                .collect(Collectors.toSet());
        Set<String> targetNames = candidateTargets.stream()
                .map(TargetField::name)
                .collect(Collectors.toSet());

        String userMessage = buildUserMessage(unmatchedSources, candidateTargets);
        String modelResponse;
        try {
            modelResponse = modelClient.complete(systemPrompt(), userMessage, "field_mapping_llm_fallback");
        } catch (RuntimeException error) {
            log.warn("LLM 字段映射兜底调用失败: {}", error.getMessage());
            return List.of();
        }

        List<LlmMatch> rawMatches = parseResponse(modelResponse);
        if (rawMatches.isEmpty()) {
            return List.of();
        }

        List<LlmMatch> validated = rawMatches.stream()
                .filter(m -> sourceNames.contains(m.source()))
                .filter(m -> targetNames.contains(m.target()))
                .sorted(Comparator.comparingDouble(LlmMatch::confidence).reversed())
                .toList();

        Map<String, LlmMatch> bestPerTarget = new LinkedHashMap<>();
        for (LlmMatch m : validated) {
            bestPerTarget.merge(m.target(), m, (existing, incoming) ->
                    existing.confidence() >= incoming.confidence() ? existing : incoming);
        }

        List<FieldMatch> result = new ArrayList<>();
        for (LlmMatch m : bestPerTarget.values()) {
            double clamped = Math.max(MIN_CONFIDENCE, Math.min(MAX_CONFIDENCE, m.confidence()));
            String reason = "LLM语义匹配" + (m.reason() == null || m.reason().isBlank()
                    ? "" : "：" + m.reason());
            result.add(new FieldMatch(m.source(), m.target(), clamped, reason));
        }
        return result;
    }

    private String systemPrompt() {
        return """
                你是字段映射语义匹配器。根据源字段与目标字段的注释和名称，判断每个源字段对应哪个目标字段。
                只返回 JSON：
                {"matches":[{"source":"源字段名","target":"目标字段名","confidence":0.0,"reason":"依据"}],
                 "unmatched":["无法判断的源字段名"]}
                规则：
                1) source/target 必须是下方候选集中的真实字段名，不得编造。
                2) 一个目标字段最多匹配一个源字段。
                3) 仅当注释或名称语义明确等价时才匹配；不确定的放入 unmatched。
                4) 注意驼峰与下划线是同一标识符的不同写法（dateKey 与 date_key 视为相同）。
                """;
    }

    private String buildUserMessage(List<EnrichedField> sources, List<TargetField> targets) {
        StringBuilder sb = new StringBuilder();
        sb.append("候选源字段：\n");
        for (EnrichedField f : sources) {
            sb.append("{\"name\":\"").append(f.name()).append("\"");
            sb.append(",\"comment\":\"").append(escape(f.comment())).append("\"");
            sb.append(",\"type\":\"").append(f.type()).append("\"");
            sb.append(",\"sourceField\":\"").append(escape(f.sourceField())).append("\"");
            sb.append("}\n");
        }
        sb.append("候选目标字段：\n");
        for (TargetField t : targets) {
            sb.append("{\"name\":\"").append(t.name()).append("\"");
            sb.append(",\"comment\":\"").append(escape(t.comment())).append("\"");
            sb.append(",\"type\":\"").append(t.type()).append("\"}\n");
        }
        return sb.toString();
    }

    private List<LlmMatch> parseResponse(String modelResponse) {
        if (modelResponse == null || modelResponse.isBlank()) {
            return List.of();
        }
        String json = extractJson(modelResponse);
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode matchesNode = root.get("matches");
            if (matchesNode == null || !matchesNode.isArray()) {
                return List.of();
            }
            List<LlmMatch> result = new ArrayList<>();
            for (JsonNode node : matchesNode) {
                String source = textOrEmpty(node.get("source"));
                String target = textOrEmpty(node.get("target"));
                double confidence = node.has("confidence") ? node.get("confidence").asDouble(0.0) : 0.0;
                String reason = textOrEmpty(node.get("reason"));
                if (!source.isBlank() && !target.isBlank()) {
                    result.add(new LlmMatch(source, target, confidence, reason));
                }
            }
            return result;
        } catch (Exception error) {
            log.warn("LLM 字段映射兜底响应解析失败: {}", error.getMessage());
            return List.of();
        }
    }

    private String extractJson(String modelResponse) {
        Matcher matcher = JSON_CODE_BLOCK.matcher(modelResponse);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        String candidate = modelResponse.trim();
        int start = candidate.indexOf('{');
        int end = candidate.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return candidate.substring(start, end + 1);
        }
        return candidate;
    }

    private String textOrEmpty(JsonNode node) {
        return node != null && node.isTextual() ? node.asText().trim() : "";
    }

    private String escape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private record LlmMatch(String source, String target, double confidence, String reason) {
    }
}
