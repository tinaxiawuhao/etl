package com.nxin.framework.service.ai.intent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.ai.AiChatMessage;
import com.nxin.framework.service.ai.PromptFragments;
import com.nxin.framework.mapper.ai.AiChatMessageMapper;
import com.nxin.framework.service.ai.AiIrAuditTrailService;
import com.nxin.framework.service.ai.AiModelClient;
import com.nxin.framework.service.ai.AiScopeResolver;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.ir.AiIrValidationResult;
import com.nxin.framework.service.ai.ir.AiIrValidator;
import com.nxin.framework.service.ai.ir.FlowEditIntent;
import com.nxin.framework.service.ai.ir.NodeSemanticIntent;
import com.nxin.framework.service.ai.orchestration.AiTaskIntent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class AiIntentResolveService {
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");
    private static final Pattern BRACKET_REF = Pattern.compile("【([^】]+)】");
    private static final int MAX_TEXT = 260;
    private static final int MAX_LIST_ITEMS = 12;
    private static final int MAX_MAP_ENTRIES = 18;
    private static final int MAX_DEPTH = 4;
    private static final int MAX_HISTORY_MESSAGES = 8;
    private final AiIrValidator irValidator = new AiIrValidator();

    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired(required = false)
    private AiChatMessageMapper messageMapper;
    @Autowired(required = false)
    private AiIrAuditTrailService auditTrailService;

    public AiTaskIntent resolveTaskIntent(AiToolContext context,
                                          List<AiToolDefinition> tools) {
        if (context == null
                || context.request() == null
                || context.request().getMessage() == null
                || context.request().getMessage().isBlank()) {
            return AiTaskIntent.unknown("用户消息为空");
        }
        String response = modelClient.complete(
                buildTaskPrompt(context, tools),
                context.request().getMessage(),
                "ai_task_intent",
                recentHistory(context)
        );
        log.info("AI任务意图模型返回 requestId={}, response={}",
                requestId(context), abbreviate(response, 1200));
        AiTaskIntent intent = taskIntentFromMap(parse(response), context);
        recordResolvedIntent(context, intent);
        return intent;
    }

    private String buildTaskPrompt(AiToolContext context,
                                   List<AiToolDefinition> tools) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("userMessage", context.request().getMessage());
            payload.put("session", Map.of(
                    "sessionId", context.session() == null ? "" : context.session().getId(),
                    "scope", context.session() == null ? "" : nullSafe(context.session().getConversationScope()),
                    "shellCategory", context.session() == null ? "" : nullSafe(context.session().getShellCategory()),
                    "componentType", context.session() == null ? "" : nullSafe(context.session().getComponentType()),
                    "componentName", context.session() == null ? "" : nullSafe(context.session().getComponentName())
            ));
            payload.put("semanticState", compactContext(context.semanticState()));
            payload.put("nodeContext", compactContext(context.nodeContext()));
            payload.put("matchedCanvasRefs", compactContext(matchedCanvasRefs(context)));
            payload.put("semanticOperations", semanticOperationCatalog());
            return """
                    你是 Intent Resolver，只把用户目标解析成结构化意图；不选择工具、不执行业务、不生成最终答案。
                    你会收到最近对话历史。当前 userMessage 是最新一轮，请结合历史理解省略、继续、纠正和补充。
                    """ + PromptFragments.JSON_ONLY + """
                    {
                      "taskKind": "configure_component | modify_canvas | plan_flow | answer_question | inspect_metadata | general_chat | ask_clarification | unknown",
                      "action": "discover_dataset | inspect_schema | generate_sql | configure_node | suggest_mapping | explain_node | propose_flow_change | plan_flow | general_chat | ask_clarification | unknown",
                      "goal": "一句可执行目标",
                      "capabilityDomain": "sql | form | flow | metadata | schema | pdi | general",
                      "expectedArtifact": "node_form_suggestion | canvas_patch | flow_edit_intent | flow_plan | text | command | unknown",
                      "targetPath": "JSONPath 格式（以 $. 开头，如 $.fieldMappingData）；没有则为空",
                      "answerMode": "fields | property | usage | example | unknown",
                      "target": {},
                      "constraints": {},
                      "requiredCapabilities": [],
                      "missing": [],
                      "confidence": 0.0,
                      "reason": "一句话理由"
                    }

                    边界：
                    - action 只能从 semanticOperations 中选择语义操作；不要返回后端工具名、tool/name/arguments。
                    - 工具选择交给 Planner；不要把 metadata.find_table、metadata.list_fields、sql.generate_sql 等实现名当成用户意图。
                    - answerMode 表达用户想要的回答形态：字段清单、单项解释、使用指导或示例；不要把回答形态混入自然语言 reason。
                    - 修改已有流程结构时，优先返回 expectedArtifact=flow_edit_intent，并把标准 Flow Edit IR 放在 target.flowEditIntent。
                    - Flow Edit IR 支持 editType：replace_node、insert_node_between、delete_node、add_edge、remove_edge、rewire_edge、parallelize_segment、merge_branches。节点表单字段修改不通过 Flow Edit IR，由节点级配置工具处理。
                    - 生成 flow_edit_intent 时，target/replacement/branches 必须只使用 canvasGraph.nodes[].id、edges[].id 或 matchedCanvasRefs 中已匹配的 id；缺少目标节点、边或分支时返回 ask_clarification。
                    - 节点作用域（session.scope=node 或 nodeScopedConversation=true 或 nodeContext 有 componentType）下：
                      * 当前节点 SQL / 表单 / schema / PDI 配置请求，必须返回 taskKind=configure_component 且 expectedArtifact=node_form_suggestion。
                      * 用户明确给出表/视图并要求生成当前节点 SQL 时，返回 capabilityDomain=sql、action=generate_sql，并把表名结构化到 target.tableNames 数组。
                      * list_tables 用于用户要列出/查看当前数据源有哪些表/视图，不限定具体表名（如"数据库里有哪些表""看看这个数据源的表清单"）。此时 expectedArtifact=text，capabilityDomain=metadata。
                      * discover_dataset 只用于用户不知道物理表名、需要按业务关键词找候选数据集（如"找一下费用相关的表"）；已给出表名/视图名并要生成 SQL 时不要使用 discover_dataset。
                      * 当前节点配置请求不能直接返回 flow_edit_intent；流程图拓扑、其他节点、增删节点等请求只能返回 expectedArtifact=text 并在 constraints.proposal 中描述建议。
                    - 全局 / 流程作用域下，才允许返回可执行 flow_edit_intent、canvas_patch 或 flow_plan。
                    - constraints 只描述影响意图理解和产物选择的约束，不承载工具执行前置条件或节点运行期配置要求。
                    - missing 只写当前意图或目标产物本身无法确定的事实；不要把后续阶段可以确认或校验的运行期配置事实当成意图缺失。
                    """ + PromptFragments.NO_FABRICATION + "\n" + PromptFragments.SCOPE_SEPARATION + """

                    上下文：
                    """ + objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("AI任务意图上下文序列化失败", error);
        }
    }

    private List<Map<String, Object>> matchedCanvasRefs(AiToolContext context) {
        if (context == null || context.request() == null) {
            return List.of();
        }
        String message = nullSafe(context.request().getMessage());
        List<String> refs = extractNodeRefs(message);
        if (refs.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> nodes = canvasNodes(context.nodeContext());
        if (nodes.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> matched = new ArrayList<>();
        for (String ref : refs) {
            Map<String, Object> node = bestNodeMatch(ref, nodes);
            if (node != null) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("ref", ref);
                item.put("id", node.get("id"));
                item.put("title", node.get("title"));
                item.put("componentType", firstText(node.get("componentType"), node.get("type")));
                item.put("form", node.getOrDefault("form", Map.of()));
                item.put("incoming", node.getOrDefault("incoming", List.of()));
                item.put("outgoing", node.getOrDefault("outgoing", List.of()));
                matched.add(item);
            }
        }
        return matched;
    }

    private List<AiModelClient.ChatMessage> recentHistory(AiToolContext context) {
        if (messageMapper == null
                || context == null
                || context.session() == null
                || context.session().getId() == null) {
            return List.of();
        }
        try {
            String currentRequestId = context.request() == null ? "" : nullSafe(context.request().getRequestId());
            List<AiChatMessage> messages = messageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                    .eq(AiChatMessage::getSessionId, context.session().getId())
                    .ne(!currentRequestId.isBlank(), AiChatMessage::getRequestId, currentRequestId)
                    .in(AiChatMessage::getRole, List.of("user", "assistant"))
                    .eq(AiChatMessage::getStatus, "completed")
                    .orderByDesc(AiChatMessage::getId)
                    .last("limit " + MAX_HISTORY_MESSAGES));
            if (messages == null || messages.isEmpty()) {
                return List.of();
            }
            List<AiModelClient.ChatMessage> history = new ArrayList<>();
            for (int index = messages.size() - 1; index >= 0; index--) {
                AiChatMessage message = messages.get(index);
                if (!currentRequestId.isBlank() && currentRequestId.equals(nullSafe(message.getRequestId()))) {
                    continue;
                }
                String role = nullSafe(message.getRole());
                String content = nullSafe(message.getContent());
                if (content.isBlank()) {
                    continue;
                }
                // 意图解析器期望模型返回 JSON；非 JSON 的 assistant 历史（如失败回退文本）
                // 会让模型复读这些文本，污染下一轮意图解析，必须过滤掉。
                if ("assistant".equalsIgnoreCase(role) && !looksLikeIntentJson(content)) {
                    continue;
                }
                history.add(new AiModelClient.ChatMessage(role, abbreviate(content, MAX_TEXT)));
            }
            return history;
        } catch (RuntimeException error) {
            log.warn("AI任务意图读取历史消息失败 requestId={}", requestId(context), error);
            return List.of();
        }
    }

    private List<String> extractNodeRefs(String message) {
        if (message == null || message.isBlank()) {
            return List.of();
        }
        List<String> refs = new ArrayList<>();
        Matcher matcher = BRACKET_REF.matcher(message);
        while (matcher.find()) {
            String ref = matcher.group(1);
            if (ref != null && !ref.isBlank()) {
                refs.add(ref.trim());
            }
        }
        return refs;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> canvasNodes(Map<String, Object> nodeContext) {
        Map<String, Object> canvasGraph = mapValue(nodeContext == null ? null : nodeContext.get("canvasGraph"));
        Object rawNodes = canvasGraph.get("nodes");
        if (!(rawNodes instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> nodes = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                nodes.add(new LinkedHashMap<>((Map<String, Object>) map));
            }
        }
        return nodes;
    }

    private Map<String, Object> bestNodeMatch(String ref, List<Map<String, Object>> nodes) {
        Map<String, Object> best = null;
        double bestScore = 0.0;
        for (Map<String, Object> node : nodes) {
            double score = Math.max(
                    similarity(ref, stringValue(node.get("title"))),
                    similarity(ref, stringValue(mapValue(node.get("form")).get("name")))
            );
            if (score > bestScore) {
                bestScore = score;
                best = node;
            }
        }
        return bestScore >= 0.45 ? best : null;
    }

    private double similarity(String left, String right) {
        String a = normalizeForMatch(left);
        String b = normalizeForMatch(right);
        if (a.isBlank() || b.isBlank()) {
            return 0.0;
        }
        if (a.equals(b)) {
            return 1.0;
        }
        if (a.contains(b) || b.contains(a)) {
            return 0.9;
        }
        Set<String> leftBigrams = bigrams(a);
        Set<String> rightBigrams = bigrams(b);
        if (leftBigrams.isEmpty() || rightBigrams.isEmpty()) {
            return 0.0;
        }
        int overlap = 0;
        for (String item : leftBigrams) {
            if (rightBigrams.contains(item)) {
                overlap++;
            }
        }
        return overlap * 2.0 / (leftBigrams.size() + rightBigrams.size());
    }

    private Set<String> bigrams(String text) {
        Set<String> values = new HashSet<>();
        if (text.length() == 1) {
            values.add(text);
            return values;
        }
        for (int i = 0; i < text.length() - 1; i++) {
            values.add(text.substring(i, i + 2));
        }
        return values;
    }

    private String normalizeForMatch(String text) {
        return text == null ? "" : text
                .replaceAll("[【】\\s_\\-（）()，,。.:：;；]", "")
                .toLowerCase();
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = stringValue(value);
            if (text != null && !text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private AiTaskIntent taskIntentFromMap(Map<String, Object> parsed, AiToolContext context) {
        if (parsed == null || parsed.isEmpty()) {
            return AiTaskIntent.unknown("AI任务意图返回为空或不可解析");
        }
        Map<String, Object> target = mapValue(parsed.get("target"));
        Map<String, Object> constraints = mapValue(parsed.get("constraints"));
        String answerMode = stringValue(parsed.get("answerMode"));
        if (answerMode != null && !answerMode.isBlank() && !constraints.containsKey("answerMode")) {
            constraints = new LinkedHashMap<>(constraints);
            constraints.put("answerMode", answerMode);
        }
        String goal = firstText(parsed.get("goal"), context == null || context.request() == null ? "" : context.request().getMessage());
        String expectedArtifact = stringValue(parsed.get("expectedArtifact"));
        if ("flow_edit_intent".equalsIgnoreCase(expectedArtifact)) {
            AiTaskIntent scopedIntent = normalizeNodeScopedFlowEdit(parsed, target, constraints, goal, context);
            if (scopedIntent != null) {
                return scopedIntent;
            }
            AiTaskIntent clarification = validateFlowEditIntent(parsed, target, constraints, goal);
            if (clarification != null) {
                return clarification;
            }
        }
        AiTaskIntent scopedSqlIntent = normalizeNodeScopedExplicitSqlGeneration(parsed, target, constraints, goal, context);
        if (scopedSqlIntent != null) {
            return scopedSqlIntent;
        }
        return new AiTaskIntent(
                stringValue(parsed.get("taskKind")),
                stringValue(parsed.get("action")),
                goal,
                stringValue(parsed.get("capabilityDomain")),
                expectedArtifact,
                stringValue(parsed.get("targetPath")),
                target,
                constraints,
                stringList(parsed.get("requiredCapabilities")),
                stringList(parsed.get("missing")),
                doubleValue(parsed.get("confidence")),
                stringValue(parsed.get("reason"))
        );
    }

    private AiTaskIntent normalizeNodeScopedExplicitSqlGeneration(Map<String, Object> parsed,
                                                                  Map<String, Object> target,
                                                                  Map<String, Object> constraints,
                                                                  String goal,
                                                                  AiToolContext context) {
        if (!AiScopeResolver.isNodeScoped(context)) {
            return null;
        }
        List<String> tableNames = structuredTableNames(target, constraints);
        if (!structuredSqlGenerationIntent(parsed, target, constraints, tableNames)) {
            return null;
        }
        Map<String, Object> normalizedTarget = new LinkedHashMap<>(target);
        normalizedTarget.remove("keyword");
        if (!tableNames.isEmpty()) {
            normalizedTarget.put("tableNames", tableNames);
        }
        normalizedTarget.putIfAbsent("userGoal", goal);
        Map<String, Object> normalizedConstraints = new LinkedHashMap<>(constraints);
        normalizedConstraints.put("scopeGuard", "node_sql_generation");
        normalizedConstraints.put("normalizedFrom", firstText(parsed.get("expectedArtifact"), parsed.get("taskKind"), "model_output"));
        return new AiTaskIntent(
                "configure_component",
                "GENERATE_SQL",
                goal,
                "sql",
                "node_form_suggestion",
                stringValue(parsed.get("targetPath")),
                normalizedTarget,
                normalizedConstraints,
                List.of("read_metadata", "generate_artifact"),
                List.of(),
                doubleValue(parsed.get("confidence")),
                "节点作用域下明确多表查询请求已规整为当前节点 SQL 表单建议。"
        );
    }

    private boolean structuredSqlGenerationIntent(Map<String, Object> parsed,
                                                  Map<String, Object> target,
                                                  Map<String, Object> constraints,
                                                  List<String> tableNames) {
        String domain = nullSafe(parsed.get("capabilityDomain"));
        String action = nullSafe(parsed.get("action"));
        String artifact = nullSafe(parsed.get("expectedArtifact"));
        String taskKind = nullSafe(parsed.get("taskKind"));
        if ("sql".equalsIgnoreCase(domain)) {
            return true;
        }
        if ("GENERATE_SQL".equalsIgnoreCase(action)) {
            return true;
        }
        if ("node_form_suggestion".equalsIgnoreCase(artifact)
                && "configure_component".equalsIgnoreCase(taskKind)) {
            return true;
        }
        return !tableNames.isEmpty()
                && ("sql".equalsIgnoreCase(nullSafe(target.get("capabilityDomain")))
                || "sql".equalsIgnoreCase(nullSafe(constraints.get("capabilityDomain")))
                || "GENERATE_SQL".equalsIgnoreCase(nullSafe(target.get("action")))
                || "GENERATE_SQL".equalsIgnoreCase(nullSafe(constraints.get("action"))));
    }

    private List<String> structuredTableNames(Map<String, Object> target, Map<String, Object> constraints) {
        Set<String> names = new LinkedHashSet<>();
        addStructuredNames(names, target.get("tableNames"));
        addStructuredNames(names, target.get("table_names"));
        addStructuredNames(names, target.get("tables"));
        addStructuredNames(names, target.get("tableName"));
        addStructuredNames(names, target.get("table_name"));
        addStructuredNames(names, target.get("table"));
        addStructuredNames(names, constraints.get("tableNames"));
        addStructuredNames(names, constraints.get("table_names"));
        addStructuredNames(names, constraints.get("tables"));
        return names.stream().toList();
    }

    private void addStructuredNames(Set<String> names, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                addStructuredNames(names, item);
            }
            return;
        }
        String text = stringValue(value);
        if (text == null || text.isBlank()) {
            return;
        }
        for (String item : text.split("[,，、/|;；\\s]+")) {
            String normalized = item.trim();
            if (!normalized.isBlank()) {
                names.add(normalized);
            }
        }
    }

    private AiTaskIntent normalizeNodeScopedFlowEdit(Map<String, Object> parsed,
                                                     Map<String, Object> target,
                                                     Map<String, Object> constraints,
                                                     String goal,
                                                     AiToolContext context) {
        if (!AiScopeResolver.isNodeScoped(context)) {
            return null;
        }
        Map<String, Object> rawIntent = mapValue(target.get("flowEditIntent"));
        return nodeFlowProposalIntent(parsed, constraints, goal, rawIntent);
    }

    private AiTaskIntent nodeFlowProposalIntent(Map<String, Object> parsed,
                                                Map<String, Object> constraints,
                                                String goal,
                                                Map<String, Object> rawIntent) {
        Map<String, Object> normalizedConstraints = new LinkedHashMap<>(constraints);
        normalizedConstraints.put("scopeGuard", "node_flow_proposal_only");
        normalizedConstraints.put("proposalType", "flow_edit");
        if (!rawIntent.isEmpty()) {
            normalizedConstraints.put("proposal", rawIntent);
        }
        return new AiTaskIntent(
                "answer_question",
                firstText(parsed.get("action"), "PROPOSE_FLOW_CHANGE"),
                goal,
                "flow",
                "text",
                stringValue(parsed.get("targetPath")),
                Map.of(),
                normalizedConstraints,
                List.of(),
                List.of(),
                doubleValue(parsed.get("confidence")),
                "节点 AI 只能直接修改当前节点；流程图或其他节点改动已降级为建议，不进入可执行 Flow Edit。"
        );
    }

    private void recordResolvedIntent(AiToolContext context, AiTaskIntent intent) {
        if (auditTrailService == null || intent == null) {
            return;
        }
        Map<String, Object> artifact = new LinkedHashMap<>();
        artifact.put("matched", intentMatched(intent));
        artifact.put("taskKind", intent.taskKind());
        artifact.put("action", intent.action());
        artifact.put("goal", intent.goal());
        artifact.put("capabilityDomain", intent.capabilityDomain());
        artifact.put("expectedArtifact", intent.expectedArtifact());
        artifact.put("targetPath", intent.targetPath());
        artifact.put("target", intent.target());
        artifact.put("constraints", intent.constraints());
        artifact.put("requiredCapabilities", intent.requiredCapabilities());
        artifact.put("missing", intent.missing());
        artifact.put("confidence", intent.confidence());
        artifact.put("reason", intent.reason());
        auditTrailService.record(context, "intent.resolve", "resolved_intent", artifact);
    }

    private boolean intentMatched(AiTaskIntent intent) {
        String taskKind = nullSafe(intent.taskKind());
        return !taskKind.isBlank()
                && !"unknown".equals(taskKind)
                && !"ask_clarification".equals(taskKind);
    }

    private AiTaskIntent validateFlowEditIntent(Map<String, Object> parsed,
                                                Map<String, Object> target,
                                                Map<String, Object> constraints,
                                                String goal) {
        Map<String, Object> rawIntent = mapValue(target.get("flowEditIntent"));
        if (rawIntent.isEmpty()) {
            return flowEditClarification(parsed, target, constraints, goal,
                    List.of("target.flowEditIntent"),
                    "模型声明要生成 Flow Edit IR，但没有返回 target.flowEditIntent。");
        }
        FlowEditIntent intent = flowEditIntent(rawIntent, doubleValue(parsed.get("confidence")));
        AiIrValidationResult validation = irValidator.validate(intent);
        if (validation.valid()) {
            return null;
        }
        return flowEditClarification(parsed, target, constraints, goal,
                validation.errors(),
                "Flow Edit IR 结构校验失败。");
    }

    private AiTaskIntent flowEditClarification(Map<String, Object> parsed,
                                               Map<String, Object> target,
                                               Map<String, Object> constraints,
                                               String goal,
                                               List<String> missing,
                                               String reason) {
        return new AiTaskIntent(
                "ask_clarification",
                firstText(parsed.get("action"), "FLOW_EDIT_IR_INCOMPLETE"),
                goal,
                firstText(parsed.get("capabilityDomain"), "flow"),
                "flow_edit_intent",
                stringValue(parsed.get("targetPath")),
                target,
                constraints,
                stringList(parsed.get("requiredCapabilities")),
                missing,
                doubleValue(parsed.get("confidence")),
                reason
        );
    }

    private FlowEditIntent flowEditIntent(Map<String, Object> raw, double fallbackConfidence) {
        return new FlowEditIntent(
                firstText(raw.get("editType"), raw.get("type")),
                mapValue(raw.get("target")),
                mapValue(raw.get("replacement")),
                mapValue(raw.get("preserve")),
                listOfMaps(raw.get("branches")),
                mapValue(raw.get("merge")),
                semanticIntents(raw.get("semanticIntents")),
                numberValue(raw.get("confidence"), fallbackConfidence),
                firstText(raw.get("reason")),
                stringList(raw.get("missing"))
        );
    }

    /**
     * LLM 可选择的语义操作目录（curated subset）。
     * 这里的 operation 名称必须与 {@link com.nxin.framework.service.ai.capability.AiToolMetadata#toContractOperation} 中的映射保持一致，
     * 确保 Planner 能正确匹配 LLM 返回的 action 与工具 intentType。
     * 非工具操作（propose_flow_change / general_chat / ask_clarification）作为协议常量保留。
     */
    private List<Map<String, Object>> semanticOperationCatalog() {
        return List.of(
                semanticOperation("list_tables", "metadata", "text",
                        "列出/查看当前数据源有哪些表/视图，不限定具体表名。"),
                semanticOperation("discover_dataset", "metadata", "dataset_candidates",
                        "用户不知道物理表名，需要按业务概念发现候选数据集。"),
                semanticOperation("inspect_schema", "metadata", "schema_summary",
                        "用户已确定数据集，需要查看表结构、字段、字段含义或类型。"),
                semanticOperation("generate_sql", "sql", "node_form_suggestion",
                        "为当前节点 SQL 表单生成查询 SQL；用户给出明确表/视图或查询目标时使用。"),
                semanticOperation("configure_node", "form", "node_form_suggestion",
                        "修改当前节点非 SQL 表单配置、字段映射或 PDI 语义配置。"),
                semanticOperation("suggest_mapping", "form", "node_form_suggestion",
                        "在字段映射型组件（表输出、插入更新、更新、维表查询等）中自动匹配源字段与目标字段的对应关系。"),
                semanticOperation("explain_node", "schema", "text",
                        "解释当前节点配置、职责、上下游影响或使用方法。"),
                semanticOperation("propose_flow_change", "flow", "text",
                        "节点作用域下仅建议流程图或其他节点变更，不直接执行。"),
                semanticOperation("plan_flow", "flow", "flow_plan",
                        "全局作用域下规划新的 ETL 流程草图。"),
                semanticOperation("general_chat", "general", "text",
                        "与当前 AI 能力无关的一般对话。"),
                semanticOperation("ask_clarification", "general", "text",
                        "目标产物本身缺少关键信息，需要用户澄清。")
        );
    }

    private Map<String, Object> semanticOperation(String operation,
                                                  String domain,
                                                  String artifact,
                                                  String description) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("operation", operation);
        item.put("domain", domain);
        item.put("artifact", artifact);
        item.put("description", description);
        return item;
    }

    private Object compactContext(Object value) {
        return compactValue(value, 0);
    }

    @SuppressWarnings("unchecked")
    private Object compactValue(Object value, int depth) {
        if (value == null) {
            return null;
        }
        if (value instanceof String text) {
            return abbreviate(text, MAX_TEXT);
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (depth >= MAX_DEPTH) {
            return abbreviate(String.valueOf(value), MAX_TEXT);
        }
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> map = (Map<String, Object>) raw;
            Map<String, Object> view = new LinkedHashMap<>();
            int count = 0;
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (count++ >= MAX_MAP_ENTRIES) {
                    view.put("_truncated", true);
                    break;
                }
                view.put(entry.getKey(), compactValue(entry.getValue(), depth + 1));
            }
            return view;
        }
        if (value instanceof Iterable<?> iterable) {
            java.util.ArrayList<Object> view = new java.util.ArrayList<>();
            int count = 0;
            for (Object item : iterable) {
                if (count++ >= MAX_LIST_ITEMS) {
                    view.add(Map.of("_truncated", true));
                    break;
                }
                view.add(compactValue(item, depth + 1));
            }
            return view;
        }
        return abbreviate(String.valueOf(value), MAX_TEXT);
    }

    private Map<String, Object> parse(String text) {
        if (text == null || text.isBlank()) {
            return Map.of();
        }
        String json = text.trim();
        var matcher = JSON_CODE_BLOCK.matcher(json);
        if (matcher.find()) {
            json = matcher.group(1).trim();
        }
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start >= 0 && end > start) {
            json = json.substring(start, end + 1);
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (JsonProcessingException error) {
            log.warn("AI意图解析JSON解析失败 response={}", abbreviate(text, 1200), error);
            return Map.of();
        }
    }

    /** 判断 assistant 历史内容是否像意图解析器期望的 JSON 输出，用于过滤复读型失败文本。 */
    private boolean looksLikeIntentJson(String content) {
        if (content == null || content.isBlank()) {
            return false;
        }
        String text = content.trim();
        var matcher = JSON_CODE_BLOCK.matcher(text);
        if (matcher.find()) {
            text = matcher.group(1).trim();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return false;
        }
        try {
            objectMapper.readTree(text.substring(start, end + 1));
            return true;
        } catch (JsonProcessingException ignored) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return new LinkedHashMap<>((Map<String, Object>) map);
        }
        return Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listOfMaps(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                result.add(new LinkedHashMap<>((Map<String, Object>) map));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<NodeSemanticIntent> semanticIntents(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> semanticIntent((Map<String, Object>) item))
                .toList();
    }

    private NodeSemanticIntent semanticIntent(Map<String, Object> raw) {
        return new NodeSemanticIntent(
                firstText(raw.get("intentType"), raw.get("type")),
                mapValue(raw.get("payload")),
                mapValue(raw.get("target")),
                numberValue(raw.get("confidence"), 0.0),
                firstText(raw.get("reason")),
                firstText(raw.get("sourceUtterance")),
                stringList(raw.get("missing"))
        );
    }

    private List<String> stringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream()
                    .filter(item -> item != null && !String.valueOf(item).isBlank())
                    .map(String::valueOf)
                    .toList();
        }
        return List.of();
    }

    private String requestId(AiToolContext context) {
        return context == null || context.request() == null ? "" : context.request().getRequestId();
    }

    private String nullSafe(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private double doubleValue(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return 0.0;
            }
        }
        return 0.0;
    }

    private double numberValue(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private String abbreviate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength) + "...";
    }
}
