package com.nxin.framework.service.ai.capability;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public record AiToolMetadata(
        String scopeLevel,
        String domain,
        String intentType,
        List<String> supportedComponents,
        List<String> outputPaths,
        boolean requiresFieldValidation,
        boolean requiresStepValidation,
        int selectionPriority,
        List<String> selectionHints,
        List<String> requiredResources,
        List<String> preferredFacts,
        String defaultArtifact,
        List<String> requiredInputs
) {
    private static final Map<String, String> INTENT_TO_OPERATION = Map.ofEntries(
            // 工具 intentType → contract operation
            Map.entry("GENERATE_SQL", "generate_sql"),
            Map.entry("FIND_TABLE", "discover_dataset"),
            Map.entry("DISCOVER_DATASET", "discover_dataset"),
            Map.entry("LIST_FIELDS", "inspect_schema"),
            Map.entry("INSPECT_SCHEMA", "inspect_schema"),
            Map.entry("DESCRIBE_FORM", "explain_node"),
            Map.entry("EXPLAIN_NODE", "explain_node"),
            Map.entry("PATCH_CANVAS", "modify_flow"),
            Map.entry("SUGGEST_PATCH", "configure_node"),
            Map.entry("SUGGEST_MAPPING", "suggest_mapping"),
            Map.entry("RENDER_PDI_INTENT", "configure_node"),
            Map.entry("CREATE_DRAFT", "plan_flow"),
            Map.entry("APPLY_CANVAS", "apply_canvas"),
            Map.entry("RUN_REPAIR", "run_repair"),
            Map.entry("FIX_ERRORS", "fix_errors"),
            Map.entry("EXPLAIN_FLOW", "explain_flow"),
            Map.entry("LIST_TABLES", "list_tables"),
            Map.entry("DESCRIBE_FIELD", "describe_field"),
            // LLM 返回的 semantic operation 直通（与 semanticOperationCatalog 对齐）
            Map.entry("CONFIGURE_NODE", "configure_node"),
            Map.entry("PLAN_FLOW", "plan_flow"),
            Map.entry("PROPOSE_FLOW_CHANGE", "propose_flow_change"),
            Map.entry("GENERAL_CHAT", "general_chat"),
            Map.entry("ASK_CLARIFICATION", "ask_clarification")
    );

    private static final Map<String, String> NODE_SCOPED_OPERATION_ARTIFACT = Map.of(
            "generate_sql", "node_form_suggestion"
    );

    private static final Map<String, String> ANSWER_MODE_SYNONYMS = Map.of(
            "usage", "usage",
            "procedural_guidance", "usage",
            "example", "usage",
            "walkthrough", "usage",
            "property", "property",
            "field_explanation", "property",
            "fields", "fields",
            "schema", "fields",
            "catalog", "fields"
    );

    public AiToolMetadata {
        scopeLevel = blankToDefault(scopeLevel, "NODE_FORM");
        domain = blankToDefault(domain, "general");
        intentType = blankToDefault(intentType, "CONFIGURE_FORM");
        supportedComponents = supportedComponents == null ? List.of() : List.copyOf(supportedComponents);
        outputPaths = outputPaths == null ? List.of() : List.copyOf(outputPaths);
        selectionHints = selectionHints == null ? List.of() : List.copyOf(selectionHints);
        requiredResources = requiredResources == null ? List.of() : List.copyOf(requiredResources);
        preferredFacts = preferredFacts == null ? List.of() : List.copyOf(preferredFacts);
        defaultArtifact = defaultArtifact == null ? "" : defaultArtifact.trim();
    }

    /**
     * 向后兼容的 9 参数工厂方法。不声明 requiredResources/preferredFacts/defaultArtifact。
     * 现有工具迁移到完全自描述时改用完整构造器。
     */
    public static AiToolMetadata of(
            String scopeLevel,
            String domain,
            String intentType,
            List<String> supportedComponents,
            List<String> outputPaths,
            boolean requiresFieldValidation,
            boolean requiresStepValidation,
            int selectionPriority,
            List<String> selectionHints
    ) {
        return new AiToolMetadata(
                scopeLevel, domain, intentType,
                supportedComponents, outputPaths,
                requiresFieldValidation, requiresStepValidation,
                selectionPriority, selectionHints,
                List.of(), List.of(), "", List.of()
        );
    }

    public static AiToolMetadata defaults() {
        return new AiToolMetadata(
                "NODE_FORM",
                "general",
                "CONFIGURE_FORM",
                List.of(),
                List.of(),
                false,
                false,
                100,
                List.of(),
                List.of(),
                List.of(),
                "",
                List.of()
        );
    }

    /**
     * 根据工具声明的 scopeLevel 判断是否在指定作用域下暴露。
     * READ_ONLY 工具在两种作用域下都暴露；NODE_FORM 仅在节点作用域暴露；FLOW 仅在全局作用域暴露。
     */
    public boolean exposedInScope(boolean nodeScope) {
        if ("READ_ONLY".equalsIgnoreCase(scopeLevel)) {
            return true;
        }
        return nodeScope
                ? "NODE_FORM".equalsIgnoreCase(scopeLevel)
                : "FLOW".equalsIgnoreCase(scopeLevel);
    }

    /**
     * 将工具 intentType 或 LLM 返回的 action 归一化为 contract operation。
     * 单一映射源，避免 Planner 与 Mapper 各维护一份导致不一致。
     */
    public static String toContractOperation(String intentTypeOrAction) {
        if (intentTypeOrAction == null || intentTypeOrAction.isBlank()) {
            return "unknown";
        }
        String upper = intentTypeOrAction.trim().toUpperCase(Locale.ROOT);
        return INTENT_TO_OPERATION.getOrDefault(upper, intentTypeOrAction.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * 返回 node 作用域下某 operation 对应的默认 artifact。
     * 集中声明 operation → artifact 的协议映射，避免在 mapper/planner 中散落硬编码。
     */
    public static String defaultNodeScopedArtifact(String operation) {
        if (operation == null || operation.isBlank()) {
            return "";
        }
        return NODE_SCOPED_OPERATION_ARTIFACT.getOrDefault(operation.trim().toLowerCase(Locale.ROOT), "");
    }

    /**
     * 将 LLM 返回的 answerMode 归一化为工具可识别的 canonical mode。
     * 集中声明 answerMode 同义词映射，避免在 planner 中散落 if-else 链。
     */
    public static String normalizeAnswerMode(String answerMode) {
        if (answerMode == null || answerMode.isBlank()) {
            return "";
        }
        return ANSWER_MODE_SYNONYMS.getOrDefault(answerMode.trim().toLowerCase(Locale.ROOT), "");
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
