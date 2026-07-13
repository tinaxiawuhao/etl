package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolMetadata;
import com.nxin.framework.service.ai.intent.contract.AiIntentContract;
import com.nxin.framework.service.ai.intent.contract.AiUtteranceFacts;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AiCapabilityPlanner {

    public AiExecutionPlan plan(AiIntentContract contract, List<AiToolDefinition> definitions) {
        return plan(contract, definitions, AiUtteranceFacts.empty());
    }

    public AiExecutionPlan plan(AiIntentContract contract,
                                List<AiToolDefinition> definitions,
                                AiUtteranceFacts facts) {
        if (contract == null || definitions == null || definitions.isEmpty()) {
            return new AiExecutionPlan("none", Map.of(), "", "", 0.0, "缺少标准意图或可用能力。");
        }
        return definitions.stream()
                .map(definition -> contractCandidate(contract, facts, definition))
                .filter(candidate -> candidate.score() > 0)
                .max(Comparator.comparingInt(PlanCandidate::score)
                        .thenComparingInt(candidate -> candidate.definition().metadata().selectionPriority()))
                .map(candidate -> new AiExecutionPlan(
                        candidate.definition().name(),
                        contractArguments(contract, facts, candidate.definition()),
                        contractExpectedArtifact(contract, candidate.definition()),
                        String.valueOf(contract.outputTarget().getOrDefault("path", "")),
                        contract.confidence(),
                        "根据标准 Intent Contract 和工具契约选择 `" + candidate.definition().name() + "`。"
                ))
                .orElse(new AiExecutionPlan("none", Map.of(), contract.artifact(), "",
                        contract.confidence(), "没有工具契约匹配当前标准意图。"));
    }

    private Map<String, Object> contractArguments(AiIntentContract contract,
                                                  AiUtteranceFacts facts,
                                                  AiToolDefinition definition) {
        Map<String, Object> arguments = new LinkedHashMap<>(contract.inputs());
        if (definition != null && facts != null && !facts.explicitTableNames().isEmpty()) {
            Map<String, Object> schema = definition.inputSchema() == null ? Map.of() : definition.inputSchema();
            if (schema.containsKey("tableNames") && !arguments.containsKey("tableNames")) {
                arguments.remove("keyword");
                arguments.put("tableNames", facts.explicitTableNames());
            }
        }
        // 归一化 answerMode -> mode，让 SchemaDescribeFormTool 等工具能识别 usage/property/fields 回答形态。
        // 与 binding 链路的 fillAnswerModeArgument 对齐，避免 contract 链路丢失 mode 参数。
        if (definition != null) {
            Map<String, Object> schema = definition.inputSchema() == null ? Map.of() : definition.inputSchema();
            if (schema.containsKey("mode") && !arguments.containsKey("mode")) {
                String answerMode = firstText(
                        contract.inputs().get("answerMode"),
                        contract.inputs().get("answerShape")
                );
                String mode = AiToolMetadata.normalizeAnswerMode(answerMode);
                if (!mode.isBlank()) {
                    arguments.put("mode", mode);
                }
            }
        }
        return arguments;
    }

    private String contractExpectedArtifact(AiIntentContract contract, AiToolDefinition definition) {
        if (definition == null || definition.metadata() == null) {
            return contract.artifact();
        }
        AiToolMetadata metadata = definition.metadata();
        List<String> outputPaths = metadata.outputPaths();
        // 1. contract.artifact 命中 outputPaths
        if (outputPaths.stream().anyMatch(contract.artifact()::equalsIgnoreCase)) {
            return contract.artifact();
        }
        // 2. 工具声明了 defaultArtifact 且命中 outputPaths
        String defaultArtifact = metadata.defaultArtifact();
        if (defaultArtifact != null && !defaultArtifact.isBlank()
                && outputPaths.stream().anyMatch(defaultArtifact::equalsIgnoreCase)) {
            return defaultArtifact;
        }
        return contract.artifact();
    }

    public AiExecutionPlan plan(AiResourceBinding binding, List<AiToolDefinition> definitions) {
        AiTaskIntent intent = binding == null ? null : binding.intent();
        if (intent == null || definitions == null || definitions.isEmpty()) {
            return new AiExecutionPlan("none", Map.of(), "", "", 0.0, "缺少意图或可用能力。");
        }
        return definitions.stream()
                .map(definition -> candidate(intent, definition))
                .filter(candidate -> candidate.score() > 0)
                .max(Comparator.comparingInt(PlanCandidate::score)
                        .thenComparingInt(candidate -> candidate.definition().metadata().selectionPriority()))
                .map(candidate -> new AiExecutionPlan(
                        candidate.definition().name(),
                        arguments(binding, candidate.definition()),
                        expectedArtifact(intent, candidate.definition()),
                        intent.targetPath(),
                        intent.confidence(),
                        "根据结构化意图和工具能力契约选择 `" + candidate.definition().name() + "`。"
                ))
                .orElse(new AiExecutionPlan("none", Map.of(), intent.expectedArtifact(), intent.targetPath(),
                        intent.confidence(), "没有工具能力契约匹配当前结构化意图。"));
    }

    private PlanCandidate candidate(AiTaskIntent intent, AiToolDefinition definition) {
        int score = 0;
        if (definition.metadata() != null) {
            if (!intent.capabilityDomain().isBlank()
                    && intent.capabilityDomain().equalsIgnoreCase(definition.metadata().domain())) {
                score += 40;
            }
            if (!intent.targetPath().isBlank()
                    && definition.metadata().outputPaths().contains(intent.targetPath())) {
                score += 50;
            }
            if (!intent.expectedArtifact().isBlank()
                    && definition.metadata().outputPaths().contains(intent.expectedArtifact())) {
                score += 45;
            }
            if (!intent.action().isBlank()
                    && intent.action().equalsIgnoreCase(definition.metadata().intentType())) {
                score += 20;
            }
            score += inputContractScore(intent, definition);
        }
        return new PlanCandidate(definition, score);
    }

    /**
     * 契约匹配评分：分数完全来自 tool metadata 与 contract/facts 的匹配程度，
     * 不存在任何针对特定工具名的特殊加权。
     *
     * 评分维度：
     *   domain match               +40
     *   operation match            +40
     *   artifact match             +30
     *   scope match                +20
     *   required resource satisfied +30 each
     *   required input satisfied    +8  each
     *   preferred fact satisfied    +10 each
     *
     * 必需资源不满足时直接返回 0 分（拒绝候选）。
     */
    private PlanCandidate contractCandidate(AiIntentContract contract,
                                            AiUtteranceFacts facts,
                                            AiToolDefinition definition) {
        AiToolMetadata metadata = definition.metadata();
        if (metadata == null) {
            return new PlanCandidate(definition, 0);
        }
        // 必需资源检查：任一不满足则拒绝
        if (!requiredResourcesSatisfied(metadata.requiredResources(), contract, facts)) {
            return new PlanCandidate(definition, 0);
        }
        // 必需输入检查：schema 声明的 requiredInputs 必须在 contract.inputs() 或 facts 里有值，任一不满足则拒绝
        if (!requiredInputsSatisfied(metadata.requiredInputs(), contract, facts)) {
            return new PlanCandidate(definition, 0);
        }
        int score = 0;
        if (contract.domain().equalsIgnoreCase(metadata.domain())) {
            score += 40;
        }
        if (contract.operation().equalsIgnoreCase(AiToolMetadata.toContractOperation(metadata.intentType()))) {
            score += 40;
        }
        if (artifactMatches(contract.artifact(), metadata)) {
            score += 30;
        }
        if (scopeMatches(contract, metadata)) {
            score += 20;
        }
        score += requiredResourcesScore(metadata.requiredResources(), contract, facts);
        score += preferredFactsScore(metadata.preferredFacts(), facts);
        score += contractInputScore(contract, definition);
        return new PlanCandidate(definition, score);
    }

    private boolean requiredResourcesSatisfied(List<String> requiredResources,
                                               AiIntentContract contract,
                                               AiUtteranceFacts facts) {
        if (requiredResources == null || requiredResources.isEmpty()) {
            return true;
        }
        for (String resource : requiredResources) {
            if (!resourceSatisfied(resource, contract, facts)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 必需输入检查：工具声明 requiredInputs 中的每个 schema key 必须在 contract.inputs() 里有非空值，
     * 或能从 facts 推导出（如 explicitTableNames 满足 tableNames）。
     * 任一不满足则拒绝该候选工具。
     */
    private boolean requiredInputsSatisfied(List<String> requiredInputs,
                                            AiIntentContract contract,
                                            AiUtteranceFacts facts) {
        if (requiredInputs == null || requiredInputs.isEmpty()) {
            return true;
        }
        for (String input : requiredInputs) {
            if (input == null || input.isBlank()) {
                continue;
            }
            if (!inputSatisfied(input.trim(), contract, facts)) {
                return false;
            }
        }
        return true;
    }

    private boolean inputSatisfied(String input, AiIntentContract contract, AiUtteranceFacts facts) {
        Object value = contract.inputs().get(input);
        if (value != null && !"".equals(String.valueOf(value).trim())) {
            return true;
        }
        // 兼容 facts 里的等价事实
        if (facts != null) {
            switch (input.toLowerCase(Locale.ROOT)) {
                case "tablename", "tablenames" -> {
                    if (!facts.explicitTableNames().isEmpty()) {
                        return true;
                    }
                }
                default -> {
                    // 未知 input key 仅看 contract.inputs()
                }
            }
        }
        return false;
    }

    private int requiredResourcesScore(List<String> requiredResources,
                                       AiIntentContract contract,
                                       AiUtteranceFacts facts) {
        if (requiredResources == null || requiredResources.isEmpty()) {
            return 0;
        }
        int score = 0;
        for (String resource : requiredResources) {
            if (resourceSatisfied(resource, contract, facts)) {
                score += 30;
            }
        }
        return score;
    }

    private boolean resourceSatisfied(String resource, AiIntentContract contract, AiUtteranceFacts facts) {
        if (resource == null || resource.isBlank()) {
            return true;
        }
        String key = resource.trim().toUpperCase(Locale.ROOT);
        switch (key) {
            case "CURRENT_COMPONENT":
                return contract.nodeScoped();
            case "GLOBAL_FLOW":
                return !contract.nodeScoped();
            case "SQL", "DATASOURCE", "TABLE", "FIELD":
                // 方案B：检查内容就绪（表单值非空），而非能力存在（schema 声明了路径）。
                // refType 来自 kettle_component_property.refType，facts 按 refType 归一化存储。
                return facts != null && facts.hasResourceValue(key.toLowerCase(Locale.ROOT));
            default:
                // 未知资源标识符：如果是 refType 形态（纯字母），也按 hasResourceValue 检查
                if (key.matches("[A-Z_]+") && facts != null) {
                    return facts.hasResourceValue(key.toLowerCase(Locale.ROOT));
                }
                return true;
        }
    }

    private boolean artifactMatches(String contractArtifact, AiToolMetadata metadata) {
        if (contractArtifact == null || contractArtifact.isBlank()
                || "unknown".equalsIgnoreCase(contractArtifact)) {
            String defaultArtifact = metadata.defaultArtifact();
            return defaultArtifact != null && !defaultArtifact.isBlank()
                    && metadata.outputPaths().stream().anyMatch(defaultArtifact::equalsIgnoreCase);
        }
        return metadata.outputPaths().stream().anyMatch(contractArtifact::equalsIgnoreCase);
    }

    private boolean scopeMatches(AiIntentContract contract, AiToolMetadata metadata) {
        return metadata.exposedInScope(contract.nodeScoped());
    }

    private int preferredFactsScore(List<String> preferredFacts, AiUtteranceFacts facts) {
        if (preferredFacts == null || preferredFacts.isEmpty() || facts == null) {
            return 0;
        }
        int score = 0;
        for (String fact : preferredFacts) {
            if (fact == null || fact.isBlank()) {
                continue;
            }
            switch (fact.trim().toLowerCase(Locale.ROOT)) {
                case "explicittables" -> {
                    if (!facts.explicitTableNames().isEmpty()) {
                        score += 10;
                    }
                }
                case "currentnodehassqlresource" -> {
                    if (facts.currentNodeHasSqlResource()) {
                        score += 10;
                    }
                }
                case "currentnodehasdatasource" -> {
                    if (facts.currentNodeHasDatasource()) {
                        score += 10;
                    }
                }
                default -> {
                    // 未知 preferredFact 忽略
                }
            }
        }
        return score;
    }

    private int contractInputScore(AiIntentContract contract, AiToolDefinition definition) {
        Map<String, Object> schema = definition.inputSchema() == null ? Map.of() : definition.inputSchema();
        int score = 0;
        for (String key : schema.keySet()) {
            if (contract.inputs().containsKey(key)) {
                score += 8;
            }
        }
        return score;
    }

    private Map<String, Object> arguments(AiResourceBinding binding, AiToolDefinition definition) {
        AiTaskIntent intent = binding.intent();
        Map<String, Object> arguments = new LinkedHashMap<>();
        Map<String, Object> pendingArguments = pendingPlanArguments(binding);
        arguments.putAll(pendingArguments);
        arguments.putAll(intent.target());
        arguments.putAll(intent.constraints());
        if (!intent.goal().isBlank() && !pendingArguments.containsKey("userGoal")) {
            arguments.put("rewriteInstruction", intent.goal());
            arguments.put("userGoal", intent.goal());
        } else if (!intent.goal().isBlank() && !pendingArguments.containsKey("rewriteInstruction")) {
            arguments.put("rewriteInstruction", String.valueOf(pendingArguments.get("userGoal")));
        }
        if (!intent.targetPath().isBlank()) {
            arguments.put("targetPath", intent.targetPath());
        }
        fillSchemaDerivedArguments(arguments, intent, definition);
        fillAnswerModeArgument(arguments, intent, definition);
        return arguments;
    }

    private int inputContractScore(AiTaskIntent intent, AiToolDefinition definition) {
        Map<String, Object> schema = definition.inputSchema() == null ? Map.of() : definition.inputSchema();
        int score = 0;
        for (String key : schema.keySet()) {
            if (hasAny(intent.target(), key) || hasAny(intent.constraints(), key)) {
                score += 8;
            }
        }
        if (schema.containsKey("keyword") && !intent.goal().isBlank()) {
            score += 8;
        }
        return score;
    }

    private void fillSchemaDerivedArguments(Map<String, Object> arguments, AiTaskIntent intent, AiToolDefinition definition) {
        Map<String, Object> schema = definition.inputSchema() == null ? Map.of() : definition.inputSchema();
        if (schema.containsKey("keyword") && !arguments.containsKey("keyword") && !intent.goal().isBlank()) {
            arguments.put("keyword", intent.goal());
        }
    }

    private void fillAnswerModeArgument(Map<String, Object> arguments, AiTaskIntent intent, AiToolDefinition definition) {
        Map<String, Object> schema = definition.inputSchema() == null ? Map.of() : definition.inputSchema();
        if (!schema.containsKey("mode") || arguments.containsKey("mode")) {
            return;
        }
        String answerMode = firstText(
                intent.target().get("answerMode"),
                intent.target().get("answerShape"),
                intent.constraints().get("answerMode"),
                intent.constraints().get("answerShape")
        );
        String mode = AiToolMetadata.normalizeAnswerMode(answerMode);
        if (!mode.isBlank()) {
            arguments.put("mode", mode);
        }
    }

    private boolean hasAny(Map<String, Object> values, String... keys) {
        if (values == null || values.isEmpty()) {
            return false;
        }
        for (String key : keys) {
            Object value = values.get(key);
            if (value != null && !String.valueOf(value).isBlank()) {
                return true;
            }
        }
        return false;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> pendingPlanArguments(AiResourceBinding binding) {
        Object rawAnswer = binding.boundResources().get("clarificationAnswer");
        if (!(rawAnswer instanceof Map<?, ?> answer)) {
            return Map.of();
        }
        Object rawMetadata = answer.get("metadata");
        if (!(rawMetadata instanceof Map<?, ?> metadata)) {
            return Map.of();
        }
        Object rawPlan = metadata.get("pendingPlan");
        if (!(rawPlan instanceof Map<?, ?> plan)) {
            return Map.of();
        }
        Object rawArguments = plan.get("arguments");
        if (!(rawArguments instanceof Map<?, ?> arguments)) {
            return Map.of();
        }
        return new LinkedHashMap<>((Map<String, Object>) arguments);
    }

    private String expectedArtifact(AiTaskIntent intent, AiToolDefinition definition) {
        if (definition.metadata() == null || definition.metadata().outputPaths().isEmpty()) {
            return intent.expectedArtifact();
        }
        List<String> outputs = definition.metadata().outputPaths();
        if (!intent.targetPath().isBlank() && outputs.stream().anyMatch(intent.targetPath()::equals)) {
            return intent.expectedArtifact().isBlank() || "unknown".equalsIgnoreCase(intent.expectedArtifact())
                    ? "node_form_suggestion"
                    : intent.expectedArtifact();
        }
        if (!intent.expectedArtifact().isBlank()
                && outputs.stream().anyMatch(output -> normalized(output).equals(normalized(intent.expectedArtifact())))) {
            return normalized(intent.expectedArtifact());
        }
        return outputs.stream()
                .map(this::normalized)
                .filter(output -> output.equals("text") || output.equals("command") || output.equals("node_form_suggestion"))
                .findFirst()
                .orElse(intent.expectedArtifact());
    }

    private String normalized(String value) {
        if (value == null) {
            return "";
        }
        String text = value.trim();
        if ("TEXT".equalsIgnoreCase(text)) {
            return "text";
        }
        if ("COMMAND".equalsIgnoreCase(text)) {
            return "command";
        }
        return text;
    }

    private record PlanCandidate(AiToolDefinition definition, int score) {
    }
}
